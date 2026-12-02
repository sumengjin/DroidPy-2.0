package org.droidpy.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DroidPyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WorkspaceFoundation()
                }
            }
        }
    }
}

@Composable
private fun DroidPyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFE8A9C1),
            secondary = Color(0xFFB8A0D8),
            background = Color(0xFF101014),
            surface = Color(0xFF19191F),
            onBackground = Color(0xFFF4F0F4),
            onSurface = Color(0xFFF4F0F4)
        ),
        content = content
    )
}

@Composable
private fun WorkspaceFoundation() {
    var source by remember {
        mutableStateOf("# 歡迎使用 DroidPy 2.0\n\nprint(\"Hello, DroidPy!\")")
    }
    var terminal by remember {
        mutableStateOf("DroidPy 原生工作空間已啟動。\nPython 執行核心正在整合，尚未提供程式執行。")
    }
    var command by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(true) }

    BoxWithAdaptiveLayout { isWide ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "DroidPy",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "原生 Python 工作空間 · 2.0.0",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Button(onClick = {
                    terminal += "\n尚未執行：Python runtime 尚未接入。"
                }) {
                    Text("執行")
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditorPane(
                        source = source,
                        onSourceChange = { source = it },
                        modifier = Modifier.weight(1.15f)
                    )
                    TerminalPane(
                        terminal = terminal,
                        command = command,
                        onCommandChange = { command = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { showEditor = true }) { Text("編輯器") }
                    Button(onClick = { showEditor = false }) { Text("終端機") }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    if (showEditor) {
                        EditorPane(
                            source = source,
                            onSourceChange = { source = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        TerminalPane(
                            terminal = terminal,
                            command = command,
                            onCommandChange = { command = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorPane(
    source: String,
    onSourceChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    WorkspacePane(title = "編輯器", modifier = modifier) {
        OutlinedTextField(
            value = source,
            onValueChange = onSourceChange,
            modifier = Modifier.fillMaxSize(),
            label = { Text("Python 程式碼") },
            textStyle = MaterialTheme.typography.bodyMedium,
            minLines = 8
        )
    }
}

@Composable
private fun TerminalPane(
    terminal: String,
    command: String,
    onCommandChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    WorkspacePane(title = "終端機", modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                terminal,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = command,
                onValueChange = onCommandChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("終端機輸入") }
            )
        }
    }
}

@Composable
private fun WorkspacePane(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun BoxWithAdaptiveLayout(content: @Composable (Boolean) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        content(maxWidth >= 700.dp)
    }
}
