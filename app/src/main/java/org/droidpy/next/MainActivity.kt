package org.droidpy.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import kotlinx.coroutines.delay

private enum class ThemePreset(
    val label: String,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val light: Boolean = false
) {
    TECH("深色科技", Color(0xFF55B8FF), Color(0xFFFFC45C), Color(0xFF090D14), Color(0xFF101923), Color(0xFFF1F5FA), Color(0xFFF1F5FA)),
    NIGHT("深藍夜幕", Color(0xFF75A9FF), Color(0xFF8DC8FF), Color(0xFF07111F), Color(0xFF0C1B2C), Color(0xFFEAF2FF), Color(0xFFEAF2FF)),
    PEACH("櫻花蜜桃", Color(0xFFFFA8C8), Color(0xFFC7A4F4), Color(0xFF160F19), Color(0xFF241722), Color(0xFFFFF0F6), Color(0xFFFFF0F6)),
    FOREST("森林綠", Color(0xFF83D6A0), Color(0xFFB5D68A), Color(0xFF09140F), Color(0xFF112219), Color(0xFFEAF7EE), Color(0xFFEAF7EE)),
    LIGHT("淺色模式", Color(0xFF1769AA), Color(0xFF9A5B18), Color(0xFFE9EEF3), Color(0xFFF7F9FC), Color(0xFF17212B), Color(0xFF17212B), true)
}

private enum class ScenePreset(val label: String) {
    AUTO("自動"), SPRING("春"), SUMMER("夏"), AUTUMN("秋"), WINTER("冬")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences = remember { getSharedPreferences("droidpy_appearance", MODE_PRIVATE) }
            var selectedTheme by remember {
                mutableStateOf(ThemePreset.entries.firstOrNull {
                    it.name == preferences.getString("theme_preset", ThemePreset.TECH.name)
                } ?: ThemePreset.TECH)
            }
            var scenePreset by remember {
                mutableStateOf(ScenePreset.entries.firstOrNull {
                    it.name == preferences.getString("scene_preset", ScenePreset.AUTO.name)
                } ?: ScenePreset.AUTO)
            }
            var paneOpacity by remember { mutableStateOf(preferences.getFloat("pane_opacity", 0.68f)) }
            DroidPyTheme(selectedTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
                    WorkspaceFoundation(
                        preset = selectedTheme,
                        onPresetChange = {
                            selectedTheme = it
                            preferences.edit().putString("theme_preset", it.name).apply()
                        },
                        scenePreset = scenePreset,
                        onSceneChange = {
                            scenePreset = it
                            preferences.edit().putString("scene_preset", it.name).apply()
                        },
                        paneOpacity = paneOpacity,
                        onPaneOpacityChange = {
                            paneOpacity = it
                            preferences.edit().putFloat("pane_opacity", it).apply()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DroidPyTheme(preset: ThemePreset, content: @Composable () -> Unit) {
    val colors = if (preset.light) {
        lightColorScheme(
            primary = preset.primary, secondary = preset.secondary,
            background = preset.background, surface = preset.surface,
            onBackground = preset.onBackground, onSurface = preset.onSurface
        )
    } else {
        darkColorScheme(
            primary = preset.primary, secondary = preset.secondary,
            background = preset.background, surface = preset.surface,
            onBackground = preset.onBackground, onSurface = preset.onSurface
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun WorkspaceFoundation(
    preset: ThemePreset,
    onPresetChange: (ThemePreset) -> Unit,
    scenePreset: ScenePreset,
    onSceneChange: (ScenePreset) -> Unit,
    paneOpacity: Float,
    onPaneOpacityChange: (Float) -> Unit
) {
    var source by remember {
        mutableStateOf("# 歡迎使用 DroidPy 2.0\n\nprint(\"Hello, DroidPy!\")")
    }
    var terminal by remember {
        mutableStateOf("DroidPy 原生工作空間已啟動。\nPython 執行核心正在整合，尚未提供程式執行。")
    }
    var command by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(true) }

    BoxWithAdaptiveLayout { isWide ->
        Box(modifier = Modifier.fillMaxSize()) {
            DynamicSceneBackground(scenePreset)
            Column(
                modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("DroidPy", color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                        Text("原生 Python 工作空間 · 2.0.0",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelMedium)
                    }
                    Button(onClick = { terminal += "\n尚未執行：Python runtime 尚未接入。" }) {
                        Text("執行")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ThemePreset.entries.forEach { item ->
                        FilterChip(selected = preset == item, onClick = { onPresetChange(item) },
                            label = { Text(item.label) })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("背景", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground)
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ScenePreset.entries.forEach { item ->
                            FilterChip(selected = scenePreset == item, onClick = { onSceneChange(item) },
                                label = { Text(item.label) })
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("工作區透明度", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground)
                    Slider(value = paneOpacity, onValueChange = onPaneOpacityChange,
                        valueRange = 0.25f..0.92f,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                    Text("${(paneOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground)
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorPane(source, { source = it }, paneOpacity, Modifier.weight(1.15f))
                        TerminalPane(terminal, command, { command = it }, paneOpacity, Modifier.weight(1f))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = showEditor, onClick = { showEditor = true }, label = { Text("編輯器") })
                        FilterChip(selected = !showEditor, onClick = { showEditor = false }, label = { Text("終端機") })
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                        if (showEditor) {
                            EditorPane(source, { source = it }, paneOpacity, Modifier.fillMaxSize())
                        } else {
                            TerminalPane(terminal, command, { command = it }, paneOpacity, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicSceneBackground(scene: ScenePreset) {
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            currentTime = LocalDateTime.now()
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
    val palette = when (season) {
        ScenePreset.SPRING -> listOf(Color(0xFF283F68), Color(0xFF9C9AB7), Color(0xFF385D72), Color(0xFFDBA9C1))
        ScenePreset.SUMMER -> listOf(Color(0xFF17628A), Color(0xFF8BC7D8), Color(0xFF267D86), Color(0xFFB6D69A))
        ScenePreset.AUTUMN -> listOf(Color(0xFF482F4B), Color(0xFFE2A06A), Color(0xFF65475A), Color(0xFFD18A4F))
        ScenePreset.WINTER -> listOf(Color(0xFF101F3D), Color(0xFF7189A8), Color(0xFF243C59), Color(0xFFB8C8D8))
        ScenePreset.AUTO -> listOf(Color(0xFF283F68), Color(0xFF9C9AB7), Color(0xFF385D72), Color(0xFFDBA9C1))
    }
    val night = hour !in 6..18
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(palette[0], palette[1], palette[2]), endY = h * 0.72f))
        val sunX = if (hour in 5..8) w * 0.23f else if (hour in 16..18) w * 0.78f else w * 0.68f
        val sunY = if (hour in 5..8 || hour in 16..18) h * 0.30f else h * 0.19f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(palette[3].copy(alpha = 0.85f), palette[3].copy(alpha = 0.04f)),
                center = Offset(sunX, sunY), radius = w * 0.19f
            ),
            radius = w * 0.19f, center = Offset(sunX, sunY)
        )
        drawCircle(color = palette[3].copy(alpha = 0.82f), radius = w * 0.035f,
            center = Offset(sunX, sunY))

        val farPeak = Path().apply {
            moveTo(0f, h * 0.55f); lineTo(w * 0.18f, h * 0.31f); lineTo(w * 0.31f, h * 0.47f)
            lineTo(w * 0.49f, h * 0.27f); lineTo(w * 0.69f, h * 0.51f)
            lineTo(w * 0.84f, h * 0.34f); lineTo(w, h * 0.50f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farPeak, Brush.verticalGradient(
            listOf(palette[2].copy(alpha = 0.74f), palette[0].copy(alpha = 0.94f)), endY = h * 0.82f))
        val nearPeak = Path().apply {
            moveTo(0f, h * 0.64f); lineTo(w * 0.16f, h * 0.45f); lineTo(w * 0.28f, h * 0.59f)
            lineTo(w * 0.43f, h * 0.43f); lineTo(w * 0.59f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.44f); lineTo(w, h * 0.61f); lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearPeak, Brush.verticalGradient(
            listOf(palette[2], Color(0xFF101B28)), endY = h))

        val lakeTop = h * 0.61f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(palette[2].copy(alpha = 0.94f), Color(0xFF142C3C), Color(0xFF07121D)),
                startY = lakeTop, endY = h
            ),
            topLeft = Offset(0f, lakeTop), size = Size(w, h - lakeTop)
        )
        for (i in 0..22) {
            val y = lakeTop + h * (0.025f + i * 0.014f)
            val inset = (i % 5) * w * 0.018f
            drawLine(palette[3].copy(alpha = 0.12f - i * 0.003f),
                Offset(w * 0.38f + inset, y), Offset(w * 0.68f - inset, y),
                strokeWidth = 1.2f + (i % 3))
        }

        for (i in 0..8) {
            val x = w * (0.04f + i * 0.115f)
            val base = h * (0.76f + (i % 3) * 0.045f)
            val treeH = h * (0.18f + (i % 4) * 0.025f)
            val tree = Path().apply {
                moveTo(x, base - treeH); lineTo(x - treeH * 0.34f, base - treeH * 0.42f)
                lineTo(x - treeH * 0.19f, base - treeH * 0.42f)
                lineTo(x - treeH * 0.43f, base - treeH * 0.08f)
                lineTo(x + treeH * 0.43f, base - treeH * 0.08f)
                lineTo(x + treeH * 0.19f, base - treeH * 0.42f)
                lineTo(x + treeH * 0.34f, base - treeH * 0.42f); close()
            }
            drawPath(tree, Color(0xFF08151B).copy(alpha = 0.76f))
        }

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
        drawRect(Color(0xFF050A12).copy(alpha = 0.25f))
        if (night) drawRect(Color(0xFF050B20).copy(alpha = 0.44f))
    }
}

@Composable
private fun EditorPane(
    source: String,
    onSourceChange: (String) -> Unit,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    WorkspacePane(title = "編輯器", opacity = opacity, modifier = modifier) {
        OutlinedTextField(value = source, onValueChange = onSourceChange,
            modifier = Modifier.fillMaxSize(), label = { Text("Python 程式碼") },
            textStyle = MaterialTheme.typography.bodyMedium, minLines = 8)
    }
}

@Composable
private fun TerminalPane(
    terminal: String,
    command: String,
    onCommandChange: (String) -> Unit,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    WorkspacePane(title = "終端機", opacity = opacity, modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(terminal, modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f),
                style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(value = command, onValueChange = onCommandChange,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("終端機輸入") })
        }
    }
}

@Composable
private fun WorkspacePane(
    title: String,
    opacity: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = opacity))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        Box(modifier = Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun BoxWithAdaptiveLayout(content: @Composable (Boolean) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        content(maxWidth >= 700.dp)
    }
}
