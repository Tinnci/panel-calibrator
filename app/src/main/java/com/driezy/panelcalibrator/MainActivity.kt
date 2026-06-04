package com.driezy.panelcalibrator

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PanelCalibratorTheme {
                PanelCalibratorApp()
            }
        }
    }
}

@Composable
private fun PanelCalibratorTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = Build.VERSION.SDK_INT >= 29 &&
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography,
        content = content,
    )
}

private enum class AppTab(val title: String, val icon: ImageVector) {
    Status("状态", Icons.Outlined.Security),
    Control("控制", Icons.Outlined.Memory),
    Logs("日志", Icons.Outlined.Code),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelCalibratorApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var model by remember { mutableStateOf(Build.MODEL.orEmpty().ifBlank { "UNKNOWN" }) }
    var vectorPath by remember { mutableStateOf("/sdcard/poc.vec") }
    var log by remember { mutableStateOf("等待操作") }
    var running by remember { mutableStateOf(false) }
    var pendingCommand by remember { mutableStateOf<PreparedCommand.Ready?>(null) }
    val scope = rememberCoroutineScope()
    val profile = remember(model) { PanelProfile.forModel(model) }

    fun appendLog(header: String, result: CommandResult) {
        val state = when {
            result.timedOut -> "timeout"
            result.exitCode == 0 -> "ok"
            else -> "exit ${result.exitCode}"
        }
        log = "[$header] $state\n${result.output.ifBlank { "(no output)" }}\n\n$log"
    }

    fun runCommand(command: PreparedCommand.Ready) {
        running = true
        scope.launch {
            val result = RootShell.run(command.command)
            if (command.label == "只读扫描") {
                parseModel(result.output)?.let { model = it }
            }
            appendLog(command.label, result)
            running = false
        }
    }

    fun requestRun(command: PreparedCommand) {
        when (command) {
            is PreparedCommand.Rejected -> {
                log = "[拒绝] ${command.reason}\n\n$log"
            }
            is PreparedCommand.Ready -> {
                if (command.risk == RiskLevel.ReadOnly) {
                    runCommand(command)
                } else {
                    pendingCommand = command
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Panel Calibrator", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(model, style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    actions = {
                        AssistChip(
                            onClick = { requestRun(PanelCommands.readStatus()) },
                            enabled = !running,
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null, Modifier.size(18.dp)) },
                            label = { Text(if (running) "运行中" else "扫描") },
                        )
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.title) },
                        )
                    }
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = selectedTab,
                label = "tab",
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) { tab ->
                when (AppTab.entries[tab]) {
                    AppTab.Status -> StatusScreen(profile, log, onScan = { requestRun(PanelCommands.readStatus()) })
                    AppTab.Control -> ControlScreen(
                        profile = profile,
                        vectorPath = vectorPath,
                        onVectorPathChange = { vectorPath = it },
                        running = running,
                        onCommand = ::requestRun,
                    )
                    AppTab.Logs -> LogScreen(log)
                }
            }
        }
    }

    pendingCommand?.let { command ->
        ConfirmCommandDialog(
            command = command,
            model = model,
            onDismiss = { pendingCommand = null },
            onConfirm = {
                pendingCommand = null
                runCommand(command)
            },
        )
    }
}

@Composable
private fun StatusScreen(profile: PanelProfile, log: String, onScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProfileCard(profile)
        ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Cable, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Root 通道", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Button(onClick = onScan) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("只读扫描")
                }
            }
        }
        LogPreview(log.previewLines())
    }
}

@Composable
private fun ProfileCard(profile: PanelProfile) {
    val icon = if (profile.supported) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline
    val color = if (profile.supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    ElevatedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = color)
                Spacer(Modifier.width(10.dp))
                Text("面板档案", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            KeyValue("档案组", profile.group.name)
            KeyValue("向量尺寸", if (profile.vectorSize > 0) "${profile.vectorSize} bytes" else "未知")
            KeyValue("网格", if (profile.gridWidth > 0) "${profile.gridWidth} x ${profile.gridHeight}" else "未知")
            KeyValue("分辨率", if (profile.screenWidth > 0) "${profile.screenWidth} x ${profile.screenHeight}" else "未知")
            KeyValue("短写预热", if (profile.shortFirstWrite) "需要" else "不需要")
        }
    }
}

@Composable
private fun ControlScreen(
    profile: PanelProfile,
    vectorPath: String,
    onVectorPathChange: (String) -> Unit,
    running: Boolean,
    onCommand: (PreparedCommand) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProfileCard(profile)
        ElevatedCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("POC 向量", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = vectorPath,
                    onValueChange = onVectorPathChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("poc.vec 路径") },
                )
                CommandButton(
                    text = "写入 /dev/poc",
                    icon = Icons.Outlined.Bolt,
                    enabled = !running,
                    onClick = { onCommand(PanelCommands.writeVector(vectorPath, profile)) },
                )
            }
        }
        ElevatedCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("面板节点", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    CommandButton(
                        text = "POC On",
                        icon = Icons.Outlined.PowerSettingsNew,
                        enabled = !running,
                        modifier = Modifier.weight(1f),
                        onClick = { onCommand(PanelCommands.togglePoc(true)) },
                    )
                    CommandButton(
                        text = "POC Off",
                        icon = Icons.Outlined.PowerSettingsNew,
                        enabled = !running,
                        modifier = Modifier.weight(1f),
                        onClick = { onCommand(PanelCommands.togglePoc(false)) },
                    )
                }
                CommandButton(
                    text = "擦除/准备 POC",
                    icon = Icons.Outlined.Warning,
                    enabled = !running && profile.supported,
                    onClick = { onCommand(PanelCommands.eraseVector(profile)) },
                )
            }
        }
        ElevatedCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("AFC", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                CommandButton(
                    text = "备份状态",
                    icon = Icons.Outlined.Backup,
                    enabled = !running,
                    onClick = { onCommand(PanelCommands.backupState()) },
                )
                OutlinedButton(
                    enabled = !running,
                    onClick = { onCommand(PanelCommands.markRewritten()) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Warning, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("标记 rewrited")
                }
            }
        }
    }
}

@Composable
private fun CommandButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LogScreen(log: String) {
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        LogPreview(log, Modifier.fillMaxSize(), scrollable = true)
    }
}

@Composable
private fun LogPreview(log: String, modifier: Modifier = Modifier, scrollable: Boolean = false) {
    ElevatedCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text("输出", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            val textModifier = if (scrollable) {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }
            SelectionContainer {
                Text(
                    text = log,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = textModifier,
                )
            }
        }
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ConfirmCommandDialog(
    command: PreparedCommand.Ready,
    model: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var confirmation by remember { mutableStateOf("") }
    val phrase = model.ifBlank { "CONFIRM" }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Warning, contentDescription = null) },
        title = { Text(command.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("风险级别：${command.risk.name}")
                SelectionContainer {
                    Text(
                        command.command,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    singleLine = true,
                    label = { Text("输入 $phrase") },
                )
            }
        },
        confirmButton = {
            Button(enabled = confirmation == phrase, onClick = onConfirm) {
                Text("执行")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

private fun parseModel(output: String): String? {
    val lines = output.lineSequence().map { it.trim() }.toList()
    val index = lines.indexOf("[model]")
    return lines.getOrNull(index + 1)?.takeIf { it.isNotBlank() }
}

private fun String.previewLines(maxLines: Int = 24): String {
    val lines = lineSequence().take(maxLines + 1).toList()
    return if (lines.size <= maxLines) {
        this
    } else {
        lines.take(maxLines).joinToString("\n") + "\n..."
    }
}
