package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BatteryState
import com.example.data.model.PowerState
import com.example.ui.components.BatteryArcGauge
import com.example.ui.components.BatteryHistoryChart
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.severityColors
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun PowerMonitoringScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    val power = state.powerStatus
    val (label, color, bg) = when (power.state) {
        PowerState.MAIN_POWER_AVAILABLE -> Triple("برق اصلی در دسترس است", ext.success, ext.successContainer)
        PowerState.POWER_FAILURE_DETECTED -> Triple("قطعی برق تشخیص داده شد", ext.critical, ext.criticalContainer)
        PowerState.POWER_RESTORED -> Triple("برق اصلی مجدداً وصل شد", ext.cyan, ext.cyanContainer)
        PowerState.POWER_SENSOR_OFFLINE -> Triple("سنسور برق آفلاین است", ext.warning, ext.warningContainer)
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "پایش برق اصلی",
                subtitle = "وضعیت ایزوله برق شهر و تاریخچه قطعی‌ها",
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                SolidCard(
                    borderColor = color.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DeviceIllustration3D(
                            type = IllustrationType.ELECTRICITY,
                            size = 64.dp,
                            accentColor = color
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(text = label, textColor = color, containerColor = bg)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = power.signalModule,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "به‌روزرسانی: ${PersianFormat.formatUtcToLocalJalali(power.lastUpdatedUtc)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TelemetryCell(
                            label = "مجموع قطعی‌ها",
                            value = "${PersianFormat.intFa(power.totalFailuresCount)} بار",
                            valueColor = if (power.totalFailuresCount > 0) ext.warning else ext.success,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "قطعی فعال",
                            value = power.activeOutageSeconds?.let { "${PersianFormat.digits(it.toString())} ثانیه" } ?: "ندارد",
                            valueColor = if (power.activeOutageSeconds != null) ext.critical else ext.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.cardElevated)
                            .padding(12.dp)
                    ) {
                        KeyValueRow("آخرین قطعی برق", PersianFormat.formatUtcToLocalJalali(power.lastFailureUtc))
                        KeyValueRow("آخرین وصل مجدد", PersianFormat.formatUtcToLocalJalali(power.lastRestorationUtc))
                    }
                }
            }

            item {
                SolidCard(
                    containerColor = ext.warningContainer,
                    borderColor = ext.warning.copy(alpha = 0.55f),
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "هشدار ایمنی برق",
                            tint = ext.warning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "ایمنی الکتریکی: رزبری‌پای فقط یک سیگنال دیجیتال ۳.۳ ولتی ایزوله‌شده از ماژول اپتوکوپلر تشخیص برق دریافت می‌کند. هرگز برق شهر (۲۲۰ ولت AC) را مستقیماً به پایه‌های GPIO متصل نکنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item { SectionHeader(title = "تاریخچه رویدادهای برق اصلی") }

            if (state.powerEvents.isEmpty()) {
                item {
                    SolidCard(modifier = Modifier.fillMaxWidth()) {
                        Text("هیچ رویداد قطعی برقی ثبت نشده است.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(state.powerEvents, key = { it.id }) { ev ->
                    val (fg, evBg) = severityColors(ev.severity)
                    SolidCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(text = PersianFormat.eventTypeLabel(ev.eventType), textColor = fg, containerColor = evBg)
                            Text(
                                text = PersianFormat.formatUtcToLocalJalali(ev.timestampUtc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(ev.description, style = MaterialTheme.typography.bodyMedium)
                        if (ev.durationText != null) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "مدت زمان: ${ev.durationText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.cyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BatteryMonitoringScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    val batt = state.batteryStatus
    val (label, color, bg) = when (batt.state) {
        BatteryState.FULL -> Triple("شارژ کامل", ext.success, ext.successContainer)
        BatteryState.CHARGING -> Triple("در حال شارژ", ext.success, ext.successContainer)
        BatteryState.DISCHARGING -> Triple("در حال مصرف (دشارژ)", ext.info, ext.infoContainer)
        BatteryState.LOW_BATTERY -> Triple("شارژ کم باتری", ext.warning, ext.warningContainer)
        BatteryState.CRITICAL_BATTERY -> Triple("شارژ بحرانی باتری", ext.critical, ext.criticalContainer)
        BatteryState.BATTERY_SENSOR_OFFLINE -> Triple("سنسور باتری آفلاین", ext.warning, ext.warningContainer)
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "وضعیت باتری",
                subtitle = "پایش باتری پشتیبان UPS و نمودار شارژ",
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (batt.state == BatteryState.LOW_BATTERY || batt.state == BatteryState.CRITICAL_BATTERY) {
                item {
                    val isCrit = batt.state == BatteryState.CRITICAL_BATTERY
                    SolidCard(
                        containerColor = if (isCrit) ext.criticalContainer else ext.warningContainer,
                        borderColor = if (isCrit) ext.critical else ext.warning,
                        contentPadding = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "هشدار باتری",
                                tint = if (isCrit) ext.critical else ext.warning
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isCrit) "هشدار بحرانی باتری — خطر خاموش شدن قریب‌الوقوع کنترلر."
                                else "هشدار شارژ کم باتری — خاموش کردن مصرف‌کننده‌های غیرضروری توصیه می‌شود.",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCrit) ext.critical else ext.warning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                SolidCard(
                    borderColor = color.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatusPill(text = label, textColor = color, containerColor = bg)
                        Spacer(Modifier.height(8.dp))
                        BatteryArcGauge(
                            percentage = batt.percentage,
                            color = color,
                            trackColor = ext.cardElevated,
                            label = when (batt.isCharging) {
                                true -> "در حال شارژ"
                                false -> "در حال مصرف"
                                null -> PersianFormat.NOT_AVAILABLE
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = batt.sensorModule,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryCell(
                            label = "ولتاژ باتری",
                            value = batt.voltage?.let { "${PersianFormat.doubleFa(it, 2)} ولت" } ?: PersianFormat.NOT_AVAILABLE,
                            valueColor = if (batt.voltage != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "جریان",
                            value = batt.currentAmps?.let {
                                val sign = if (it > 0) "+" else ""
                                "$sign${PersianFormat.doubleFa(it, 2)} آمپر"
                            } ?: PersianFormat.NOT_AVAILABLE,
                            valueColor = when {
                                batt.currentAmps == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                batt.currentAmps >= 0 -> ext.success
                                else -> ext.warning
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryCell(
                            label = "سلامت باتری",
                            value = batt.healthPercent?.let { "${PersianFormat.intFa(it)}٪" } ?: PersianFormat.NOT_AVAILABLE,
                            valueColor = if (batt.healthPercent != null) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "زمان تخمینی باقیمانده",
                            value = batt.estimatedMinutes?.let {
                                val hrs = it / 60
                                val mins = it % 60
                                if (hrs > 0) "${PersianFormat.intFa(hrs)} ساعت و ${PersianFormat.intFa(mins)} دقیقه"
                                else "${PersianFormat.intFa(mins)} دقیقه"
                            } ?: PersianFormat.NOT_AVAILABLE,
                            valueColor = if (batt.estimatedMinutes != null) ext.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Text("نمودار درصد شارژ باتری", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "آخرین به‌روزرسانی: ${PersianFormat.formatUtcToLocalJalali(batt.lastUpdatedUtc)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    BatteryHistoryChart(
                        points = state.batteryHistory,
                        lineColor = color,
                        gridColor = ext.cardBorder
                    )
                }
            }

            item {
                SolidCard(
                    containerColor = ext.infoContainer,
                    borderColor = ext.info.copy(alpha = 0.45f),
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = ext.info, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "مقادیری که توسط سنسور متصل پشتیبانی نمی‌شوند (مانند درصد سلامت باتری در INA219 ساده) به‌صورت شفاف «در دسترس نیست» نمایش داده می‌شوند و هرگز داده جعلی تولید نمی‌گردد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    SolidCard(contentPadding = 14.dp, cornerRadius = 16.dp, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = if (value == PersianFormat.NOT_AVAILABLE) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
            color = valueColor
        )
    }
}

@Composable
private fun KeyValueRow(key: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
