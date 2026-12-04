package org.droidpy.next

import android.os.Bundle
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import android.os.Build
import android.os.Environment
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.droidpy.next.data.files.NativeWorkspaceSession
import org.droidpy.next.EmbeddedTermuxBridge
import org.droidpy.next.runtime.TermuxRuntimeManager
import org.droidpy.next.ui.settings.NativeTerminalScreen
import org.droidpy.next.ui.settings.NativeSettingsHub
import org.droidpy.next.ui.settings.NativePackageManagerScreen
import org.droidpy.next.ui.settings.NativePythonEnvironmentScreen
import org.droidpy.next.ui.settings.NativeStorageManagerScreen
import org.droidpy.next.ui.settings.NativeAboutScreen
import org.droidpy.next.ui.settings.NativeUpdaterScreen
import org.droidpy.next.ui.settings.NativeUpdaterDownloadState
import org.droidpy.next.ui.settings.NativeSettingsFileItem
import org.droidpy.next.ui.browser.NativeCrawlerBrowserScreen
import org.droidpy.next.ui.examples.NativeExamplesScreen
import org.droidpy.next.ui.scene.NativeAtmosphereSurface
import org.droidpy.next.ui.layout.DroidPyAdaptiveWorkspace
import org.droidpy.next.ui.layout.DroidPyWorkspacePane
import org.droidpy.next.ui.interaction.GestureCoordinator
import org.droidpy.next.ui.interaction.GestureOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.delay



private suspend fun postNativeBridge(endpoint: String, token: String, path: String) =
    withContext(Dispatchers.IO) {
        val connection = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 12000
            setRequestProperty("X-DroidPy-Token", token)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            connection.outputStream.use { it.write(JSONObject().toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                error("Bridge HTTP $code: $detail")
            }
        } finally { connection.disconnect() }
    }

private suspend fun streamNativePython(
    endpoint: String, token: String, entry: String, files: JSONArray,
    path: String = "/run-stream", onOutput: (String) -> Unit
): Int = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10000
        readTimeout = 0
        setRequestProperty("X-DroidPy-Token", token)
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        doOutput = true
    }
    try {
        val payload = JSONObject().put("entry", entry).put("files", files)
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            error("Python 執行請求失敗（HTTP $code）：$detail")
        }
        var exitCode = -1
        val reader = connection.inputStream.bufferedReader(Charsets.UTF_8)
        try {
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                val event = try { JSONObject(line) } catch (_: Exception) { continue }
                when (event.optString("type")) {
                    "stdout" -> {
                        val output = event.optString("data")
                        if (output.isNotEmpty()) withContext(Dispatchers.Main) { onOutput(output) }
                    }
                    "done" -> exitCode = event.optInt("exitCode", -1)
                }
            }
        } finally {
            reader.close()
        }
        exitCode
    } finally { connection.disconnect() }
}

private const val DROIDPY_SIGNING_CERT_SHA256 = "353F581792A659420EAF1E8EC278E7F5F78C8B13F767EA0A9E3DDEA682AEB818"

private suspend fun downloadNativeApk(
    downloadUrl: String, fileName: String, expectedSha256: String?, expectedSize: Long,
    targetDirectory: File, onProgress: (Int, Long, Long) -> Unit
): File = withContext(Dispatchers.IO) {
    val uri = Uri.parse(downloadUrl)
    require(uri.scheme == "https" && uri.host == "github.com") { "更新下載來源不受信任" }
    val safeName = fileName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
    require(safeName.endsWith(".apk", ignoreCase = true)) { "更新檔案不是 APK" }
    targetDirectory.mkdirs()
    val target = File(targetDirectory, safeName)
    val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 20000
        readTimeout = 30000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "DroidPy-Android-Updater")
        setRequestProperty("Accept", "application/octet-stream")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("APK 下載失敗（HTTP $code）")
        val total = connection.contentLengthLong.takeIf { it > 0L } ?: expectedSize
        val digest = MessageDigest.getInstance("SHA-256")
        var received = 0L
        connection.inputStream.use { input ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    received += count
                    val progress = if (total > 0L) ((received * 100L) / total).toInt().coerceIn(0, 100) else -1
                    withContext(Dispatchers.Main) { onProgress(progress, received, total) }
                }
                output.fd.sync()
            }
        }
        if (expectedSize > 0L && received != expectedSize) error("APK 檔案大小驗證失敗")
        val actualSha = digest.digest().joinToString("") { "%02X".format(it) }
        if (!expectedSha256.isNullOrBlank() && !actualSha.equals(expectedSha256, ignoreCase = true)) error("APK SHA-256 驗證失敗")
        target
    } catch (error: Exception) {
        target.delete()
        throw error
    } finally { connection.disconnect() }
}

private fun launchVerifiedApkInstaller(context: Context, apk: File): Boolean {
    require(apk.isFile && apk.length() > 0L) { "找不到已下載的 APK" }
    val info = context.packageManager.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        ?: error("APK 格式或簽名無效")
    require(info.packageName == context.packageName) { "更新 APK 與目前 Beta 套件不相符" }
    val fingerprints = (info.signingInfo?.apkContentsSigners ?: emptyArray()).map { signature ->
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02X".format(it) }
    }
    require(fingerprints.any { it.equals(DROIDPY_SIGNING_CERT_SHA256, ignoreCase = true) }) {
        "APK 簽名與原始 DroidPy 簽名不一致，已阻止安裝"
    }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return false
    }
    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    context.startActivity(Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })
    return true
}

class MainActivity : ComponentActivity() {
    private val termuxRuntimeManager by lazy { TermuxRuntimeManager(applicationContext) }
    private var termuxBridge by mutableStateOf<EmbeddedTermuxBridge?>(null)
    private var termuxRuntimeStatus by mutableStateOf("正在準備 Termux…")

    private fun shareCrashReport() {
        val report = File(filesDir, "crash-reports/latest.txt")
        if (!report.isFile) {
            android.widget.Toast.makeText(this, "目前沒有可分享的閃退診斷紀錄", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", report)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "DroidPy Beta 閃退診斷紀錄")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, "分享診斷紀錄"))
        } catch (error: Exception) {
            android.widget.Toast.makeText(this, "無法分享診斷紀錄：${error.message}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences = remember { getSharedPreferences("droidpy_appearance", MODE_PRIVATE) }
            var selectedTheme by remember {
                mutableStateOf(ThemePreset.entries.firstOrNull {
                    it.name == preferences.getString("theme_preset", ThemePreset.DARK.name)
                } ?: ThemePreset.DARK)
            }
            var scenePreset by remember {
                mutableStateOf(ScenePreset.entries.firstOrNull {
                    it.name == preferences.getString("scene_preset", ScenePreset.AUTO.name)
                } ?: ScenePreset.AUTO)
            }
            var paneOpacity by remember { mutableStateOf(preferences.getFloat("paper_opacity_percent", 18f)) }
            var sceneLightingColors by remember(scenePreset) {
                mutableStateOf(sceneColorsForSolarTime(scenePreset, LocalDateTime.now()))
            }
            LaunchedEffect(scenePreset) {
                while (true) {
                    sceneLightingColors = sceneColorsForSolarTime(scenePreset, LocalDateTime.now())
                    delay(60_000L)
                }
            }
            DroidPyTheme(selectedTheme, paneOpacity, sceneLightingColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Transparent,
                    contentColor = selectedTheme.onBackground
                ) {
                    WorkspaceFoundation(
                        preset = selectedTheme,
                        onPresetChange = {
                            selectedTheme = it
                            preferences.edit().putString("theme_preset", it.name).apply()
                        },
                        scenePreset = scenePreset,
                        sceneColors = sceneLightingColors,
                        onSceneChange = {
                            scenePreset = it
                            preferences.edit().putString("scene_preset", it.name).apply()
                        },
                        paneOpacity = paneOpacity,
                        onPaneOpacityChange = {
                            paneOpacity = it
                            preferences.edit().putFloat("paper_opacity_percent", it).apply()
                        },
                        termuxBridge = termuxBridge,
                        termuxRuntimeManager = termuxRuntimeManager,
                        termuxRuntimeStatus = termuxRuntimeStatus,
                        onShareCrashReport = { shareCrashReport() }
                    )
                }
            }
        }
        lifecycleScope.launch {
            termuxRuntimeStatus = "正在準備 Termux 環境…"
            var startedBridge: EmbeddedTermuxBridge? = null
            try {
                val readyBridge = withContext(Dispatchers.IO) {
                    termuxRuntimeManager.initializeAndStart()
                }
                startedBridge = readyBridge

                // Start the bridge immediately. First-use Python installation is
                // launched by the visible PTY terminal so all pkg output stays there.
                termuxBridge = readyBridge
                termuxRuntimeStatus = "Termux 已就緒；首次 Python 初始化會直接顯示在終端機"
            } catch (error: Exception) {
                // Keep a successfully started bridge available so the user can retry
                // setup directly in the terminal if later package operations fail.
                termuxBridge = startedBridge
                termuxRuntimeStatus = "Termux／Python 初始化失敗：${error.message ?: error.javaClass.simpleName}"
            }
        }
    }
}


@Composable
private fun DroidPyActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        colors = colors ?: ButtonDefaults.textButtonColors(
            contentColor = scheme.primary,
            disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.55f)
        ),
        content = content
    )
}

private fun colorLuminance(color: Color): Float {
    fun channel(value: Float): Float = if (value <= 0.04045f) value / 12.92f else Math.pow(((value + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * channel(color.red) + 0.7152f * channel(color.green) + 0.0722f * channel(color.blue)
}

private fun compositeColor(foreground: Color, background: Color, alpha: Float): Color {
    val a = alpha.coerceIn(0f, 1f)
    return Color(
        red = foreground.red * a + background.red * (1f - a),
        green = foreground.green * a + background.green * (1f - a),
        blue = foreground.blue * a + background.blue * (1f - a),
        alpha = 1f
    )
}

private fun contrastRatio(a: Color, b: Color): Float {
    val first = colorLuminance(a)
    val second = colorLuminance(b)
    val lighter = maxOf(first, second)
    val darker = minOf(first, second)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun bestReadableForeground(background: Color): Color =
    if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) Color.White else Color(0xFF101318)

/**
 * Keep the active theme's own foreground hue instead of switching every label
 * to generic black/white. Only move toward a neutral endpoint when the actual
 * glass-composited scene would otherwise make the text fail WCAG contrast.
 */
private fun readableThemeForeground(preferred: Color, background: Color): Color {
    if (contrastRatio(preferred, background) >= 4.5f) return preferred
    val target = bestReadableForeground(background)
    var low = 0f
    var high = 1f
    repeat(18) {
        val amount = (low + high) / 2f
        val candidate = compositeColor(target, preferred, amount)
        if (contrastRatio(candidate, background) >= 4.5f) high = amount else low = amount
    }
    return compositeColor(target, preferred, high)
}

private fun ensureReadableAccent(accent: Color, background: Color, themeForeground: Color): Color {
    if (contrastRatio(accent, background) >= 4.5f) return accent
    val target = readableThemeForeground(themeForeground, background)
    var low = 0f
    var high = 1f
    repeat(18) {
        val amount = (low + high) / 2f
        val candidate = compositeColor(target, accent, amount)
        if (contrastRatio(candidate, background) >= 4.5f) high = amount else low = amount
    }
    return compositeColor(target, accent, high)
}

/**
 * The four scene swatches represent sky, atmospheric light, terrain and water.
 * Weight them by their approximate visible area rather than treating all four
 * as interchangeable. The pane value is opacity (not transparency), matching
 * the alpha applied to the real Compose glass sheet below the controls.
 */
private fun sceneColorsForSolarTime(scenePreset: ScenePreset, now: LocalDateTime): List<Color> {
    val seasonalPreset = if (scenePreset.name == "AUTO") {
        val seasonName = when (now.monthValue) {
            in 3..5 -> "SPRING"
            in 6..8 -> "SUMMER"
            in 9..11 -> "AUTUMN"
            else -> "WINTER"
        }
        ScenePreset.entries.first { it.name == seasonName }
    } else scenePreset
    val base = seasonalPreset.colors
    if (base.isEmpty()) return emptyList()

    val hour = now.hour + now.minute / 60f + now.second / 3600f
    fun smooth(edge0: Float, edge1: Float, value: Float): Float {
        val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    val daylight = smooth(4.8f, 8.2f, hour) * (1f - smooth(16.8f, 20.8f, hour))
    val dawn = (1f - smooth(4.8f, 8.8f, hour)) * smooth(3.5f, 5.5f, hour)
    val dusk = smooth(16.2f, 20.4f, hour) * (1f - smooth(20.4f, 22.0f, hour))
    val twilight = maxOf(dawn, dusk)
    val night = 1f - daylight
    val nightTones = listOf(
        Color(0xFF081327), Color(0xFF192338),
        Color(0xFF111C29), Color(0xFF071824)
    )
    val duskTone = if (seasonalPreset.name == "AUTUMN") Color(0xFFB96E58) else Color(0xFFB875A0)
    return base.mapIndexed { index, color ->
        val nightAmount = night * if (index == 0) 0.78f else 0.66f
        val nightColor = compositeColor(nightTones.getOrElse(index) { nightTones.last() }, color, nightAmount)
        val duskAmount = twilight * if (index == 1 || index == 3) 0.22f else 0.10f
        compositeColor(duskTone, nightColor, duskAmount)
    }
}

private fun adaptiveWorkspaceBackground(preset: ThemePreset, sceneColors: List<Color>, paneOpacity: Float): Color {
    val backdrop = when {
        sceneColors.isEmpty() -> preset.background
        sceneColors.size == 1 -> sceneColors.first()
        else -> {
            val weights = floatArrayOf(0.38f, 0.22f, 0.24f, 0.16f)
            val total = weights.take(sceneColors.size.coerceAtMost(weights.size)).sum()
            Color(
                red = sceneColors.take(4).mapIndexed { index, color -> color.red * weights[index] }.sum() / total,
                green = sceneColors.take(4).mapIndexed { index, color -> color.green * weights[index] }.sum() / total,
                blue = sceneColors.take(4).mapIndexed { index, color -> color.blue * weights[index] }.sum() / total,
                alpha = 1f
            )
        }
    }
    val paperOpacity = paneOpacity.coerceIn(0f, 100f) / 100f
    return compositeColor(preset.surface, backdrop, paperOpacity)
}

@Composable
private fun DroidPyTheme(
    preset: ThemePreset,
    paneTransparency: Float,
    sceneColors: List<Color>,
    content: @Composable () -> Unit
) {
    val effectiveBackground = adaptiveWorkspaceBackground(preset, sceneColors, paneTransparency)
    val effectiveLight = colorLuminance(effectiveBackground) >= 0.179f
    val foreground = readableThemeForeground(preset.onBackground, effectiveBackground)
    val muted = compositeColor(foreground, effectiveBackground, 0.76f)
    val primary = ensureReadableAccent(preset.primary, effectiveBackground, preset.onBackground)
    val secondary = ensureReadableAccent(preset.secondary, effectiveBackground, preset.onBackground)
    val adaptiveSurface = preset.surface
    val readableOutline = compositeColor(foreground, adaptiveSurface, 0.30f)
    val readableOutlineVariant = compositeColor(foreground, adaptiveSurface, 0.17f)

    // Define the complete semantic palette instead of relying on Material defaults
    // for secondary/unselected controls. Every screen inherits the active preset.
    val readableMuted = muted
    val outline = readableOutline
    val outlineVariant = readableOutlineVariant
    val onAccent = bestReadableForeground(primary)
    val errorColor = if (effectiveLight) Color(0xFFB3261E) else Color(0xFFFFB4AB)
    val common = if (effectiveLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onAccent,
            primaryContainer = primary.copy(alpha = 0.18f),
            onPrimaryContainer = bestReadableForeground(primary),
            secondary = secondary,
            onSecondary = bestReadableForeground(secondary),
            secondaryContainer = secondary.copy(alpha = 0.22f),
            onSecondaryContainer = readableThemeForeground(preset.onSurface, adaptiveSurface),
            tertiary = secondary,
            onTertiary = bestReadableForeground(secondary),
            background = effectiveBackground,
            onBackground = foreground,
            surface = adaptiveSurface,
            onSurface = readableThemeForeground(preset.onSurface, adaptiveSurface),
            surfaceVariant = adaptiveSurface.copy(alpha = 0.96f),
            onSurfaceVariant = readableMuted,
            surfaceTint = primary,
            inverseSurface = readableThemeForeground(preset.onSurface, adaptiveSurface),
            inverseOnSurface = adaptiveSurface,
            error = errorColor,
            onError = Color.White,
            outline = outline,
            outlineVariant = outlineVariant
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onAccent,
            primaryContainer = primary.copy(alpha = 0.24f),
            onPrimaryContainer = bestReadableForeground(primary),
            secondary = secondary,
            onSecondary = bestReadableForeground(secondary),
            secondaryContainer = secondary.copy(alpha = 0.20f),
            onSecondaryContainer = readableThemeForeground(preset.onSurface, adaptiveSurface),
            tertiary = secondary,
            onTertiary = bestReadableForeground(secondary),
            background = effectiveBackground,
            onBackground = foreground,
            surface = adaptiveSurface,
            onSurface = readableThemeForeground(preset.onSurface, adaptiveSurface),
            surfaceVariant = adaptiveSurface.copy(alpha = 0.96f),
            onSurfaceVariant = readableMuted,
            surfaceTint = primary,
            inverseSurface = readableThemeForeground(preset.onSurface, adaptiveSurface),
            inverseOnSurface = adaptiveSurface,
            error = errorColor,
            onError = Color.White,
            outline = outline,
            outlineVariant = outlineVariant
        )
    }
    MaterialTheme(colorScheme = common, content = content)
}

@Composable
private fun WorkspaceFoundation(
    preset: ThemePreset,
    onPresetChange: (ThemePreset) -> Unit,
    scenePreset: ScenePreset,
    sceneColors: List<Color>,
    onSceneChange: (ScenePreset) -> Unit,
    paneOpacity: Float,
    onPaneOpacityChange: (Float) -> Unit,
    termuxBridge: EmbeddedTermuxBridge?,
    termuxRuntimeManager: TermuxRuntimeManager,
    termuxRuntimeStatus: String,
    onShareCrashReport: () -> Unit
) {
    val effectiveLight = colorLuminance(adaptiveWorkspaceBackground(preset, sceneColors, paneOpacity)) >= 0.179f
    // The renderer exposes separate scene palette stops. Give the editor and
    // terminal their own regional foreground/accent profile instead of making
    // both panes inherit one averaged screen-wide foreground.
    val editorSceneColor = sceneColors.getOrNull(1) ?: preset.background
    val terminalSceneColor = sceneColors.getOrNull(2) ?: preset.background
    val editorEffectiveBackground = adaptiveWorkspaceBackground(preset, listOf(editorSceneColor), paneOpacity)
    val terminalEffectiveBackground = adaptiveWorkspaceBackground(preset, listOf(terminalSceneColor), paneOpacity)
    val editorForeground = readableThemeForeground(preset.onBackground, editorEffectiveBackground)
    val terminalForeground = readableThemeForeground(preset.onBackground, terminalEffectiveBackground)
    val baseColorScheme = MaterialTheme.colorScheme
    val editorPrimary = ensureReadableAccent(preset.primary, editorEffectiveBackground, preset.onBackground)
    val terminalPrimary = ensureReadableAccent(preset.primary, terminalEffectiveBackground, preset.onBackground)
    val editorColors = baseColorScheme.copy(
        primary = editorPrimary,
        onPrimary = bestReadableForeground(editorPrimary),
        secondary = ensureReadableAccent(preset.secondary, editorEffectiveBackground, preset.onBackground),
        onBackground = editorForeground,
        onSurface = editorForeground,
        onSurfaceVariant = compositeColor(editorForeground, editorEffectiveBackground, 0.76f),
        background = editorEffectiveBackground,
        outline = compositeColor(editorForeground, editorEffectiveBackground, 0.30f),
        outlineVariant = compositeColor(editorForeground, editorEffectiveBackground, 0.17f)
    )
    val terminalColors = baseColorScheme.copy(
        primary = terminalPrimary,
        onPrimary = bestReadableForeground(terminalPrimary),
        secondary = ensureReadableAccent(preset.secondary, terminalEffectiveBackground, preset.onBackground),
        onBackground = terminalForeground,
        onSurface = terminalForeground,
        onSurfaceVariant = compositeColor(terminalForeground, terminalEffectiveBackground, 0.76f),
        background = terminalEffectiveBackground,
        outline = compositeColor(terminalForeground, terminalEffectiveBackground, 0.30f),
        outlineVariant = compositeColor(terminalForeground, terminalEffectiveBackground, 0.17f)
    )
    val defaultSource = "# 歡迎使用 DroidPy ${org.droidpy.next.BuildConfig.VERSION_NAME}\n\nprint(\"Hello, DroidPy!\")"
    val appContext = LocalContext.current
    val workspaceSession = remember(appContext) { NativeWorkspaceSession(appContext) }
    var workspaceState by remember { mutableStateOf<NativeWorkspaceSession.State?>(null) }
    var source by remember { mutableStateOf(defaultSource) }
    val editorPreferences = remember(appContext) { appContext.getSharedPreferences("droidpy_editor", android.content.Context.MODE_PRIVATE) }
    var editorFontSize by remember { mutableStateOf(editorPreferences.getInt("font_size", 14)) }
    var editorTabSize by remember { mutableStateOf(editorPreferences.getInt("tab_size", 4)) }
    var editorSymbolBar by remember { mutableStateOf(editorPreferences.getBoolean("symbol_bar", true)) }
    var editorStatus by remember { mutableStateOf("正在載入本機工作區…") }
    LaunchedEffect(workspaceSession) {
        val opened = withContext(Dispatchers.IO) {
            workspaceSession.open(defaultSource)
        }
        when (opened) {
            is NativeWorkspaceSession.OpenResult.Ready -> {
                workspaceState = opened.state
                source = opened.state.draft.content
                editorStatus = when {
                    opened.state.recoveredUnsavedDraft -> "已復原草稿"
                    opened.state.recoveryConflict -> "草稿已保留，待確認"
                    else -> "已載入"
                }
            }
            is NativeWorkspaceSession.OpenResult.Failed -> {
                editorStatus = "本機保存初始化失敗：${opened.reason}"
            }
        }
    }
    val saveScope = rememberCoroutineScope()
    val autosaveDraft = workspaceState?.draft?.withContent(source)
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestAutosaveDraft = rememberUpdatedState(autosaveDraft)
    var settingsTool by remember { mutableStateOf<String?>(null) }
    val latestSettingsTool = rememberUpdatedState(settingsTool)
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showCrawlerBrowser by remember { mutableStateOf(false) }
    var showExamples by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var settingsInitialCategory by remember { mutableStateOf("外觀與背景") }
    var storageRefreshKey by remember { mutableStateOf(0) }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { storageRefreshKey++ }

    // Ask for shared-storage access on first launch instead of silently leaving
    // the file manager without the permission it needs.
    var storagePermissionPrompted by remember {
        mutableStateOf(appContext.getSharedPreferences("droidpy_storage", Context.MODE_PRIVATE)
            .getBoolean("permission_prompted", false))
    }
    LaunchedEffect(storagePermissionPrompted) {
        if (!storagePermissionPrompted) {
            val readGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                appContext, android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val writeGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                appContext, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!readGranted || !writeGranted) {
                appContext.getSharedPreferences("droidpy_storage", Context.MODE_PRIVATE)
                    .edit().putBoolean("permission_prompted", true).apply()
                storagePermissionPrompted = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    appContext.applicationInfo.targetSdkVersion >= Build.VERSION_CODES.R) {
                    val permissionIntent = Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${appContext.packageName}")
                    )
                    try { appContext.startActivity(permissionIntent) }
                    catch (_: Exception) {
                        appContext.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                } else {
                    storagePermissionLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.READ_EXTERNAL_STORAGE,
                            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                        )
                    )
                }
            } else {
                storagePermissionPrompted = true
            }
        }
    }
    var updaterDownloadState by remember { mutableStateOf(NativeUpdaterDownloadState()) }
    var downloadedApkName by remember { mutableStateOf<String?>(null) }
    var newFileName by remember { mutableStateOf("") }

    LaunchedEffect(autosaveDraft) {
        val draft = autosaveDraft ?: return@LaunchedEffect
        if (!draft.isDirty) return@LaunchedEffect
        delay(350)
        val persisted = withContext(Dispatchers.IO) {
            workspaceSession.persistDraft(draft)
        }
        editorStatus = if (persisted) "草稿已暫存" else "草稿暫存失敗"
    }

    DisposableEffect(lifecycleOwner, workspaceSession) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                latestAutosaveDraft.value?.let { draft ->
                    saveScope.launch(Dispatchers.IO) {
                        workspaceSession.persistDraft(draft)
                    }
                }
            } else if (event == Lifecycle.Event.ON_RESUME && latestSettingsTool.value == "storage") {
                storageRefreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Keep startup/version diagnostics out of the user's interactive terminal.
    var terminal by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(true) }
    var tabletSplitEnabled by remember { mutableStateOf(true) }
    var splitRatio by remember { mutableStateOf(0.58f) }

    // Shared execution state; each pane owns its own visible controls.
    val onRunOrStopScript: () -> Unit = {
        if (isRunning) {
            saveScope.launch {
                try {
                    postNativeBridge(termuxRuntimeManager.endpoint, termuxRuntimeManager.token, "/stop")
                    terminal += "\n[DroidPy] 已送出停止要求。\n"
                } catch (error: Exception) {
                    terminal += "\n[DroidPy] 停止失敗：${error.message}\n"
                }
            }
        } else {
            val draft = autosaveDraft
            if (draft == null || termuxBridge == null) {
                terminal += "\n[DroidPy] Termux 尚未就緒，無法執行。\n"
            } else {
                isRunning = true
                isPaused = false
                showEditor = false
                terminal += "\n[DroidPy] 正在執行 ${draft.fileName}…\n"
                saveScope.launch {
                    try {
                        val saved = withContext(Dispatchers.IO) {
                            workspaceSession.saveDraft(draft, System.currentTimeMillis())
                        }
                        val committed = when (saved) {
                            is NativeWorkspaceSession.SaveResult.Saved -> saved.state
                            NativeWorkspaceSession.SaveResult.Conflict -> error("檔案版本衝突，草稿已保留；請先處理衝突再執行。")
                            is NativeWorkspaceSession.SaveResult.Failed -> error(saved.reason)
                        }
                        workspaceState = committed
                        source = committed.draft.content
                        val staged = JSONArray()
                        committed.snapshot.files.forEach { file ->
                            staged.put(JSONObject().put("name", file.name).put("content", file.content))
                        }
                        val exitCode = streamNativePython(
                            termuxRuntimeManager.endpoint, termuxRuntimeManager.token,
                            committed.draft.fileName, staged
                        ) { output -> terminal = (terminal + output).takeLast(120000) }
                        terminal += "\n[DroidPy] 程式結束，Exit code: $exitCode\n"
                    } catch (error: Exception) {
                        terminal += "\n[DroidPy] 執行失敗：${error.message ?: error.javaClass.simpleName}\n"
                    } finally {
                        isRunning = false
                        isPaused = false
                    }
                }
            }
        }
    }
    val onPauseOrResumeScript: () -> Unit = {
        if (isRunning) saveScope.launch {
            try {
                val nextPaused = !isPaused
                postNativeBridge(
                    termuxRuntimeManager.endpoint,
                    termuxRuntimeManager.token,
                    if (nextPaused) "/pause" else "/resume"
                )
                isPaused = nextPaused
                terminal += if (nextPaused) "\n[DroidPy] 已暫停執行。\n" else "\n[DroidPy] 已繼續執行。\n"
            } catch (error: Exception) {
                terminal += "\n[DroidPy] 暫停／繼續失敗：${error.message}\n"
            }
        }
    }
    val onSaveDraft: () -> Unit = {
        val draft = autosaveDraft
        if (draft == null) {
            editorStatus = "工作區尚未就緒"
        } else {
            saveScope.launch {
                when (val result = withContext(Dispatchers.IO) {
                    workspaceSession.saveDraft(draft, System.currentTimeMillis())
                }) {
                    is NativeWorkspaceSession.SaveResult.Saved -> {
                        workspaceState = result.state
                        source = result.state.draft.content
                        editorStatus = "已儲存"
                    }
                    NativeWorkspaceSession.SaveResult.Conflict -> editorStatus = "檔案版本衝突，草稿已保留"
                    is NativeWorkspaceSession.SaveResult.Failed -> editorStatus = result.reason
                }
            }
        }
    }

    // One coordinator arbitrates gestures across the workspace and every settings surface.
    val gestureCoordinator = remember { GestureCoordinator() }
    DisposableEffect(lifecycleOwner, gestureCoordinator) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) gestureCoordinator.cancelAll()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            gestureCoordinator.cancelAll()
        }
    }

    BoxWithAdaptiveLayout { isWide ->
        BackHandler(
            enabled = showNewFileDialog || showCrawlerBrowser || showExamples || showSettings || (!isWide && !showEditor),
            onBack = {
                when {
                    showNewFileDialog -> showNewFileDialog = false
                    showExamples -> showExamples = false
                    showCrawlerBrowser -> showCrawlerBrowser = false
                    showSettings -> showSettings = false
                    !isWide && !showEditor -> showEditor = true
                }
            }
        )
        var navigationDragOwned by remember { mutableStateOf(false) }
        var navigationDragDistance by remember { mutableStateOf(0f) }
        var navigationDragHandled by remember { mutableStateOf(false) }
        val navigationDragThreshold = with(LocalDensity.current) { 72.dp.toPx() }
        Box(
            modifier = Modifier.fillMaxSize().pointerInput(isWide, tabletSplitEnabled) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        navigationDragDistance = 0f
                        navigationDragHandled = false
                        navigationDragOwned = (!isWide || !tabletSplitEnabled) &&
                            gestureCoordinator.tryAcquire(GestureOwner.WORKSPACE_NAVIGATION)
                    },
                    onHorizontalDrag = { change, delta ->
                        if (navigationDragOwned &&
                            gestureCoordinator.owns(GestureOwner.WORKSPACE_NAVIGATION) &&
                            !navigationDragHandled) {
                            navigationDragDistance += delta
                            if (navigationDragDistance <= -navigationDragThreshold && showEditor) {
                                showEditor = false
                                navigationDragHandled = true
                            } else if (navigationDragDistance >= navigationDragThreshold && !showEditor) {
                                showEditor = true
                                navigationDragHandled = true
                            }
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        if (navigationDragOwned) gestureCoordinator.release(GestureOwner.WORKSPACE_NAVIGATION)
                        navigationDragOwned = false
                    },
                    onDragCancel = {
                        if (navigationDragOwned) gestureCoordinator.release(GestureOwner.WORKSPACE_NAVIGATION)
                        navigationDragOwned = false
                    }
                )
            }
        ) {
            NativeAtmosphereSurface(scenePreset.rendererIndex, Modifier.fillMaxSize())
            // One adjustable translucent paper sheet spans the entire workspace.
            Box(Modifier.fillMaxSize().background(preset.surface.copy(alpha = (paneOpacity / 100f).coerceIn(0f, 1f))))
            Column(
                modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = if (isWide) 12.dp else 8.dp, vertical = 0.dp)
            ) {
                // Global top navigation: settings and destinations share one aligned row.
                Row(
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DroidPyActionButton(
                        onClick = {
                            settingsInitialCategory = "外觀與背景"
                            showSettings = true
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "設定", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    if (isWide) {
                        DroidPyActionButton(
                            onClick = { tabletSplitEnabled = !tabletSplitEnabled },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.ViewColumn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Text(if (tabletSplitEnabled) "單窗" else "分割", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    listOf("編輯器", "終端機", "檔案", "瀏覽器").forEachIndexed { index, label ->
                        val selected = when (index) {
                            0 -> showEditor
                            1 -> !showEditor
                            else -> false
                        }
                        DroidPyActionButton(
                            onClick = {
                                when (index) {
                                    0 -> showEditor = true
                                    1 -> showEditor = false
                                    2 -> {
                                        settingsInitialCategory = "專案檔案"
                                        showSettings = true
                                    }
                                    3 -> showCrawlerBrowser = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(when (index) { 0 -> Icons.Outlined.Code; 1 -> Icons.Outlined.Terminal; 2 -> Icons.Outlined.FolderOpen; else -> Icons.Outlined.Language }, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                Text(label,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (isRunning) {
                                TextButton(onClick = onPauseOrResumeScript,
                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { Icon(if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp)); Text(if (isPaused) "繼續" else "暫停", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                                }
                            }
                            TextButton(
                                enabled = isRunning || source.isNotBlank(),
                                onClick = onRunOrStopScript,
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { Icon(if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp)); Text(if (isRunning) "停止" else "執行", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                            }
                        }
                    }
                }

                DroidPyAdaptiveWorkspace(
                    activePane = if (showEditor) DroidPyWorkspacePane.EDITOR else DroidPyWorkspacePane.TERMINAL,
                    editorContent = {
                        MaterialTheme(colorScheme = editorColors) {
                        EditorPane(
                            source = source,
                            fileName = workspaceState?.draft?.fileName ?: "main.py",
                            onSourceChange = { source = it },
                            opacity = paneOpacity,
                            modifier = Modifier.fillMaxSize(),
                            editorFontSize = editorFontSize,
                            editorTabSize = editorTabSize,
                            editorSymbolBar = editorSymbolBar,
                            symbolsAtBottom = isWide,
                            syntaxPalette = preset.syntaxFor(colorLuminance(editorEffectiveBackground) >= 0.179f).copy(keyword = editorPrimary),
                            isScriptRunning = isRunning,
                            isScriptPaused = isPaused,
                            showExecutionControls = !isWide,
                            onRunOrStopScript = onRunOrStopScript,
                            onPauseOrResumeScript = onPauseOrResumeScript,
                            onSave = onSaveDraft,
                            onOpenExamples = { showExamples = true },
                            onNewFile = { newFileName = ""; showNewFileDialog = true }
                        )
                        }
                    },
                    terminalContent = {
                        MaterialTheme(colorScheme = terminalColors) {
                        RuntimeTerminalPane(
                            bridge = termuxBridge,
                            runtimeManager = termuxRuntimeManager,
                            runtimeStatus = termuxRuntimeStatus,
                            externalOutput = terminal,
                            transparency = paneOpacity,
                            isScriptRunning = isRunning,
                            isScriptPaused = isPaused,
                            onRunOrStopScript = onRunOrStopScript,
                            onPauseOrResumeScript = onPauseOrResumeScript,
                            showExecutionControls = !isWide,
                            modifier = Modifier.fillMaxSize()
                        )
                        }
                    },
                    splitEnabled = tabletSplitEnabled,
                    splitRatio = splitRatio,
                    onSplitRatioChange = { splitRatio = it },
                    gestureCoordinator = gestureCoordinator,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .padding(top = 0.dp)
                )


            }
        }
    }
    if (showCrawlerBrowser) {
        NativeCrawlerBrowserScreen(
            workspaceDir = termuxRuntimeManager.workspaceDir,
            onClose = { showCrawlerBrowser = false },
            onCookiesCaptured = { count, host ->
                terminal = (terminal + "\n[DroidPy] 已擷取 $count 筆 Cookie（$host），cookies.json 已保存至 Termux 工作目錄。\n").takeLast(120000)
                showEditor = true
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showExamples) {
        NativeExamplesScreen(
            onClose = { showExamples = false },
            onUseExample = { requestedName, exampleSource ->
                val currentDraft = autosaveDraft
                val currentState = workspaceState
                if (currentDraft == null || currentState == null) {
                    editorStatus = "工作區尚未就緒"
                    showExamples = false
                } else {
                    val now = System.currentTimeMillis()
                    val existing = currentState.snapshot.files.firstOrNull {
                        it.content == exampleSource
                    }
                    val targetName = if (existing != null) requestedName else {
                        val stem = requestedName.removeSuffix(".py")
                        var candidate = requestedName
                        var suffix = 1
                        while (currentState.snapshot.files.any { it.name.equals(candidate, ignoreCase = true) }) {
                            candidate = "${stem}_${suffix++}.py"
                        }
                        candidate
                    }
                    showExamples = false
                    saveScope.launch {
                        editorStatus = "正在載入範例"
                        val opened = if (existing != null) {
                            withContext(Dispatchers.IO) {
                                workspaceSession.activateFile(existing.id, currentDraft, now)
                            }
                        } else {
                            withContext(Dispatchers.IO) {
                                workspaceSession.createFile(targetName, currentDraft, now)
                            }
                        }
                        when (opened) {
                            is NativeWorkspaceSession.OpenResult.Ready -> {
                                if (existing != null) {
                                    workspaceState = opened.state
                                    source = opened.state.draft.content
                                    editorStatus = "已開啟範例"
                                } else {
                                    when (val saved = withContext(Dispatchers.IO) {
                                        workspaceSession.saveDraft(opened.state.draft.withContent(exampleSource), now)
                                    }) {
                                        is NativeWorkspaceSession.SaveResult.Saved -> {
                                            workspaceState = saved.state
                                            source = saved.state.draft.content
                                            editorStatus = "範例已建立"
                                        }
                                        NativeWorkspaceSession.SaveResult.Conflict -> editorStatus = "範例保存衝突，草稿已保留"
                                        is NativeWorkspaceSession.SaveResult.Failed -> editorStatus = saved.reason
                                    }
                                }
                            }
                            is NativeWorkspaceSession.OpenResult.Failed -> editorStatus = opened.reason
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showSettings) {
        Box(
            Modifier.fillMaxSize().pointerInput(gestureCoordinator) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val acquired = gestureCoordinator.tryAcquire(GestureOwner.OVERLAY)
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        if (acquired) gestureCoordinator.release(GestureOwner.OVERLAY)
                    }
                }
            }
        ) {
        when (settingsTool) {
            "packages" -> NativePackageManagerScreen(
                endpoint = termuxRuntimeManager.endpoint,
                token = termuxRuntimeManager.token,
                locale = "zh-TW",
                onClose = { settingsTool = null },
                modifier = Modifier.fillMaxSize()
            )
            "python" -> NativePythonEnvironmentScreen(
                endpoint = termuxRuntimeManager.endpoint,
                token = termuxRuntimeManager.token,
                locale = "zh-TW",
                onClose = { settingsTool = null },
                modifier = Modifier.fillMaxSize()
            )
            "about" -> NativeAboutScreen(
                versionName = org.droidpy.next.BuildConfig.VERSION_NAME,
                locale = "zh-TW",
                onClose = { settingsTool = null },
                onOpenUpdater = { settingsTool = "updater" },
                onShareCrashReport = onShareCrashReport,
                modifier = Modifier.fillMaxSize()
            )
            "updater" -> NativeUpdaterScreen(
                currentVersion = org.droidpy.next.BuildConfig.VERSION_NAME,
                isBetaBuild = org.droidpy.next.BuildConfig.FLAVOR == "beta",
                downloadState = updaterDownloadState,
                onDownloadApk = { url, fileName, sha256, sizeBytes ->
                    saveScope.launch {
                        updaterDownloadState = NativeUpdaterDownloadState(status = "downloading", progress = -1, fileName = fileName, message = "正在下載並驗證原始簽名…")
                        try {
                            val file = downloadNativeApk(url, fileName, sha256, sizeBytes, File(appContext.filesDir, "updates")) { progress, received, total ->
                                updaterDownloadState = NativeUpdaterDownloadState(
                                    status = "downloading", progress = progress, downloadedBytes = received, totalBytes = total,
                                    fileName = fileName,
                                    message = if (total > 0L) "已下載 ${received / 1024} / ${total / 1024} KB" else "已下載 ${received / 1024} KB"
                                )
                            }
                            downloadedApkName = file.name
                            val launched = launchVerifiedApkInstaller(appContext, file)
                            updaterDownloadState = NativeUpdaterDownloadState(
                                status = if (launched) "installing" else "permission", progress = 100,
                                downloadedBytes = file.length(), totalBytes = file.length(), fileName = file.name,
                                message = if (launched) "APK 已驗證，已交給 Android 系統安裝器" else "請允許 DroidPy 安裝未知應用，返回後點擊「繼續安裝」"
                            )
                        } catch (error: Exception) {
                            updaterDownloadState = NativeUpdaterDownloadState(status = "error", fileName = fileName, message = error.message ?: "下載或簽名驗證失敗")
                        }
                    }
                },
                onInstallDownloaded = {
                    saveScope.launch {
                        val name = downloadedApkName
                        if (name.isNullOrBlank()) {
                            updaterDownloadState = updaterDownloadState.copy(status = "error", message = "尚未下載 APK")
                        } else try {
                            val launched = launchVerifiedApkInstaller(appContext, File(appContext.filesDir, "updates/$name"))
                            updaterDownloadState = updaterDownloadState.copy(
                                status = if (launched) "installing" else "permission",
                                message = if (launched) "已開啟 Android 系統安裝器" else "尚未允許安裝未知應用，請完成授權後再試"
                            )
                        } catch (error: Exception) {
                            updaterDownloadState = updaterDownloadState.copy(status = "error", message = error.message ?: "無法安裝 APK")
                        }
                    }
                },
                onClose = { settingsTool = null },
                locale = "zh-TW",
                modifier = Modifier.fillMaxSize()
            )
            "storage" -> NativeStorageManagerScreen(
                endpoint = termuxRuntimeManager.endpoint,
                token = termuxRuntimeManager.token,
                locale = "zh-TW",
                onClose = { settingsTool = null },
                onRequestPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && appContext.applicationInfo.targetSdkVersion >= Build.VERSION_CODES.R) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:${appContext.packageName}")
                        )
                        try { appContext.startActivity(intent) }
                        catch (_: Exception) {
                            appContext.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        }
                    } else {
                        storagePermissionLauncher.launch(
                            arrayOf(
                                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        )
                    }
                },
                refreshKey = storageRefreshKey,
                workspaceFiles = workspaceState?.snapshot?.files ?: emptyList(),
                modifier = Modifier.fillMaxSize()
            )
            else -> NativeSettingsHub(
            initialCategory = settingsInitialCategory,
            themeOptions = ThemePreset.entries.map { it.label },
            selectedTheme = preset.label,
            onThemeChange = { label ->
                ThemePreset.entries.firstOrNull { it.label == label }?.let(onPresetChange)
            },
            sceneOptions = ScenePreset.entries.map { it.label },
            selectedScene = scenePreset.label,
            onSceneChange = { label ->
                ScenePreset.entries.firstOrNull { it.label == label }?.let(onSceneChange)
            },
            opacity = paneOpacity,
            onOpacityChange = onPaneOpacityChange,
            editorFontSize = editorFontSize,
            onEditorFontSizeChange = { editorFontSize = it; editorPreferences.edit().putInt("font_size", it).apply() },
            editorTabSize = editorTabSize,
            onEditorTabSizeChange = { editorTabSize = it; editorPreferences.edit().putInt("tab_size", it).apply() },
            editorSymbolBar = editorSymbolBar,
            onEditorSymbolBarChange = { editorSymbolBar = it; editorPreferences.edit().putBoolean("symbol_bar", it).apply() },
            runtimeStatus = termuxRuntimeStatus,
            versionName = org.droidpy.next.BuildConfig.VERSION_NAME,
            bridgePort = org.droidpy.next.BuildConfig.BRIDGE_PORT,
            files = workspaceState?.snapshot?.files?.map {
                NativeSettingsFileItem(it.id, it.name, it.updatedAt)
            } ?: emptyList(),
            activeFileId = workspaceState?.snapshot?.activeFileId,
            onSelectFile = { fileId ->
                val draft = autosaveDraft
                if (draft != null) {
                    showSettings = false
                    saveScope.launch {
                        editorStatus = "切換檔案中"
                        when (val opened = withContext(Dispatchers.IO) {
                            workspaceSession.activateFile(fileId, draft, System.currentTimeMillis())
                        }) {
                            is NativeWorkspaceSession.OpenResult.Ready -> {
                                workspaceState = opened.state
                                source = opened.state.draft.content
                                editorStatus = "已載入"
                                showEditor = true
                            }
                            is NativeWorkspaceSession.OpenResult.Failed -> editorStatus = opened.reason
                        }
                    }
                }
            },
            onCreateFile = { requestedName ->
                val draft = autosaveDraft
                if (draft == null) {
                    editorStatus = "工作區尚未就緒"
                } else {
                    saveScope.launch {
                        editorStatus = "建立檔案中"
                        when (val opened = withContext(Dispatchers.IO) {
                            workspaceSession.createFile(requestedName, draft, System.currentTimeMillis())
                        }) {
                            is NativeWorkspaceSession.OpenResult.Ready -> {
                                workspaceState = opened.state
                                source = opened.state.draft.content
                                editorStatus = "已建立"
                            }
                            is NativeWorkspaceSession.OpenResult.Failed -> editorStatus = opened.reason
                        }
                    }
                }
            },
            onRenameFile = { fileId, requestedName ->
                val draft = autosaveDraft
                if (draft == null) {
                    editorStatus = "工作區尚未就緒"
                } else {
                    saveScope.launch {
                        editorStatus = "重新命名中"
                        when (val opened = withContext(Dispatchers.IO) {
                            workspaceSession.renameFile(fileId, requestedName, draft, System.currentTimeMillis())
                        }) {
                            is NativeWorkspaceSession.OpenResult.Ready -> {
                                workspaceState = opened.state
                                source = opened.state.draft.content
                                editorStatus = "已重新命名"
                            }
                            is NativeWorkspaceSession.OpenResult.Failed -> editorStatus = opened.reason
                        }
                    }
                }
            },
            onDeleteFile = { fileId ->
                val draft = autosaveDraft
                if (draft == null) {
                    editorStatus = "工作區尚未就緒"
                } else {
                    saveScope.launch {
                        editorStatus = "刪除檔案中"
                        when (val opened = withContext(Dispatchers.IO) {
                            workspaceSession.deleteFile(fileId, draft, System.currentTimeMillis())
                        }) {
                            is NativeWorkspaceSession.OpenResult.Ready -> {
                                workspaceState = opened.state
                                source = opened.state.draft.content
                                editorStatus = "已刪除"
                            }
                            is NativeWorkspaceSession.OpenResult.Failed -> editorStatus = opened.reason
                        }
                    }
                }
            },
            onOpenTerminal = {
                settingsTool = null
                showSettings = false
                showEditor = false
            },
            onOpenPackageManager = { settingsTool = "packages" },
            onOpenPythonEnvironment = { settingsTool = "python" },
            onOpenStorageManager = { settingsTool = "storage"; storageRefreshKey++ },
            onOpenAbout = { settingsTool = "about" },
            onClose = { settingsTool = null; showSettings = false },
            gestureCoordinator = gestureCoordinator,
            modifier = Modifier.fillMaxSize()
        )
        }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("新增 Python 檔案") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    singleLine = true,
                    label = { Text("檔案名稱") },
                    placeholder = { Text("例如：tools") }
                )
            },
            confirmButton = {
                DroidPyActionButton(onClick = {
                    val draft = autosaveDraft
                    val requestedName = newFileName.trim()
                    if (draft == null) {
                        editorStatus = "工作區尚未就緒"
                    } else if (requestedName.isBlank()) {
                        editorStatus = "請輸入檔案名稱"
                    } else {
                        showNewFileDialog = false
                        saveScope.launch {
                            editorStatus = "建立檔案中"
                            when (val opened = withContext(Dispatchers.IO) {
                                workspaceSession.createFile(
                                    requestedName, draft, System.currentTimeMillis()
                                )
                            }) {
                                is NativeWorkspaceSession.OpenResult.Ready -> {
                                    workspaceState = opened.state
                                    source = opened.state.draft.content
                                    editorStatus = "已建立"
                                }
                                is NativeWorkspaceSession.OpenResult.Failed -> {
                                    editorStatus = opened.reason
                                }
                            }
                        }
                    }
                }) {
                    Text("建立")
                }
            },
            dismissButton = {
                DroidPyActionButton(onClick = { showNewFileDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

}

@Composable
private fun DynamicSceneBackground(scene: ScenePreset) {
    var currentTime by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    var elapsed by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            currentTime = java.time.LocalDateTime.now()
        }
    }
    // Drive the atmosphere from the display frame clock instead of a 50 ms timer.
    // This avoids timer drift and keeps wind, rain, water and particles moving continuously.
    // The effect is cancelled automatically when this background leaves composition.
    LaunchedEffect(Unit) {
        var previousFrame = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (previousFrame != 0L) {
                val deltaSeconds = ((frameNanos - previousFrame) / 1_000_000_000f)
                    .coerceIn(0f, 0.05f)
                elapsed += deltaSeconds
            }
            previousFrame = frameNanos
        }
    }

    val month = currentTime.monthValue
    val hour = currentTime.hour
    val season = if (scene != ScenePreset.AUTO) scene else when (month) {
        in 3..5 -> ScenePreset.SPRING
        in 6..8 -> ScenePreset.SUMMER
        in 9..11 -> ScenePreset.AUTUMN
        else -> ScenePreset.WINTER
    }
    val phase = when (hour) {
        in 5..9 -> 0 // dawn
        in 10..15 -> 1 // noon
        in 16..18 -> 2 // sunset
        in 19..21 -> 3 // evening
        else -> 4 // deep night
    }
    // Preserve the legacy DynamicAtmosphere3D schedule exactly:
    // dawn 05-10, noon 10-16, sunset 16-19, evening 19-22, night otherwise.
    // Autumn foliage is a seasonal layer of its own, not a replacement for petals.
    val effect = when (phase) {
        0 -> if (season == ScenePreset.WINTER) 1 else 0
        1 -> when (season) {
            ScenePreset.SUMMER -> 2
            ScenePreset.WINTER -> 1
            else -> 0
        }
        2 -> if (season == ScenePreset.WINTER) 1 else 0
        3 -> when (season) {
            ScenePreset.WINTER -> 1
            ScenePreset.SUMMER, ScenePreset.AUTUMN -> 2
            else -> 4
        }
        else -> if (season == ScenePreset.WINTER) 1 else 4
    }
    val seasonColors = season.colors
    val skyTop = when (phase) {
        0 -> Color(0xFF5C527F)
        1 -> seasonColors[0]
        2 -> Color(0xFF694B6D)
        3 -> Color(0xFF211D4B)
        else -> Color(0xFF080F29)
    }
    val horizon = when (phase) {
        0 -> if (season == ScenePreset.WINTER) Color(0xFFE2D8EA) else Color(0xFFF5C2CF)
        1 -> seasonColors[1]
        2 -> if (season == ScenePreset.AUTUMN) Color(0xFFF2A35C) else Color(0xFFF0A6C8)
        3 -> Color(0xFF4A356C)
        else -> Color(0xFF182A4C)
    }
    val themeBase = MaterialTheme.colorScheme.background

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(skyTop, horizon, seasonColors[2]), endY = h * 0.74f))

        // Atmospheric clouds: overlapping translucent volumes, not flat UI gradients.
        for (i in 0..5) {
            val cloudDrift = elapsed * (2.2f + (i % 3) * 0.55f)
            val cx = (w * (0.10f + i * 0.17f) + cloudDrift) % (w * 1.22f) - w * 0.08f
            val cy = h * (0.19f + (i % 3) * 0.055f) + kotlin.math.sin(elapsed * 0.09f + i) * h * 0.004f
            val cloudColor = if (phase >= 3) Color(0xFF9DAED0) else Color(0xFFFFF4F2)
            val alpha = if (phase >= 3) 0.075f else 0.13f
            drawCircle(cloudColor.copy(alpha = alpha), w * 0.065f, Offset(cx, cy))
            drawCircle(cloudColor.copy(alpha = alpha * 0.82f), w * 0.048f, Offset(cx + w * 0.045f, cy + h * 0.012f))
        }

        val sunX = when (phase) {
            0 -> w * 0.24f
            1 -> w * 0.68f
            2 -> w * 0.80f
            else -> w * 0.78f
        }
        val sunY = when (phase) {
            0, 2 -> h * 0.31f
            1 -> h * 0.18f
            else -> h * 0.19f
        }
        if (phase <= 2) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(seasonColors[3].copy(alpha = 0.72f), seasonColors[3].copy(alpha = 0.03f)),
                    center = Offset(sunX, sunY), radius = w * 0.20f
                ), radius = w * 0.20f, center = Offset(sunX, sunY)
            )
            drawCircle(seasonColors[3].copy(alpha = 0.92f), w * 0.034f, Offset(sunX, sunY))
        } else {
            val moon = Offset(w * 0.79f, h * 0.18f)
            drawCircle(Color(0xFFDCE8FA).copy(alpha = 0.88f), w * 0.026f, moon)
            drawCircle(Color(0xFF182447), w * 0.024f, Offset(moon.x + w * 0.012f, moon.y - h * 0.008f))
        }

        // Far and near mountain ranges create layered depth and atmospheric perspective.
        val farPeak = Path().apply {
            moveTo(0f, h * 0.55f); lineTo(w * 0.18f, h * 0.31f); lineTo(w * 0.31f, h * 0.47f)
            lineTo(w * 0.49f, h * 0.27f); lineTo(w * 0.69f, h * 0.51f)
            lineTo(w * 0.84f, h * 0.34f); lineTo(w, h * 0.50f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farPeak, Brush.verticalGradient(
            listOf(seasonColors[2].copy(alpha = 0.76f), skyTop.copy(alpha = 0.95f)), endY = h * 0.82f))
        val nearPeak = Path().apply {
            moveTo(0f, h * 0.64f); lineTo(w * 0.16f, h * 0.45f); lineTo(w * 0.28f, h * 0.59f)
            lineTo(w * 0.43f, h * 0.43f); lineTo(w * 0.59f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.44f); lineTo(w, h * 0.61f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearPeak, Brush.verticalGradient(
            listOf(seasonColors[2], Color(0xFF101B28)), endY = h))

        // Snow caps are seasonal geometry, not just a winter color filter.
        if (season == ScenePreset.WINTER) {
            val snowCap = Path().apply {
                moveTo(w * 0.18f, h * 0.31f); lineTo(w * 0.145f, h * 0.365f)
                lineTo(w * 0.18f, h * 0.35f); lineTo(w * 0.205f, h * 0.39f); close()
                moveTo(w * 0.49f, h * 0.27f); lineTo(w * 0.455f, h * 0.335f)
                lineTo(w * 0.49f, h * 0.318f); lineTo(w * 0.525f, h * 0.37f); close()
                moveTo(w * 0.84f, h * 0.34f); lineTo(w * 0.81f, h * 0.39f)
                lineTo(w * 0.84f, h * 0.375f); lineTo(w * 0.87f, h * 0.41f); close()
            }
            drawPath(snowCap, Color(0xFFEAF4FF).copy(alpha = 0.86f))
        }

        val lakeTop = h * 0.61f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(seasonColors[2].copy(alpha = 0.96f), Color(0xFF142C3C), Color(0xFF07121D)),
                startY = lakeTop, endY = h
            ), topLeft = Offset(0f, lakeTop), size = Size(w, h - lakeTop)
        )
        // Lake reflections drift continuously with the wind instead of remaining static.
        for (i in 0..34) {
            val depth = i / 34f
            val y = lakeTop + h * (0.018f + depth * 0.34f)
            val span = w * (0.08f + depth * 0.26f) * (0.45f + 0.55f * kotlin.math.abs(kotlin.math.sin(i * 0.73f)))
            val center = w * 0.52f + kotlin.math.sin(elapsed * (0.22f + depth * 0.12f) + i * 0.61f) * w * (0.012f + depth * 0.018f)
            val shimmer = 0.045f + (0.5f + 0.5f * kotlin.math.sin(elapsed * 1.35f + i * 0.82f)) * 0.095f
            drawLine(seasonColors[3].copy(alpha = shimmer * (1f - depth * 0.42f)),
                Offset(center - span, y), Offset(center + span, y + kotlin.math.sin(elapsed * 0.7f + i) * 1.8f),
                strokeWidth = 0.8f + (i % 3) * 0.55f)
        }
        // A thin veil of mist moves slowly along the distant shoreline.
        for (i in 0..4) {
            val hazeY = lakeTop - h * (0.018f + i * 0.009f)
            val hazeAlpha = (0.035f - i * 0.004f).coerceAtLeast(0.012f)
            drawLine(Color(0xFFDDE8F4).copy(alpha = hazeAlpha),
                Offset(0f, hazeY + kotlin.math.sin(elapsed * 0.12f + i) * 2f),
                Offset(w, hazeY), strokeWidth = h * 0.008f)
        }

        // Foreground pine crowns sway gently in the breeze.
        for (i in 0..8) {
            val x = w * (0.04f + i * 0.115f)
            val base = h * (0.76f + (i % 3) * 0.045f)
            val treeH = h * (0.18f + (i % 4) * 0.025f)
            val sway = kotlin.math.sin(elapsed * (0.48f + (i % 3) * 0.08f) + i * 1.7f) * treeH * 0.035f
            val tree = Path().apply {
                moveTo(x + sway, base - treeH); lineTo(x - treeH * 0.34f, base - treeH * 0.42f)
                lineTo(x - treeH * 0.19f + sway * 0.42f, base - treeH * 0.42f)
                lineTo(x - treeH * 0.43f, base - treeH * 0.08f)
                lineTo(x + treeH * 0.43f, base - treeH * 0.08f)
                lineTo(x + treeH * 0.19f + sway * 0.42f, base - treeH * 0.42f)
                lineTo(x + treeH * 0.34f + sway, base - treeH); close()
            }
            drawPath(tree, Color(0xFF08151B).copy(alpha = 0.78f))
        }

        // A warm glass-front cabin anchors the environment and reflects on the lake.
        val cabinLeft = w * 0.77f
        val cabinTop = h * 0.57f
        val cabinWidth = w * 0.17f
        val cabinHeight = h * 0.16f
        drawRect(Color(0xFF17232B), Offset(cabinLeft, cabinTop), Size(cabinWidth, cabinHeight))
        val roof = Path().apply {
            moveTo(cabinLeft - w * 0.025f, cabinTop + h * 0.015f)
            lineTo(cabinLeft + cabinWidth * 0.50f, cabinTop - h * 0.075f)
            lineTo(cabinLeft + cabinWidth + w * 0.025f, cabinTop + h * 0.015f)
            close()
        }
        drawPath(roof, Color(0xFF101923))
        drawRect(Color(0xFFFFC477).copy(alpha = 0.76f),
            Offset(cabinLeft + cabinWidth * 0.16f, cabinTop + cabinHeight * 0.24f),
            Size(cabinWidth * 0.20f, cabinHeight * 0.32f))
        drawRect(Color(0xFFFFC477).copy(alpha = 0.68f),
            Offset(cabinLeft + cabinWidth * 0.61f, cabinTop + cabinHeight * 0.24f),
            Size(cabinWidth * 0.20f, cabinHeight * 0.32f))

        // Seasonal movement: petals, maple leaves, crystalline snow, rain, or starlight.
        for (i in 0..48) {
            val seedX = ((i * 79f) % w)
            val drift = kotlin.math.sin(elapsed * 0.7f + i * 1.31f) * w * 0.025f
            val fallRate = when (effect) { 1 -> 42f; 2 -> 260f; 3 -> 62f; else -> 34f }
            val y = ((i * 47f + elapsed * fallRate * (0.55f + (i % 5) * 0.13f)) % h)
            val x = (seedX + drift + w) % w
            when (effect) {
                0 -> {
                    val petal = Path().apply {
                        moveTo(x, y - 4f); lineTo(x + 3.5f, y); lineTo(x, y + 4f); lineTo(x - 3.5f, y); close()
                    }
                    drawPath(petal, Color(0xFFFFC7DE).copy(alpha = 0.70f))
                }
                1 -> drawCircle(Color(0xFFEAF4FF).copy(alpha = 0.78f),
                    1.4f + (i % 4) * 0.65f, Offset(x, y))
                2 -> drawLine(Color(0xFFD9EFFF).copy(alpha = 0.38f),
                    Offset(x, y), Offset(x - 3f, y + 14f + (i % 4) * 3f), strokeWidth = 1.2f)
                3 -> {
                    val leaf = Path().apply {
                        moveTo(x, y - 5f); lineTo(x + 4f, y - 1f); lineTo(x + 2f, y + 5f)
                        lineTo(x - 3f, y + 2f); close()
                    }
                    drawPath(leaf, Color(0xFFFFB45D).copy(alpha = 0.76f))
                }
                else -> {
                    val twinkle = 0.35f + (0.5f + 0.5f * kotlin.math.sin(elapsed * 1.7f + i)) * 0.55f
                    drawCircle(Color(0xFFE6EEFF).copy(alpha = twinkle),
                        0.9f + (i % 3) * 0.55f, Offset(seedX, (i * 61f) % (h * 0.55f)))
                }
            }
        }
        // Spring's sakura layer is independent of rain/starlight, so blossoms remain
        // part of the landscape throughout the day and gently reappear at night.
        if (season == ScenePreset.SPRING) {
            for (i in 0..17) {
                val petalX = ((i * 83f + kotlin.math.sin(elapsed * 0.34f + i * 1.7f) * w * 0.04f + w) % w)
                val petalY = ((i * 71f + elapsed * (17f + (i % 4) * 5f)) % h)
                val sway = kotlin.math.sin(elapsed * 0.9f + i * 1.31f) * 4.5f
                val petal = Path().apply {
                    moveTo(petalX, petalY - 5f)
                    quadraticTo(petalX + 6f + sway, petalY - 2f, petalX + 2f, petalY + 5f)
                    quadraticTo(petalX - 5f - sway, petalY + 3f, petalX, petalY - 5f)
                    close()
                }
                val blush = if (i % 3 == 0) Color(0xFFFFE5EF) else Color(0xFFFFBFD7)
                drawPath(petal, blush.copy(alpha = 0.38f + (i % 4) * 0.09f))
            }
            // Defocused blossom glints create a soft, elegant foreground bokeh.
            for (i in 0..6) {
                val bx = (w * (0.08f + i * 0.14f) + kotlin.math.sin(elapsed * 0.18f + i) * 12f)
                val by = h * (0.32f + (i % 3) * 0.16f)
                val pulse = 0.10f + (0.5f + 0.5f * kotlin.math.sin(elapsed * 0.7f + i * 1.4f)) * 0.12f
                drawCircle(Color(0xFFFFD9E8).copy(alpha = pulse), 5f + (i % 3) * 2f, Offset(bx, by))
            }
        }
        // Autumn maple leaves remain visible independently of the time-of-day effect.
        if (season == ScenePreset.AUTUMN) {
            for (i in 0..22) {
                val leafX = ((i * 97f) % w + kotlin.math.sin(elapsed * 0.42f + i * 1.17f) * w * 0.035f + w) % w
                val leafY = ((i * 59f + elapsed * (46f + (i % 4) * 11f)) % h)
                val rotation = kotlin.math.sin(elapsed * 0.8f + i * 0.91f) * 5f
                val leaf = Path().apply {
                    moveTo(leafX, leafY - 5f)
                    lineTo(leafX + 4f + rotation, leafY - 1f)
                    lineTo(leafX + 2f, leafY + 5f)
                    lineTo(leafX - 3f - rotation, leafY + 2f)
                    close()
                }
                val leafColor = if (i % 3 == 0) Color(0xFFE7A05A) else if (i % 3 == 1) Color(0xFFC96B45) else Color(0xFFFFC477)
                drawPath(leaf, leafColor.copy(alpha = 0.68f))
            }
        }
        // Warm summer fireflies drift near the shoreline at dusk and night.
        if (season == ScenePreset.SUMMER && phase >= 2) {
            for (i in 0..9) {
                val fx = (w * (0.07f + i * 0.091f) + kotlin.math.sin(elapsed * 0.31f + i * 1.8f) * 13f)
                val fy = h * (0.64f + (i % 4) * 0.065f) + kotlin.math.cos(elapsed * 0.42f + i) * 7f
                val glow = 0.22f + (0.5f + 0.5f * kotlin.math.sin(elapsed * 2.1f + i * 1.6f)) * 0.58f
                drawCircle(Color(0xFFFFE6A8).copy(alpha = glow * 0.22f), 6f, Offset(fx, fy))
                drawCircle(Color(0xFFFFF1C2).copy(alpha = glow), 1.2f, Offset(fx, fy))
            }
        }
        if (phase >= 3) {
            for (i in 0..11) {
                val x = (w * (0.06f + i * 0.079f) + kotlin.math.sin(elapsed * 0.45f + i) * 8f)
                val y = h * (0.72f + (i % 4) * 0.045f)
                val glow = 0.28f + (0.5f + 0.5f * kotlin.math.sin(elapsed * 1.8f + i)) * 0.52f
                drawCircle(Color(0xFFFFE6A8).copy(alpha = glow), 2.2f, Offset(x, y))
            }
        }
        drawRect(themeBase.copy(alpha = if (phase >= 3) 0.10f else 0.06f))
    }
}

private class PythonSyntaxTransformation(
    private val keywordColor: Color,
    private val stringColor: Color,
    private val numberColor: Color,
    private val commentColor: Color,
    private val builtinColor: Color,
    private val functionColor: Color,
    private val booleanColor: Color,
    private val operatorColor: Color,
    private val defaultColor: Color
) : androidx.compose.ui.text.input.VisualTransformation {
    // Keep token classes visually distinct, following the old CodeMirror editor:
    // keywords, strings, numbers, comments, built-ins, calls and operators each
    // have their own color instead of tinting every token with the UI theme.
    private val tokens = Regex(
        """(?s)(\"{3}.*?\"{3}|'{3}.*?'{3}|\"(?:\\.|[^\"\\])*\"|'(?:\\.|[^'\\])*')|(#[^\r\n]*)|(\b(?:False|True|None)\b)|(\b(?:and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|nonlocal|not|or|pass|raise|return|try|while|with|yield)\b)|(\b\d+(?:\.\d+)?\b)|(\b(?:print|len|range|str|int|float|list|dict|set|tuple|bool|open|enumerate|zip|map|filter|sum|min|max|abs|super|self)\b)|(\b[A-Za-z_]\w*(?=\s*\())|([+*/%=<>!&|^~:-]+)"""
    )

    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val output = androidx.compose.ui.text.buildAnnotatedString {
            var cursor = 0
            tokens.findAll(text.text).forEach { match ->
                if (match.range.first > cursor) append(text.text.substring(cursor, match.range.first))
                val token = match.value
                val color = when {
                    match.groups[1] != null -> stringColor
                    match.groups[2] != null -> commentColor
                    match.groups[3] != null -> booleanColor
                    match.groups[4] != null -> keywordColor
                    match.groups[5] != null -> numberColor
                    match.groups[6] != null -> builtinColor
                    match.groups[7] != null -> functionColor
                    match.groups[8] != null -> operatorColor
                    else -> defaultColor
                }
                pushStyle(androidx.compose.ui.text.SpanStyle(color = color))
                append(token)
                pop()
                cursor = match.range.last + 1
            }
            if (cursor < text.length) append(text.text.substring(cursor))
        }
        return androidx.compose.ui.text.input.TransformedText(
            output,
            androidx.compose.ui.text.input.OffsetMapping.Identity
        )
    }
}

private fun applyPythonEditorInput(
    previous: androidx.compose.ui.text.input.TextFieldValue,
    incoming: androidx.compose.ui.text.input.TextFieldValue,
    tabSize: Int
): androidx.compose.ui.text.input.TextFieldValue {
    val insertedLength = incoming.text.length - previous.text.length
    if (insertedLength != 1 || !incoming.selection.collapsed) return incoming

    var insertion = 0
    val limit = minOf(previous.text.length, incoming.text.length)
    while (insertion < limit && previous.text[insertion] == incoming.text[insertion]) {
        insertion++
    }
    if (insertion != previous.selection.start.coerceIn(0, previous.text.length)) return incoming

    val typed = incoming.text.getOrNull(insertion) ?: return incoming
    val closingFor = mapOf('(' to ')', '[' to ']', '{' to '}')
    val closingChars = setOf(')', ']', '}')

    // Move over an existing closing bracket instead of duplicating it.
    if (typed in closingChars && previous.text.getOrNull(previous.selection.start) == typed) {
        return androidx.compose.ui.text.input.TextFieldValue(
            text = incoming.text.removeRange(insertion, insertion + 1),
            selection = androidx.compose.ui.text.TextRange(insertion + 1)
        )
    }

    // Insert a matching bracket and leave the caret between the pair.
    val closing = closingFor[typed]
    if (closing != null) {
        if (incoming.text.getOrNull(insertion + 1) == closing) return incoming
        return androidx.compose.ui.text.input.TextFieldValue(
            text = incoming.text.substring(0, insertion + 1) + closing +
                incoming.text.substring(insertion + 1),
            selection = androidx.compose.ui.text.TextRange(insertion + 1)
        )
    }

    // Preserve the current indentation on Enter; add one level after a Python colon.
    if (typed == '\n') {
        val lineStart = incoming.text.lastIndexOf('\n', insertion - 1).let { it + 1 }
        val currentLine = incoming.text.substring(lineStart, insertion)
        val baseIndent = currentLine.takeWhile { it == ' ' || it == '\t' }
        val nextChar = incoming.text.getOrNull(insertion + 1)
        val indent = when {
            currentLine.trimEnd().endsWith(":") -> baseIndent + " ".repeat(tabSize.coerceIn(2, 8))
            nextChar != null && nextChar in closingChars && baseIndent.length >= tabSize ->
                baseIndent.dropLast(tabSize)
            else -> baseIndent
        }
        if (indent.isNotEmpty()) {
            val caret = insertion + 1 + indent.length
            return androidx.compose.ui.text.input.TextFieldValue(
                text = incoming.text.substring(0, insertion + 1) + indent +
                    incoming.text.substring(insertion + 1),
                selection = androidx.compose.ui.text.TextRange(caret)
            )
        }
    }
    return incoming
}

@Composable
private fun EditorPane(
    source: String,
    fileName: String = "main.py",
    onSourceChange: (String) -> Unit,
    opacity: Float,
    modifier: Modifier = Modifier,
    editorFontSize: Int = 14,
    editorTabSize: Int = 4,
    editorSymbolBar: Boolean = true,
    symbolsAtBottom: Boolean = false,
    syntaxPalette: SyntaxPalette,
    isScriptRunning: Boolean = false,
    isScriptPaused: Boolean = false,
    showExecutionControls: Boolean = true,
    onRunOrStopScript: () -> Unit = {},
    onPauseOrResumeScript: () -> Unit = {},
    onSave: () -> Unit = {},
    onOpenExamples: () -> Unit = {},
    onNewFile: () -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var editorValue by remember {
        mutableStateOf(
            androidx.compose.ui.text.input.TextFieldValue(
                text = source,
                selection = androidx.compose.ui.text.TextRange(source.length)
            )
        )
    }
    var editHistory by remember { mutableStateOf(listOf(source)) }
    var historyIndex by remember { mutableStateOf(0) }
    val pushHistory: (String) -> Unit = { nextText ->
        if (editHistory.getOrNull(historyIndex) != nextText) {
            val nextHistory = (editHistory.take(historyIndex + 1) + nextText).takeLast(100)
            editHistory = nextHistory
            historyIndex = nextHistory.lastIndex
        }
    }
    LaunchedEffect(source) {
        if (editorValue.text != source) {
            pushHistory(source)
            editorValue = androidx.compose.ui.text.input.TextFieldValue(
                text = source,
                selection = androidx.compose.ui.text.TextRange(source.length)
            )
        }
    }
    var showSearchReplace by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    val cursorOffset = editorValue.selection.start.coerceIn(0, editorValue.text.length)
    val textBeforeCursor = editorValue.text.substring(0, cursorOffset)
    val cursorLine = textBeforeCursor.count { it == '\n' } + 1
    val cursorColumn = textBeforeCursor.length - (textBeforeCursor.lastIndexOf('\n') + 1) + 1
    val syntaxDefaultColor = MaterialTheme.colorScheme.onBackground
    val syntaxTransformation = remember(syntaxPalette, syntaxDefaultColor) {
        PythonSyntaxTransformation(
            keywordColor = syntaxPalette.keyword,
            stringColor = syntaxPalette.string,
            numberColor = syntaxPalette.number,
            commentColor = syntaxPalette.comment,
            builtinColor = syntaxPalette.builtin,
            functionColor = syntaxPalette.function,
            booleanColor = syntaxPalette.boolean,
            operatorColor = syntaxPalette.operator,
            defaultColor = syntaxDefaultColor
        )
    }

    WorkspacePane(title = "編輯器", opacity = opacity, modifier = modifier) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth().height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$fileName  ·  行 $cursorLine 列 $cursorColumn",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    maxLines = 1
                )
                IconButton(onClick = {
                    if (source.isNotEmpty()) {
                        val hadFinalNewline = source.endsWith("\n")
                        val cleaned = source.lines().joinToString("\n") { it.trimEnd() }
                        onSourceChange(cleaned.trimEnd() + if (hadFinalNewline) "\n" else "")
                    }
                }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Brush, contentDescription = "格式整理",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { showSearchReplace = true; searchError = "" },
                    modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Search, contentDescription = "搜尋／取代",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onOpenExamples, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = "範例", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onNewFile, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "新增 Python 檔案",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "鍵盤",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onSave, enabled = true, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Save, contentDescription = "儲存",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                if (showExecutionControls) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isScriptRunning) {
                        TextButton(
                            onClick = onPauseOrResumeScript,
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(if (isScriptPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                Text(if (isScriptPaused) "繼續" else "暫停", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    TextButton(
                        enabled = isScriptRunning || source.isNotBlank(),
                        onClick = onRunOrStopScript,
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(if (isScriptRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            Text(if (isScriptRunning) "停止" else "執行",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1)
                        }
                    }
                }
                }
            }
            OutlinedTextField(
                value = editorValue,
                onValueChange = {
                    val adjusted = applyPythonEditorInput(editorValue, it, editorTabSize)
                    editorValue = adjusted
                    pushHistory(adjusted.text)
                    onSourceChange(adjusted.text)
                },
                modifier = Modifier.weight(1f).fillMaxWidth().focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = editorFontSize.sp,
                    lineHeight = (editorFontSize * 1.65f).sp
                ),
                placeholder = { Text("Python 程式碼") },
                visualTransformation = syntaxTransformation,
                singleLine = false,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    errorBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent
                )
            )
            if (symbolsAtBottom && editorSymbolBar) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("()", "[]", "{}", ":", "=", "==", "->", "#", "⇥").forEach { symbol ->
                        DroidPyActionButton(
                            onClick = {
                                val insertion = if (symbol == "⇥") " ".repeat(editorTabSize) else symbol
                                val current = editorValue
                                val start = current.selection.min.coerceIn(0, current.text.length)
                                val end = current.selection.max.coerceIn(start, current.text.length)
                                val updatedText = current.text.replaceRange(start, end, insertion)
                                val cursor = start + insertion.length
                                editorValue = androidx.compose.ui.text.input.TextFieldValue(
                                    text = updatedText,
                                    selection = androidx.compose.ui.text.TextRange(cursor)
                                )
                                pushHistory(updatedText)
                                onSourceChange(updatedText)
                                focusRequester.requestFocus()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) { Text(symbol) }
                    }
                }
            }
        }
    }

    if (showSearchReplace) {
        val matchCount = remember(source, searchText, matchCase, useRegex, wholeWord) {
            if (searchText.isBlank()) 0 else try {
                val options = if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
                val expression = if (useRegex) searchText else Regex.escape(searchText)
                val boundedExpression = if (wholeWord) "(?<![\\p{L}\\p{N}_])(?:$expression)(?![\\p{L}\\p{N}_])" else expression
                Regex(boundedExpression, options).findAll(source).count()
            } catch (_: Exception) { -1 }
        }
        AlertDialog(
            onDismissRequest = { showSearchReplace = false },
            title = { Text("搜尋與取代") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it; searchError = "" },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("搜尋內容") }
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("取代為") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = matchCase, onCheckedChange = { matchCase = it })
                        Text("區分大小寫")
                        Checkbox(checked = useRegex, onCheckedChange = { useRegex = it })
                        Text("正規表示式")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = wholeWord, onCheckedChange = { wholeWord = it })
                        Text("整字匹配")
                    }
                    Text(
                        if (matchCount < 0) "正規表示式格式錯誤"
                        else "找到 $matchCount 處",
                        color = if (matchCount < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (searchError.isNotBlank()) {
                        Text(searchError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                DroidPyActionButton(
                    enabled = searchText.isNotEmpty() && matchCount > 0,
                    onClick = {
                        try {
                            val options = if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
                            val expression = if (useRegex) searchText else Regex.escape(searchText)
                            val boundedExpression = if (wholeWord) "(?<![\\p{L}\\p{N}_])(?:$expression)(?![\\p{L}\\p{N}_])" else expression
                            val pattern = Regex(boundedExpression, options)
                            onSourceChange(pattern.replace(source, replaceText))
                            searchError = "已全部取代"
                        } catch (error: Exception) {
                            searchError = error.message ?: "取代失敗"
                        }
                    }
                ) { Text("全部取代") }
            },
            dismissButton = {
                DroidPyActionButton(onClick = { showSearchReplace = false }) { Text("完成") }
            }
        )
    }
}

@Composable
private fun RuntimeTerminalPane(
    bridge: EmbeddedTermuxBridge?,
    runtimeManager: TermuxRuntimeManager,
    runtimeStatus: String,
    externalOutput: String,
    transparency: Float,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
    isScriptRunning: Boolean = false,
    isScriptPaused: Boolean = false,
    onRunOrStopScript: () -> Unit = {},
    onPauseOrResumeScript: () -> Unit = {},
    showExecutionControls: Boolean = true
) {
    if (bridge == null) {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surface.copy(
                    alpha = (transparency / 100f).coerceIn(0f, 1f)
                ))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                runtimeStatus,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    } else {
        NativeTerminalScreen(
            bridge = bridge,
            endpoint = runtimeManager.endpoint,
            token = runtimeManager.token,
            externalOutput = externalOutput,
            locale = "zh-TW",
            onClose = onClose,
            modifier = modifier,
            workspaceTransparency = transparency.toInt().coerceIn(0, 100),
            enable3dBg = true,
            isScriptRunning = isScriptRunning,
            isScriptPaused = isScriptPaused,
            onRunOrStopScript = onRunOrStopScript,
            onPauseOrResumeScript = onPauseOrResumeScript,
            showExecutionControls = showExecutionControls
        )
    }
}

@Composable
private fun AppearanceChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onBackground
    Text(
        text = label,
        color = if (selected) accent else textColor.copy(alpha = 0.90f),
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    )
}

@Composable
private fun WorkspacePane(
    title: String,
    opacity: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.padding(horizontal = 4.dp)) {
        content()
    }
}

@Composable
private fun BoxWithAdaptiveLayout(content: @Composable (Boolean) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        content(maxWidth >= 700.dp)
    }
}
