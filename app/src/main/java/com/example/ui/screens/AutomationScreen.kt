package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SceneAction
import com.example.data.model.SmartScene
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun AutomationScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit,
    onExecuteScene: (SmartScene) -> Unit,
    onCreateScene: (String, String, List<SceneAction>) -> Unit,
    onToggleRule: (String, Boolean) -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    var showCreateScene by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "اتوماسیون و سناریوها",
                subtitle = "اجرای مستقل روی کنترلر مرکزی رزبری‌پای",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateScene = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_scene_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_scene))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item { SectionHeader(title = "سناریوها (${PersianFormat.intFa(state.scenes.size)})") }

            items(state.scenes, key = { it.id }) { scene ->
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = sceneIcon(scene.iconKey),
                                contentDescription = scene.name,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(scene.name, style = MaterialTheme.typography.titleMedium)
                                if (scene.requiresAuth) {
                                    StatusPill(
                                        text = "احراز هویت",
                                        textColor = ext.warning,
                                        containerColor = ext.warningContainer,
                                        dotColor = null
                                    )
                                }
                            }
                            Text(
                                text = "${scene.subtitle} • ${PersianFormat.intFa(scene.actions.size)} فرمان",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onExecuteScene(scene) },
                            enabled = state.canControlHardware,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("اجرا")
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "قوانین زمان‌بندی و رویدادمحور")
            }

            items(state.automationRules, key = { it.id }) { rule ->
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(rule.name, style = MaterialTheme.typography.titleMedium)
                                if (rule.isSecurityRelated) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = "قانون امنیتی",
                                        tint = ext.warning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "شرط اجرا: ${rule.triggerSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.cyan
                            )
                            Text(
                                text = "عملیات: ${rule.actionSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${rule.scheduleText} • آخرین اجرا: ${PersianFormat.formatUtcToLocalJalali(rule.lastRunUtc)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rule.isEnabled,
                            onCheckedChange = { onToggleRule(rule.id, it) }
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "تاریخچه اجرای اتوماسیون")
            }

            items(state.automationLogs, key = { it.id }) { log ->
                SolidCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(log.ruleOrSceneName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = PersianFormat.formatUtcToLocalJalali(log.timestampUtc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${log.source} • ${log.outcome}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showCreateScene) {
        var sceneName by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        val selectedChannels = remember { mutableStateMapOf<Int, Boolean>() }

        AlertDialog(
            onDismissRequest = { showCreateScene = false },
            title = { Text("ایجاد سناریوی سفارشی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sceneName,
                        onValueChange = { sceneName = it },
                        label = { Text("نام سناریو (مثلاً تماشای فیلم)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("توضیحات") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("انتخاب دستگاه‌ها (تنظیم روشن/خاموش):", style = MaterialTheme.typography.labelLarge)
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.height(190.dp)
                    ) {
                        items(state.devices, key = { it.id }) { dev ->
                            val isIncluded = selectedChannels.containsKey(dev.channel)
                            val targetOn = selectedChannels[dev.channel] ?: true
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SmartHomeThemeTokens.colors.cardElevated)
                                    .clickable {
                                        if (isIncluded) selectedChannels.remove(dev.channel)
                                        else selectedChannels[dev.channel] = true
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isIncluded,
                                    onCheckedChange = { checked ->
                                        if (checked) selectedChannels[dev.channel] = true
                                        else selectedChannels.remove(dev.channel)
                                    }
                                )
                                Text(
                                    text = "${PersianFormat.channelFa(dev.channel)} • ${dev.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isIncluded) {
                                    TextButton(onClick = { selectedChannels[dev.channel] = !targetOn }) {
                                        Text(if (targetOn) "روشن" else "خاموش")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val actions = selectedChannels.entries.map { (ch, target) ->
                            val dName = state.devices.firstOrNull { it.channel == ch }?.name ?: PersianFormat.channelFa(ch)
                            SceneAction(ch, dName, target)
                        }
                        if (sceneName.isNotBlank() && actions.isNotEmpty()) {
                            onCreateScene(sceneName, subtitle, actions)
                            showCreateScene = false
                        }
                    }
                ) { Text("ذخیره سناریو") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateScene = false }) { Text("انصراف") }
            }
        )
    }
}
