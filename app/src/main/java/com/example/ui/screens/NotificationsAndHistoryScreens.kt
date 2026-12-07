package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationSeverity
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.severityColors
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun NotificationsScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    var selectedSeverity by remember { mutableStateOf<NotificationSeverity?>(null) }
    val filtered = remember(state.notifications, selectedSeverity) {
        if (selectedSeverity == null) state.notifications
        else state.notifications.filter { it.severity == selectedSeverity }
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "مرکز اعلان‌ها",
                subtitle = "${PersianFormat.intFa(state.unreadNotificationsCount)} اعلان خوانده‌نشده",
                onBack = onBack,
                actions = {
                    if (state.unreadNotificationsCount > 0) {
                        TextButton(onClick = onMarkAllRead) { Text("خواندن همه") }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedSeverity == null,
                        onClick = { selectedSeverity = null },
                        label = { Text("همه (${PersianFormat.intFa(state.notifications.size)})") }
                    )
                    NotificationSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = sev },
                            label = { Text(PersianFormat.severityLabel(sev)) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    SolidCard(modifier = Modifier.fillMaxWidth()) {
                        Text("هیچ اعلانی با این فیلتر وجود ندارد.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(filtered, key = { it.id }) { notif ->
                    val (fg, bg) = severityColors(notif.severity)
                    SolidCard(
                        onClick = { onMarkRead(notif.id) },
                        borderColor = if (!notif.isRead) fg.copy(alpha = 0.65f) else SmartHomeThemeTokens.colors.cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!notif.isRead) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(fg)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                StatusPill(
                                    text = PersianFormat.severityLabel(notif.severity),
                                    textColor = fg,
                                    containerColor = bg
                                )
                            }
                            Text(
                                text = PersianFormat.formatUtcToLocalJalali(notif.timestampUtc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(notif.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = notif.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${PersianFormat.categoryLabel(notif.category)} • ${notif.relatedTarget}",
                            style = MaterialTheme.typography.labelSmall,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

private data class UnifiedHistoryRow(
    val id: String,
    val streamKey: String,
    val streamLabel: String,
    val title: String,
    val detail: String,
    val timestampUtc: String,
    val severity: NotificationSeverity
)

@Composable
fun EventHistoryScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit
) {
    var streamFilter by remember { mutableStateOf("ALL") }

    val filters = listOf(
        "ALL" to "همه",
        "SECURITY" to "امنیت",
        "POWER" to "برق اصلی",
        "AUTOMATION" to "اتوماسیون"
    )

    val rows = remember(state.securityEvents, state.powerEvents, state.automationLogs, streamFilter) {
        val all = buildList {
            state.securityEvents.forEach {
                add(
                    UnifiedHistoryRow(
                        "s_${it.id}",
                        "SECURITY",
                        "امنیت",
                        PersianFormat.eventTypeLabel(it.eventType),
                        "${PersianFormat.zoneLabel(it.zoneName)}: ${it.description}",
                        it.timestampUtc,
                        it.severity
                    )
                )
            }
            state.powerEvents.forEach {
                add(
                    UnifiedHistoryRow(
                        "p_${it.id}",
                        "POWER",
                        "برق",
                        PersianFormat.eventTypeLabel(it.eventType),
                        it.description + (it.durationText?.let { d -> " ($d)" } ?: ""),
                        it.timestampUtc,
                        it.severity
                    )
                )
            }
            state.automationLogs.forEach {
                add(
                    UnifiedHistoryRow(
                        "a_${it.id}",
                        "AUTOMATION",
                        "اتوماسیون",
                        it.ruleOrSceneName,
                        "${it.source} • ${it.outcome}",
                        it.timestampUtc,
                        NotificationSeverity.INFO
                    )
                )
            }
        }.sortedByDescending { it.timestampUtc }

        if (streamFilter == "ALL") all else all.filter { it.streamKey == streamFilter }
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "تاریخچه رویدادها",
                subtitle = "گزارش زمانی یکپارچه (تبدیل‌شده به وقت محلی)",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    filters.forEach { (key, label) ->
                        FilterChip(
                            selected = streamFilter == key,
                            onClick = { streamFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                item {
                    SolidCard(modifier = Modifier.fillMaxWidth()) {
                        Text("هنوز رویدادی ثبت نشده است.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(rows, key = { it.id }) { row ->
                    val (fg, bg) = severityColors(row.severity)
                    SolidCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(text = "${row.streamLabel} • ${row.title}", textColor = fg, containerColor = bg)
                            Text(
                                text = PersianFormat.formatUtcToLocalJalali(row.timestampUtc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(row.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
