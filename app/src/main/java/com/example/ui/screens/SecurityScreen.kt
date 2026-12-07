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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SecurityState
import com.example.data.model.SensorType
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.severityColors
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun SecurityScreen(
    state: SmartHomeUiState,
    onArm: () -> Unit,
    onDisarm: () -> Unit,
    onAcknowledgeAlarm: () -> Unit,
    onOpenEventHistory: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    val (stateLabel, stateColor, stateBg) = when (state.securityState) {
        SecurityState.SECURE -> Triple("امن", ext.success, ext.successContainer)
        SecurityState.ARMED -> Triple("مسلح (فعال)", ext.info, ext.infoContainer)
        SecurityState.DISARMED -> Triple("غیرفعال", ext.warning, ext.warningContainer)
        SecurityState.INTRUSION_DETECTED -> Triple("تشخیص نفوذ!", ext.critical, ext.criticalContainer)
        SecurityState.SENSOR_OFFLINE -> Triple("سنسور آفلاین", ext.warning, ext.warningContainer)
    }

    val openDoorsCount = state.securitySensors.count {
        (it.type == SensorType.MAGNETIC_DOOR || it.type == SensorType.MAGNETIC_WINDOW) && it.isTriggered
    }
    val motionCount = state.securitySensors.count { it.type == SensorType.PIR_MOTION && it.isTriggered }
    val offlineCount = state.securitySensors.count { !it.isOnline }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_screen_list")
    ) {
        item {
            Text(
                text = "امنیت",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "تشخیص نفوذ، سنسورهای مغناطیسی درب/پنجره و حرکتی PIR",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.securityState == SecurityState.INTRUSION_DETECTED && state.activeIntrusionZone != null) {
            item {
                SolidCard(
                    containerColor = ext.criticalContainer,
                    borderColor = ext.critical,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "هشدار نفوذ",
                            tint = ext.critical,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "هشدار فعال نفوذ!",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.critical,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "زون تحریک‌شده: ${PersianFormat.zoneLabel(state.activeIntrusionZone)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onAcknowledgeAlarm,
                        enabled = state.canControlHardware && state.isAdmin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.critical,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_ack_alarm_button")
                    ) {
                        Text(
                            if (state.isAdmin) stringResource(R.string.action_acknowledge_alarm)
                            else "تأیید هشدار نیازمند دسترسی مدیر است"
                        )
                    }
                }
            }
        }

        item {
            SolidCard(
                borderColor = stateColor.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeviceIllustration3D(
                        type = IllustrationType.SECURITY_SENSOR,
                        size = 72.dp,
                        accentColor = stateColor
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(text = stateLabel, textColor = stateColor, containerColor = stateBg)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${PersianFormat.intFa(state.securityZones.count { it.isEnabled })} زون امنیتی فعال",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val lastEv = state.securityEvents.firstOrNull()?.eventType?.let { PersianFormat.eventTypeLabel(it) } ?: "ثبت نشده"
                        Text(
                            text = "آخرین رویداد: $lastEv",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SecurityMetricBox("درب/پنجره باز", PersianFormat.intFa(openDoorsCount), if (openDoorsCount > 0) ext.critical else ext.success, Modifier.weight(1f))
                    SecurityMetricBox("حرکت فعال", PersianFormat.intFa(motionCount), if (motionCount > 0) ext.warning else ext.cyan, Modifier.weight(1f))
                    SecurityMetricBox("آفلاین", PersianFormat.intFa(offlineCount), if (offlineCount > 0) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onArm,
                        enabled = state.canControlHardware,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arm_security_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_arm_system), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDisarm,
                        enabled = state.canControlHardware && state.isAdmin,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("disarm_security_button")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_disarm_system), maxLines = 1)
                    }
                }
            }
        }

        item { SectionHeader(title = "زون‌های امنیتی") }
        items(state.securityZones, key = { it.id }) { zone ->
            val zoneSensors = state.securitySensors.filter { it.zoneId == zone.id }
            val triggered = zoneSensors.count { it.isTriggered }
            val offline = zoneSensors.count { !it.isOnline }
            val (zText, zColor, zBg) = when {
                triggered > 0 -> Triple("هشدار (${PersianFormat.intFa(triggered)})", ext.critical, ext.criticalContainer)
                offline > 0 -> Triple("قطع (${PersianFormat.intFa(offline)})", ext.warning, ext.warningContainer)
                else -> Triple("آماده", ext.success, ext.successContainer)
            }
            SolidCard(contentPadding = 14.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(PersianFormat.zoneLabel(zone.name), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${PersianFormat.intFa(zoneSensors.size)} سنسور متصل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(text = zText, textColor = zColor, containerColor = zBg)
                }
            }
        }

        item { SectionHeader(title = "سنسورهای متصل") }
        items(state.securitySensors, key = { it.id }) { sensor ->
            val illus = when (sensor.type) {
                SensorType.PIR_MOTION -> IllustrationType.MOTION_DETECTOR
                SensorType.TEMPERATURE -> IllustrationType.TEMPERATURE_SENSOR
                else -> IllustrationType.DOOR_SENSOR
            }
            val (pillText, pillColor, pillBg) = when {
                !sensor.isOnline -> Triple("آفلاین", ext.warning, ext.warningContainer)
                sensor.isTriggered -> Triple(
                    if (sensor.type == SensorType.PIR_MOTION) "حرکت" else "باز",
                    ext.critical,
                    ext.criticalContainer
                )
                else -> Triple(
                    if (sensor.type == SensorType.PIR_MOTION) "عادی" else "بسته",
                    ext.success,
                    ext.successContainer
                )
            }
            SolidCard(
                contentPadding = 12.dp,
                borderColor = if (sensor.isTriggered || !sensor.isOnline) pillColor.copy(alpha = 0.6f) else ext.cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeviceIllustration3D(
                        type = illus,
                        size = 46.dp,
                        isActive = sensor.isTriggered,
                        accentColor = pillColor
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sensor.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${PersianFormat.zoneLabel(sensor.zoneName)} • ${sensor.gpioPin}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(text = pillText, textColor = pillColor, containerColor = pillBg)
                }
            }
        }

        item {
            SectionHeader(
                title = "تاریخچه رویدادهای امنیتی",
                actionLabel = "گزارش کامل",
                onAction = onOpenEventHistory
            )
        }
        items(state.securityEvents.take(5), key = { it.id }) { ev ->
            val (fg, bg) = severityColors(ev.severity)
            SolidCard(contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(text = PersianFormat.eventTypeLabel(ev.eventType), textColor = fg, containerColor = bg)
                    Text(
                        text = PersianFormat.formatUtcToLocalJalali(ev.timestampUtc),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(ev.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "زون: ${PersianFormat.zoneLabel(ev.zoneName)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SecurityMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SmartHomeThemeTokens.colors.cardElevated)
            .padding(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
