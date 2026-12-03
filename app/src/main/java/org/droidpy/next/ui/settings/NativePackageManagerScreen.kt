package org.droidpy.next.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun packagePost(endpoint: String, token: String, path: String, body: JSONObject, timeoutMs: Int = 180000): String =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = timeoutMs
            setRequestProperty("X-DroidPy-Token", token)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(raw).optString("error").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: raw.takeIf { it.isNotBlank() } ?: "Request failed"
                error("HTTP " + code + ": " + detail)
            }
            raw
        } finally { c.disconnect() }
    }

private suspend fun packageHealth(endpoint: String, token: String): JSONObject =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + "/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 30000
            setRequestProperty("X-DroidPy-Token", token)
        }
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            if (code !in 200..299) error("HTTP " + code + ": " + raw)
            JSONObject(raw)
        } finally { c.disconnect() }
    }

private fun quotePackage(value: String) = "'" + value.replace("'", "'\\''") + "'"

private fun normalizePackageName(value: String) = value.trim().lowercase().replace(Regex("[-_.]+"), "-")

private data class NativeOutdatedPackage(val name: String, val currentVersion: String, val latestVersion: String)

private fun parseNativeOutdatedPackages(raw: String, installedApt: List<String>): List<NativeOutdatedPackage> {
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return emptyList()
    return try {
        val aptNames = installedApt.map { normalizePackageName(it.substringBefore("==")) }.toSet()
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val json = JSONArray(raw.substring(start, end + 1))
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val current = item.optString("version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val latest = item.optString("latest_version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val normalized = normalizePackageName(name)
            if (current == latest || normalized in aptNames || normalized in nativeNames) null
            else NativeOutdatedPackage(name, current, latest)
        }.sortedBy { it.name.lowercase() }
    } catch (_: Exception) {
        emptyList()
    }
}

private val protectedAptPackages = setOf("apt", "dpkg", "bash", "dash", "coreutils", "python", "python-pip", "busybox", "termux-tools", "libandroid-support", "libc++")
private val protectedPipPackages = setOf("pip", "setuptools", "wheel")

private val packageNamePattern = Regex("[A-Za-z0-9][A-Za-z0-9_.+:-]{0,127}")

private fun JSONObject.readNames(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
}

@Composable
fun NativePackageManagerScreen(
    endpoint: String,
    token: String,
    locale: String,
    trustedHost: Boolean = false,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("apt") }
    var category by remember { mutableStateOf("all") }
    var tierFilter by remember { mutableStateOf("all") }
    var packageName by remember { mutableStateOf("") }
    var output by remember { mutableStateOf(if (zh) "正在讀取套件環境…" else "Loading package environment…") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var hasPython by remember { mutableStateOf(false) }
    var pythonVersion by remember { mutableStateOf("—") }
    var arch by remember { mutableStateOf("—") }
    var aptPackages by remember { mutableStateOf(emptyList<String>()) }
    var pipPackages by remember { mutableStateOf(emptyList<String>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmUpgradeApt by remember { mutableStateOf(false) }
    var showOperationDialog by remember { mutableStateOf(false) }
    var outdatedPip by remember { mutableStateOf(emptyList<NativeOutdatedPackage>()) }

    suspend fun refreshInventory() {
        loading = true
        try {
            val info = packageHealth(endpoint, token)
            hasPython = info.optBoolean("hasPython", false)
            pythonVersion = info.optString("pythonVersion", "—")
            arch = info.optString("arch", "—")
            aptPackages = info.readNames("installedPkgPackages").sortedBy { it.lowercase() }
            pipPackages = info.readNames("installedPipPackages").sortedBy { it.lowercase() }
        } catch (e: Exception) {
            output = (if (zh) "環境讀取失敗：" else "Environment read failed: ") +
                (e.message ?: "Unknown error")
        } finally { loading = false }
    }

    suspend fun runOperation(path: String, body: JSONObject, label: String, timeoutMs: Int = 180000) {
        if (busy) return
        busy = true
        showOperationDialog = true
        try {
            output = label + "\n" + packagePost(endpoint, token, path, body, timeoutMs)
            refreshInventory()
            outdatedPip = emptyList()
        } catch (e: Exception) {
            output = (if (zh) "操作失敗：" else "Operation failed: ") +
                (e.message ?: "Unknown error")
        } finally { busy = false }
    }

    LaunchedEffect(endpoint, token) { refreshInventory() }
    BackHandler(onBack = onClose)

    fun checkOutdatedPip() {
        if (busy) return
        scope.launch {
            busy = true
            showOperationDialog = true
            output = if (zh) "正在檢查 PyPI 套件更新…" else "Checking PyPI package updates…"
            try {
                val raw = packagePost(
                    endpoint, token, "/shell",
                    JSONObject().put("command", "python -m pip list --outdated --format=json")
                )
                outdatedPip = parseNativeOutdatedPackages(raw, aptPackages)
                output = if (outdatedPip.isEmpty()) {
                    if (zh) "檢查完成：沒有可更新的 PyPI 套件。" else "Check complete: no outdated PyPI packages."
                } else {
                    (if (zh) "找到 " else "Found ") + outdatedPip.size +
                        (if (zh) " 個可更新套件。" else " outdated package(s).") + "\\n" +
                        outdatedPip.joinToString("\\n") { "${it.name}: ${it.currentVersion} → ${it.latestVersion}" }
                }
            } catch (e: Exception) {
                output = (if (zh) "更新檢查失敗：" else "Update check failed: ") + (e.message ?: "Unknown error")
            } finally { busy = false }
        }
    }

    fun upgradeAllPip() {
        if (busy) return
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val protectedNames = protectedPipPackages.map(::normalizePackageName).toSet()
        val targets = pipPackages.map { it.substringBefore("==").trim() }
            .filter { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) }
            .filter { name ->
                val normalized = normalizePackageName(name)
                normalized !in protectedNames && normalized !in nativeNames &&
                    aptPackages.none { normalizePackageName(it.substringBefore("==")) == normalized }
            }.distinct()
        val hostFlags = if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else ""
        val command = if (targets.isEmpty()) "python -m pip install --upgrade$hostFlags pip"
            else "python -m pip install --upgrade$hostFlags " + targets.joinToString(" ") { quotePackage(it) }
        scope.launch {
            runOperation(
                "/shell", JSONObject().put("command", command),
                if (zh) "批次更新 PyPI 套件" else "Upgrade all PyPI packages",
                timeoutMs = 900000
            )
        }
    }

    val installed = if (source == "apt") aptPackages else pipPackages
    val filteredInstalled = remember(installed, packageName) {
        if (packageName.isBlank()) installed
        else installed.filter { it.contains(packageName.trim(), ignoreCase = true) }
    }
    val validPackage = packageName.trim().matches(packageNamePattern)
    val catalogMatches = remember(packageName, category, tierFilter) {
        searchNativePackageCatalog(packageName, category).filter { tierFilter == "all" || it.tier == tierFilter }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            // Navigation uses Android's system Back action/gesture; keep the app bar focused on content.
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (zh) "套件管理" else "Package manager",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (zh) "管理 Android 執行環境中的套件" else "Manage packages in the Android runtime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        enabled = !busy && !loading,
                        onClick = { scope.launch { refreshInventory() } }
                    ) { Text(if (loading) "…" else if (zh) "重新整理" else "Refresh") }
                }
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact runtime status card, using the active theme's native Material surface.
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (zh) "執行環境" else "Runtime",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text(
                                        if (hasPython) {
                                            if (zh) "Python 就緒" else "Python ready"
                                        } else {
                                            if (zh) "尚未就緒" else "Not ready"
                                        }
                                    )
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Python", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(pythonVersion, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "裝置架構" else "Architecture",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(arch, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "已安裝" else "Installed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(installed.size.toString(), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "套件來源" else "Package source",
                        style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = source == "apt",
                            onClick = { if (!busy) { source = "apt"; packageName = "" } },
                            label = { Text("APT / pkg") }
                        ,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            selectedContainerColor = Color.Transparent,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )package org.droidpy.next.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun packagePost(endpoint: String, token: String, path: String, body: JSONObject, timeoutMs: Int = 180000): String =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = timeoutMs
            setRequestProperty("X-DroidPy-Token", token)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(raw).optString("error").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: raw.takeIf { it.isNotBlank() } ?: "Request failed"
                error("HTTP " + code + ": " + detail)
            }
            raw
        } finally { c.disconnect() }
    }

private suspend fun packageHealth(endpoint: String, token: String): JSONObject =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + "/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 30000
            setRequestProperty("X-DroidPy-Token", token)
        }
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            if (code !in 200..299) error("HTTP " + code + ": " + raw)
            JSONObject(raw)
        } finally { c.disconnect() }
    }

private fun quotePackage(value: String) = "'" + value.replace("'", "'\\''") + "'"

private fun normalizePackageName(value: String) = value.trim().lowercase().replace(Regex("[-_.]+"), "-")

private data class NativeOutdatedPackage(val name: String, val currentVersion: String, val latestVersion: String)

private fun parseNativeOutdatedPackages(raw: String, installedApt: List<String>): List<NativeOutdatedPackage> {
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return emptyList()
    return try {
        val aptNames = installedApt.map { normalizePackageName(it.substringBefore("==")) }.toSet()
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val json = JSONArray(raw.substring(start, end + 1))
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val current = item.optString("version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val latest = item.optString("latest_version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val normalized = normalizePackageName(name)
            if (current == latest || normalized in aptNames || normalized in nativeNames) null
            else NativeOutdatedPackage(name, current, latest)
        }.sortedBy { it.name.lowercase() }
    } catch (_: Exception) {
        emptyList()
    }
}

private val protectedAptPackages = setOf("apt", "dpkg", "bash", "dash", "coreutils", "python", "python-pip", "busybox", "termux-tools", "libandroid-support", "libc++")
private val protectedPipPackages = setOf("pip", "setuptools", "wheel")

private val packageNamePattern = Regex("[A-Za-z0-9][A-Za-z0-9_.+:-]{0,127}")

private fun JSONObject.readNames(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
}

@Composable
fun NativePackageManagerScreen(
    endpoint: String,
    token: String,
    locale: String,
    trustedHost: Boolean = false,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("apt") }
    var category by remember { mutableStateOf("all") }
    var tierFilter by remember { mutableStateOf("all") }
    var packageName by remember { mutableStateOf("") }
    var output by remember { mutableStateOf(if (zh) "正在讀取套件環境…" else "Loading package environment…") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var hasPython by remember { mutableStateOf(false) }
    var pythonVersion by remember { mutableStateOf("—") }
    var arch by remember { mutableStateOf("—") }
    var aptPackages by remember { mutableStateOf(emptyList<String>()) }
    var pipPackages by remember { mutableStateOf(emptyList<String>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmUpgradeApt by remember { mutableStateOf(false) }
    var showOperationDialog by remember { mutableStateOf(false) }
    var outdatedPip by remember { mutableStateOf(emptyList<NativeOutdatedPackage>()) }

    suspend fun refreshInventory() {
        loading = true
        try {
            val info = packageHealth(endpoint, token)
            hasPython = info.optBoolean("hasPython", false)
            pythonVersion = info.optString("pythonVersion", "—")
            arch = info.optString("arch", "—")
            aptPackages = info.readNames("installedPkgPackages").sortedBy { it.lowercase() }
            pipPackages = info.readNames("installedPipPackages").sortedBy { it.lowercase() }
        } catch (e: Exception) {
            output = (if (zh) "環境讀取失敗：" else "Environment read failed: ") +
                (e.message ?: "Unknown error")
        } finally { loading = false }
    }

    suspend fun runOperation(path: String, body: JSONObject, label: String, timeoutMs: Int = 180000) {
        if (busy) return
        busy = true
        showOperationDialog = true
        try {
            output = label + "\n" + packagePost(endpoint, token, path, body, timeoutMs)
            refreshInventory()
            outdatedPip = emptyList()
        } catch (e: Exception) {
            output = (if (zh) "操作失敗：" else "Operation failed: ") +
                (e.message ?: "Unknown error")
        } finally { busy = false }
    }

    LaunchedEffect(endpoint, token) { refreshInventory() }
    BackHandler(onBack = onClose)

    fun checkOutdatedPip() {
        if (busy) return
        scope.launch {
            busy = true
            showOperationDialog = true
            output = if (zh) "正在檢查 PyPI 套件更新…" else "Checking PyPI package updates…"
            try {
                val raw = packagePost(
                    endpoint, token, "/shell",
                    JSONObject().put("command", "python -m pip list --outdated --format=json")
                )
                outdatedPip = parseNativeOutdatedPackages(raw, aptPackages)
                output = if (outdatedPip.isEmpty()) {
                    if (zh) "檢查完成：沒有可更新的 PyPI 套件。" else "Check complete: no outdated PyPI packages."
                } else {
                    (if (zh) "找到 " else "Found ") + outdatedPip.size +
                        (if (zh) " 個可更新套件。" else " outdated package(s).") + "\\n" +
                        outdatedPip.joinToString("\\n") { "${it.name}: ${it.currentVersion} → ${it.latestVersion}" }
                }
            } catch (e: Exception) {
                output = (if (zh) "更新檢查失敗：" else "Update check failed: ") + (e.message ?: "Unknown error")
            } finally { busy = false }
        }
    }

    fun upgradeAllPip() {
        if (busy) return
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val protectedNames = protectedPipPackages.map(::normalizePackageName).toSet()
        val targets = pipPackages.map { it.substringBefore("==").trim() }
            .filter { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) }
            .filter { name ->
                val normalized = normalizePackageName(name)
                normalized !in protectedNames && normalized !in nativeNames &&
                    aptPackages.none { normalizePackageName(it.substringBefore("==")) == normalized }
            }.distinct()
        val hostFlags = if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else ""
        val command = if (targets.isEmpty()) "python -m pip install --upgrade$hostFlags pip"
            else "python -m pip install --upgrade$hostFlags " + targets.joinToString(" ") { quotePackage(it) }
        scope.launch {
            runOperation(
                "/shell", JSONObject().put("command", command),
                if (zh) "批次更新 PyPI 套件" else "Upgrade all PyPI packages",
                timeoutMs = 900000
            )
        }
    }

    val installed = if (source == "apt") aptPackages else pipPackages
    val filteredInstalled = remember(installed, packageName) {
        if (packageName.isBlank()) installed
        else installed.filter { it.contains(packageName.trim(), ignoreCase = true) }
    }
    val validPackage = packageName.trim().matches(packageNamePattern)
    val catalogMatches = remember(packageName, category, tierFilter) {
        searchNativePackageCatalog(packageName, category).filter { tierFilter == "all" || it.tier == tierFilter }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            // Navigation uses Android's system Back action/gesture; keep the app bar focused on content.
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (zh) "套件管理" else "Package manager",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (zh) "管理 Android 執行環境中的套件" else "Manage packages in the Android runtime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        enabled = !busy && !loading,
                        onClick = { scope.launch { refreshInventory() } }
                    ) { Text(if (loading) "…" else if (zh) "重新整理" else "Refresh") }
                }
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact runtime status card, using the active theme's native Material surface.
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (zh) "執行環境" else "Runtime",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text(
                                        if (hasPython) {
                                            if (zh) "Python 就緒" else "Python ready"
                                        } else {
                                            if (zh) "尚未就緒" else "Not ready"
                                        }
                                    )
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Python", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(pythonVersion, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "裝置架構" else "Architecture",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(arch, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "已安裝" else "Installed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(installed.size.toString(), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "套件來源" else "Package source",
                        style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = source == "apt",
                            onClick = { if (!busy) { source = "apt"; packageName = "" } },
                            label = { Text("APT / pkg") }
                        )
                        FilterChip(
                            selected = source == "pip",
                            onClick = { if (!busy) { source = "pip"; packageName = "" } },
                            label = { Text("PyPI / pip") }
                        ,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            selectedContainerColor = Color.Transparent,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )package org.droidpy.next.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun packagePost(endpoint: String, token: String, path: String, body: JSONObject, timeoutMs: Int = 180000): String =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = timeoutMs
            setRequestProperty("X-DroidPy-Token", token)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(raw).optString("error").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: raw.takeIf { it.isNotBlank() } ?: "Request failed"
                error("HTTP " + code + ": " + detail)
            }
            raw
        } finally { c.disconnect() }
    }

private suspend fun packageHealth(endpoint: String, token: String): JSONObject =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + "/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 30000
            setRequestProperty("X-DroidPy-Token", token)
        }
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            if (code !in 200..299) error("HTTP " + code + ": " + raw)
            JSONObject(raw)
        } finally { c.disconnect() }
    }

private fun quotePackage(value: String) = "'" + value.replace("'", "'\\''") + "'"

private fun normalizePackageName(value: String) = value.trim().lowercase().replace(Regex("[-_.]+"), "-")

private data class NativeOutdatedPackage(val name: String, val currentVersion: String, val latestVersion: String)

private fun parseNativeOutdatedPackages(raw: String, installedApt: List<String>): List<NativeOutdatedPackage> {
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return emptyList()
    return try {
        val aptNames = installedApt.map { normalizePackageName(it.substringBefore("==")) }.toSet()
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val json = JSONArray(raw.substring(start, end + 1))
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val current = item.optString("version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val latest = item.optString("latest_version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val normalized = normalizePackageName(name)
            if (current == latest || normalized in aptNames || normalized in nativeNames) null
            else NativeOutdatedPackage(name, current, latest)
        }.sortedBy { it.name.lowercase() }
    } catch (_: Exception) {
        emptyList()
    }
}

private val protectedAptPackages = setOf("apt", "dpkg", "bash", "dash", "coreutils", "python", "python-pip", "busybox", "termux-tools", "libandroid-support", "libc++")
private val protectedPipPackages = setOf("pip", "setuptools", "wheel")

private val packageNamePattern = Regex("[A-Za-z0-9][A-Za-z0-9_.+:-]{0,127}")

private fun JSONObject.readNames(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
}

@Composable
fun NativePackageManagerScreen(
    endpoint: String,
    token: String,
    locale: String,
    trustedHost: Boolean = false,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("apt") }
    var category by remember { mutableStateOf("all") }
    var tierFilter by remember { mutableStateOf("all") }
    var packageName by remember { mutableStateOf("") }
    var output by remember { mutableStateOf(if (zh) "正在讀取套件環境…" else "Loading package environment…") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var hasPython by remember { mutableStateOf(false) }
    var pythonVersion by remember { mutableStateOf("—") }
    var arch by remember { mutableStateOf("—") }
    var aptPackages by remember { mutableStateOf(emptyList<String>()) }
    var pipPackages by remember { mutableStateOf(emptyList<String>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmUpgradeApt by remember { mutableStateOf(false) }
    var showOperationDialog by remember { mutableStateOf(false) }
    var outdatedPip by remember { mutableStateOf(emptyList<NativeOutdatedPackage>()) }

    suspend fun refreshInventory() {
        loading = true
        try {
            val info = packageHealth(endpoint, token)
            hasPython = info.optBoolean("hasPython", false)
            pythonVersion = info.optString("pythonVersion", "—")
            arch = info.optString("arch", "—")
            aptPackages = info.readNames("installedPkgPackages").sortedBy { it.lowercase() }
            pipPackages = info.readNames("installedPipPackages").sortedBy { it.lowercase() }
        } catch (e: Exception) {
            output = (if (zh) "環境讀取失敗：" else "Environment read failed: ") +
                (e.message ?: "Unknown error")
        } finally { loading = false }
    }

    suspend fun runOperation(path: String, body: JSONObject, label: String, timeoutMs: Int = 180000) {
        if (busy) return
        busy = true
        showOperationDialog = true
        try {
            output = label + "\n" + packagePost(endpoint, token, path, body, timeoutMs)
            refreshInventory()
            outdatedPip = emptyList()
        } catch (e: Exception) {
            output = (if (zh) "操作失敗：" else "Operation failed: ") +
                (e.message ?: "Unknown error")
        } finally { busy = false }
    }

    LaunchedEffect(endpoint, token) { refreshInventory() }
    BackHandler(onBack = onClose)

    fun checkOutdatedPip() {
        if (busy) return
        scope.launch {
            busy = true
            showOperationDialog = true
            output = if (zh) "正在檢查 PyPI 套件更新…" else "Checking PyPI package updates…"
            try {
                val raw = packagePost(
                    endpoint, token, "/shell",
                    JSONObject().put("command", "python -m pip list --outdated --format=json")
                )
                outdatedPip = parseNativeOutdatedPackages(raw, aptPackages)
                output = if (outdatedPip.isEmpty()) {
                    if (zh) "檢查完成：沒有可更新的 PyPI 套件。" else "Check complete: no outdated PyPI packages."
                } else {
                    (if (zh) "找到 " else "Found ") + outdatedPip.size +
                        (if (zh) " 個可更新套件。" else " outdated package(s).") + "\\n" +
                        outdatedPip.joinToString("\\n") { "${it.name}: ${it.currentVersion} → ${it.latestVersion}" }
                }
            } catch (e: Exception) {
                output = (if (zh) "更新檢查失敗：" else "Update check failed: ") + (e.message ?: "Unknown error")
            } finally { busy = false }
        }
    }

    fun upgradeAllPip() {
        if (busy) return
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val protectedNames = protectedPipPackages.map(::normalizePackageName).toSet()
        val targets = pipPackages.map { it.substringBefore("==").trim() }
            .filter { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) }
            .filter { name ->
                val normalized = normalizePackageName(name)
                normalized !in protectedNames && normalized !in nativeNames &&
                    aptPackages.none { normalizePackageName(it.substringBefore("==")) == normalized }
            }.distinct()
        val hostFlags = if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else ""
        val command = if (targets.isEmpty()) "python -m pip install --upgrade$hostFlags pip"
            else "python -m pip install --upgrade$hostFlags " + targets.joinToString(" ") { quotePackage(it) }
        scope.launch {
            runOperation(
                "/shell", JSONObject().put("command", command),
                if (zh) "批次更新 PyPI 套件" else "Upgrade all PyPI packages",
                timeoutMs = 900000
            )
        }
    }

    val installed = if (source == "apt") aptPackages else pipPackages
    val filteredInstalled = remember(installed, packageName) {
        if (packageName.isBlank()) installed
        else installed.filter { it.contains(packageName.trim(), ignoreCase = true) }
    }
    val validPackage = packageName.trim().matches(packageNamePattern)
    val catalogMatches = remember(packageName, category, tierFilter) {
        searchNativePackageCatalog(packageName, category).filter { tierFilter == "all" || it.tier == tierFilter }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            // Navigation uses Android's system Back action/gesture; keep the app bar focused on content.
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (zh) "套件管理" else "Package manager",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (zh) "管理 Android 執行環境中的套件" else "Manage packages in the Android runtime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        enabled = !busy && !loading,
                        onClick = { scope.launch { refreshInventory() } }
                    ) { Text(if (loading) "…" else if (zh) "重新整理" else "Refresh") }
                }
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact runtime status card, using the active theme's native Material surface.
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (zh) "執行環境" else "Runtime",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text(
                                        if (hasPython) {
                                            if (zh) "Python 就緒" else "Python ready"
                                        } else {
                                            if (zh) "尚未就緒" else "Not ready"
                                        }
                                    )
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Python", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(pythonVersion, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "裝置架構" else "Architecture",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(arch, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "已安裝" else "Installed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(installed.size.toString(), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "套件來源" else "Package source",
                        style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = source == "apt",
                            onClick = { if (!busy) { source = "apt"; packageName = "" } },
                            label = { Text("APT / pkg") }
                        )
                        FilterChip(
                            selected = source == "pip",
                            onClick = { if (!busy) { source = "pip"; packageName = "" } },
                            label = { Text("PyPI / pip") }
                        )
                    }
                    Text(
                        if (source == "apt") {
                            if (zh) "使用 Termux 官方套件來源。" else "Uses the Termux package repositories."
                        } else {
                            if (zh) "使用 PyPI，並套用 DroidPy 的 Android／Python 相容性規則。" else
                                "Uses PyPI with DroidPy Android/Python compatibility rules."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (zh) "套件維護" else "Package maintenance",
                            style = MaterialTheme.typography.titleSmall)
                        if (source == "pip") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    enabled = !busy && !loading,
                                    modifier = Modifier.weight(1f),
                                    onClick = ::checkOutdatedPip
                                ) { Text(if (zh) "檢查更新" else "Check updates") }
                                TextButton(
                                    enabled = !busy && !loading && pipPackages.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = ::upgradeAllPip
                                ) { Text(if (zh) "全部更新" else "Upgrade all") }
                            }
                            if (outdatedPip.isNotEmpty()) {
                                Text((if (zh) "可更新套件（" else "Updates available (") +
                                    outdatedPip.size + ")",
                                    style = MaterialTheme.typography.labelLarge)
                                outdatedPip.forEach { item ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                            Text("${item.currentVersion} → ${item.latestVersion}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(enabled = !busy, onClick = {
                                            val command = "python -m pip install --upgrade" +
                                                (if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else "") +
                                                " " + quotePackage(item.name)
                                            scope.launch {
                                                runOperation("/shell", JSONObject().put("command", command),
                                                    (if (zh) "更新 " else "Upgrade ") + item.name)
                                            }
                                        }) { Text(if (zh) "更新" else "Update") }
                                    }
                                }
                            }
                        } else {
                            Text(if (zh) "更新 Termux 系統套件與相依項目。" else
                                "Update Termux system packages and dependencies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(
                                enabled = !busy && !loading && aptPackages.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { confirmUpgradeApt = true }
                            ) { Text(if (zh) "更新所有 APT 套件" else "Upgrade all APT packages") }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "搜尋套件" else "Find packages",
                        style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        label = { Text(if (zh) "套件名稱或關鍵字" else "Package name or keyword") },
                        supportingText = {
                            Text(if (zh) "同一欄位可搜尋目錄、篩選已安裝套件，或直接輸入套件名稱操作。" else
                                "Use this field to search the catalog, filter installed packages, or enter a package name.")
                        },
                        trailingIcon = {
                            if (packageName.isNotEmpty()) {
                                TextButton(onClick = { packageName = "" }, enabled = !busy) {
                                    Text(if (zh) "清除" else "Clear")
                                }
                            }
                        }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1.15f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    busy = true
                                    output = if (zh) "正在搜尋套件…" else "Searching packages…"
                                    try {
                                        val command = if (source == "apt") "pkg search " + quotePackage(name)
                                            else "python -m pip index versions " + quotePackage(name)
                                        output = packagePost(endpoint, token, "/shell", JSONObject().put("command", command))
                                    } catch (e: Exception) {
                                        output = e.message ?: "Request failed"
                                    } finally { busy = false }
                                }
                            }
                        ) { Text(if (zh) "搜尋庫" else "Search") }
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    runOperation("/install-stream",
                                        JSONObject().put("mode", if (source == "apt") "pkg" else "pip")
                                            .put("target", name).put("trustedHost", trustedHost),
                                        if (zh) "安裝結果" else "Install result")
                                }
                            }
                        ) { Text(if (zh) "安裝" else "Install") }
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    runOperation("/install-stream",
                                        JSONObject().put("mode", if (source == "apt") "pkg-upgrade" else "pip-upgrade")
                                            .put("target", name).put("trustedHost", trustedHost),
                                        if (zh) "更新結果" else "Upgrade result")
                                }
                            }
                        ) { Text(if (zh) "更新" else "Upgrade") }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (zh) "套件目錄" else "Package catalog",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f))
                        Text("${catalogMatches.size}" + (if (zh) " 項" else " items"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf("all", "popular", "niche").forEach { tier ->
                            FilterChip(
                                selected = tierFilter == tier,
                                onClick = { tierFilter = tier },
                                label = { Text(when (tier) {
                                    "all" -> if (zh) "全部等級" else "All tiers"
                                    "popular" -> if (zh) "常用" else "Popular"
                                    else -> if (zh) "進階" else "Advanced"
                                }) }
                            ,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            selectedContainerColor = Color.Transparent,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )package org.droidpy.next.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun packagePost(endpoint: String, token: String, path: String, body: JSONObject, timeoutMs: Int = 180000): String =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = timeoutMs
            setRequestProperty("X-DroidPy-Token", token)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(raw).optString("error").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: raw.takeIf { it.isNotBlank() } ?: "Request failed"
                error("HTTP " + code + ": " + detail)
            }
            raw
        } finally { c.disconnect() }
    }

private suspend fun packageHealth(endpoint: String, token: String): JSONObject =
    withContext(Dispatchers.IO) {
        val c = (URL(endpoint.trimEnd('/') + "/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 30000
            setRequestProperty("X-DroidPy-Token", token)
        }
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            if (code !in 200..299) error("HTTP " + code + ": " + raw)
            JSONObject(raw)
        } finally { c.disconnect() }
    }

private fun quotePackage(value: String) = "'" + value.replace("'", "'\\''") + "'"

private fun normalizePackageName(value: String) = value.trim().lowercase().replace(Regex("[-_.]+"), "-")

private data class NativeOutdatedPackage(val name: String, val currentVersion: String, val latestVersion: String)

private fun parseNativeOutdatedPackages(raw: String, installedApt: List<String>): List<NativeOutdatedPackage> {
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return emptyList()
    return try {
        val aptNames = installedApt.map { normalizePackageName(it.substringBefore("==")) }.toSet()
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val json = JSONArray(raw.substring(start, end + 1))
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val current = item.optString("version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val latest = item.optString("latest_version").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val normalized = normalizePackageName(name)
            if (current == latest || normalized in aptNames || normalized in nativeNames) null
            else NativeOutdatedPackage(name, current, latest)
        }.sortedBy { it.name.lowercase() }
    } catch (_: Exception) {
        emptyList()
    }
}

private val protectedAptPackages = setOf("apt", "dpkg", "bash", "dash", "coreutils", "python", "python-pip", "busybox", "termux-tools", "libandroid-support", "libc++")
private val protectedPipPackages = setOf("pip", "setuptools", "wheel")

private val packageNamePattern = Regex("[A-Za-z0-9][A-Za-z0-9_.+:-]{0,127}")

private fun JSONObject.readNames(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
}

@Composable
fun NativePackageManagerScreen(
    endpoint: String,
    token: String,
    locale: String,
    trustedHost: Boolean = false,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("apt") }
    var category by remember { mutableStateOf("all") }
    var tierFilter by remember { mutableStateOf("all") }
    var packageName by remember { mutableStateOf("") }
    var output by remember { mutableStateOf(if (zh) "正在讀取套件環境…" else "Loading package environment…") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var hasPython by remember { mutableStateOf(false) }
    var pythonVersion by remember { mutableStateOf("—") }
    var arch by remember { mutableStateOf("—") }
    var aptPackages by remember { mutableStateOf(emptyList<String>()) }
    var pipPackages by remember { mutableStateOf(emptyList<String>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmUpgradeApt by remember { mutableStateOf(false) }
    var showOperationDialog by remember { mutableStateOf(false) }
    var outdatedPip by remember { mutableStateOf(emptyList<NativeOutdatedPackage>()) }

    suspend fun refreshInventory() {
        loading = true
        try {
            val info = packageHealth(endpoint, token)
            hasPython = info.optBoolean("hasPython", false)
            pythonVersion = info.optString("pythonVersion", "—")
            arch = info.optString("arch", "—")
            aptPackages = info.readNames("installedPkgPackages").sortedBy { it.lowercase() }
            pipPackages = info.readNames("installedPipPackages").sortedBy { it.lowercase() }
        } catch (e: Exception) {
            output = (if (zh) "環境讀取失敗：" else "Environment read failed: ") +
                (e.message ?: "Unknown error")
        } finally { loading = false }
    }

    suspend fun runOperation(path: String, body: JSONObject, label: String, timeoutMs: Int = 180000) {
        if (busy) return
        busy = true
        showOperationDialog = true
        try {
            output = label + "\n" + packagePost(endpoint, token, path, body, timeoutMs)
            refreshInventory()
            outdatedPip = emptyList()
        } catch (e: Exception) {
            output = (if (zh) "操作失敗：" else "Operation failed: ") +
                (e.message ?: "Unknown error")
        } finally { busy = false }
    }

    LaunchedEffect(endpoint, token) { refreshInventory() }
    BackHandler(onBack = onClose)

    fun checkOutdatedPip() {
        if (busy) return
        scope.launch {
            busy = true
            showOperationDialog = true
            output = if (zh) "正在檢查 PyPI 套件更新…" else "Checking PyPI package updates…"
            try {
                val raw = packagePost(
                    endpoint, token, "/shell",
                    JSONObject().put("command", "python -m pip list --outdated --format=json")
                )
                outdatedPip = parseNativeOutdatedPackages(raw, aptPackages)
                output = if (outdatedPip.isEmpty()) {
                    if (zh) "檢查完成：沒有可更新的 PyPI 套件。" else "Check complete: no outdated PyPI packages."
                } else {
                    (if (zh) "找到 " else "Found ") + outdatedPip.size +
                        (if (zh) " 個可更新套件。" else " outdated package(s).") + "\\n" +
                        outdatedPip.joinToString("\\n") { "${it.name}: ${it.currentVersion} → ${it.latestVersion}" }
                }
            } catch (e: Exception) {
                output = (if (zh) "更新檢查失敗：" else "Update check failed: ") + (e.message ?: "Unknown error")
            } finally { busy = false }
        }
    }

    fun upgradeAllPip() {
        if (busy) return
        val nativeNames = nativePackageCatalog.filter { it.mode == "pkg" }
            .flatMap { listOf(it.name, it.target) + it.aliases }.map(::normalizePackageName).toSet()
        val protectedNames = protectedPipPackages.map(::normalizePackageName).toSet()
        val targets = pipPackages.map { it.substringBefore("==").trim() }
            .filter { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) }
            .filter { name ->
                val normalized = normalizePackageName(name)
                normalized !in protectedNames && normalized !in nativeNames &&
                    aptPackages.none { normalizePackageName(it.substringBefore("==")) == normalized }
            }.distinct()
        val hostFlags = if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else ""
        val command = if (targets.isEmpty()) "python -m pip install --upgrade$hostFlags pip"
            else "python -m pip install --upgrade$hostFlags " + targets.joinToString(" ") { quotePackage(it) }
        scope.launch {
            runOperation(
                "/shell", JSONObject().put("command", command),
                if (zh) "批次更新 PyPI 套件" else "Upgrade all PyPI packages",
                timeoutMs = 900000
            )
        }
    }

    val installed = if (source == "apt") aptPackages else pipPackages
    val filteredInstalled = remember(installed, packageName) {
        if (packageName.isBlank()) installed
        else installed.filter { it.contains(packageName.trim(), ignoreCase = true) }
    }
    val validPackage = packageName.trim().matches(packageNamePattern)
    val catalogMatches = remember(packageName, category, tierFilter) {
        searchNativePackageCatalog(packageName, category).filter { tierFilter == "all" || it.tier == tierFilter }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            // Navigation uses Android's system Back action/gesture; keep the app bar focused on content.
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (zh) "套件管理" else "Package manager",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (zh) "管理 Android 執行環境中的套件" else "Manage packages in the Android runtime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        enabled = !busy && !loading,
                        onClick = { scope.launch { refreshInventory() } }
                    ) { Text(if (loading) "…" else if (zh) "重新整理" else "Refresh") }
                }
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact runtime status card, using the active theme's native Material surface.
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (zh) "執行環境" else "Runtime",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text(
                                        if (hasPython) {
                                            if (zh) "Python 就緒" else "Python ready"
                                        } else {
                                            if (zh) "尚未就緒" else "Not ready"
                                        }
                                    )
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Python", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(pythonVersion, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "裝置架構" else "Architecture",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(arch, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (zh) "已安裝" else "Installed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(installed.size.toString(), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "套件來源" else "Package source",
                        style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = source == "apt",
                            onClick = { if (!busy) { source = "apt"; packageName = "" } },
                            label = { Text("APT / pkg") }
                        )
                        FilterChip(
                            selected = source == "pip",
                            onClick = { if (!busy) { source = "pip"; packageName = "" } },
                            label = { Text("PyPI / pip") }
                        )
                    }
                    Text(
                        if (source == "apt") {
                            if (zh) "使用 Termux 官方套件來源。" else "Uses the Termux package repositories."
                        } else {
                            if (zh) "使用 PyPI，並套用 DroidPy 的 Android／Python 相容性規則。" else
                                "Uses PyPI with DroidPy Android/Python compatibility rules."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (zh) "套件維護" else "Package maintenance",
                            style = MaterialTheme.typography.titleSmall)
                        if (source == "pip") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    enabled = !busy && !loading,
                                    modifier = Modifier.weight(1f),
                                    onClick = ::checkOutdatedPip
                                ) { Text(if (zh) "檢查更新" else "Check updates") }
                                TextButton(
                                    enabled = !busy && !loading && pipPackages.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = ::upgradeAllPip
                                ) { Text(if (zh) "全部更新" else "Upgrade all") }
                            }
                            if (outdatedPip.isNotEmpty()) {
                                Text((if (zh) "可更新套件（" else "Updates available (") +
                                    outdatedPip.size + ")",
                                    style = MaterialTheme.typography.labelLarge)
                                outdatedPip.forEach { item ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                            Text("${item.currentVersion} → ${item.latestVersion}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(enabled = !busy, onClick = {
                                            val command = "python -m pip install --upgrade" +
                                                (if (trustedHost) " --trusted-host pypi.org --trusted-host files.pythonhosted.org" else "") +
                                                " " + quotePackage(item.name)
                                            scope.launch {
                                                runOperation("/shell", JSONObject().put("command", command),
                                                    (if (zh) "更新 " else "Upgrade ") + item.name)
                                            }
                                        }) { Text(if (zh) "更新" else "Update") }
                                    }
                                }
                            }
                        } else {
                            Text(if (zh) "更新 Termux 系統套件與相依項目。" else
                                "Update Termux system packages and dependencies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(
                                enabled = !busy && !loading && aptPackages.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { confirmUpgradeApt = true }
                            ) { Text(if (zh) "更新所有 APT 套件" else "Upgrade all APT packages") }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (zh) "搜尋套件" else "Find packages",
                        style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        label = { Text(if (zh) "套件名稱或關鍵字" else "Package name or keyword") },
                        supportingText = {
                            Text(if (zh) "同一欄位可搜尋目錄、篩選已安裝套件，或直接輸入套件名稱操作。" else
                                "Use this field to search the catalog, filter installed packages, or enter a package name.")
                        },
                        trailingIcon = {
                            if (packageName.isNotEmpty()) {
                                TextButton(onClick = { packageName = "" }, enabled = !busy) {
                                    Text(if (zh) "清除" else "Clear")
                                }
                            }
                        }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1.15f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    busy = true
                                    output = if (zh) "正在搜尋套件…" else "Searching packages…"
                                    try {
                                        val command = if (source == "apt") "pkg search " + quotePackage(name)
                                            else "python -m pip index versions " + quotePackage(name)
                                        output = packagePost(endpoint, token, "/shell", JSONObject().put("command", command))
                                    } catch (e: Exception) {
                                        output = e.message ?: "Request failed"
                                    } finally { busy = false }
                                }
                            }
                        ) { Text(if (zh) "搜尋庫" else "Search") }
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    runOperation("/install-stream",
                                        JSONObject().put("mode", if (source == "apt") "pkg" else "pip")
                                            .put("target", name).put("trustedHost", trustedHost),
                                        if (zh) "安裝結果" else "Install result")
                                }
                            }
                        ) { Text(if (zh) "安裝" else "Install") }
                        TextButton(
                            enabled = !busy && validPackage,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            onClick = {
                                val name = packageName.trim()
                                scope.launch {
                                    runOperation("/install-stream",
                                        JSONObject().put("mode", if (source == "apt") "pkg-upgrade" else "pip-upgrade")
                                            .put("target", name).put("trustedHost", trustedHost),
                                        if (zh) "更新結果" else "Upgrade result")
                                }
                            }
                        ) { Text(if (zh) "更新" else "Upgrade") }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (zh) "套件目錄" else "Package catalog",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f))
                        Text("${catalogMatches.size}" + (if (zh) " 項" else " items"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf("all", "popular", "niche").forEach { tier ->
                            FilterChip(
                                selected = tierFilter == tier,
                                onClick = { tierFilter = tier },
                                label = { Text(when (tier) {
                                    "all" -> if (zh) "全部等級" else "All tiers"
                                    "popular" -> if (zh) "常用" else "Popular"
                                    else -> if (zh) "進階" else "Advanced"
                                }) }
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        nativePackageCategories.forEach { id ->
                            val label = when (id) {
                                "all" -> if (zh) "全部" else "All"
                                "crawler" -> if (zh) "爬蟲網路" else "Crawler"
                                "data" -> if (zh) "科學數據" else "Data"
                                "media" -> if (zh) "影音文件" else "Media"
                                "web" -> if (zh) "Web API" else "Web/API"
                                "niche" -> if (zh) "進階套件" else "Advanced"
                                else -> if (zh) "系統工具" else "System"
                            }
                            FilterChip(
                                selected = category == id,
                                onClick = { category = id },
                                label = { Text(label) }
                            ,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            selectedContainerColor = Color.Transparent,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )
