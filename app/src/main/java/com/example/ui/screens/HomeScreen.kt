package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BatteryState
import com.example.data.model.ConnectionState
import com.example.data.model.DeviceType
import com.example.data.model.PowerState
import com.example.data.model.SecurityState
import com.example.data.model.SmartScene
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.LtrText
import com.example.ui.components.RelayToggleSwitch
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SystemStateBanners
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: SmartHomeUiState,
    onOpenNotifications: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenPower: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenServerConfig: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenAutomation: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleRelay: (Int, Boolean) -> Unit,
    onExecuteScene: (SmartScene) -> Unit,
    onAcknowledgeAlarm: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    var liveClock by remember { mutableStateOf(PersianFormat.currentJalaliHeader()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveClock = PersianFormat.currentJalaliHeader()
            delay(30_000L)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list")
    ) {
        // Header: App logo, welcome, home name, Jalali date/time, notification bell, profile
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                DeviceIllustration3D(
                    type = IllustrationType.APP_LOGO,
                    size = 46.dp,
                    contentDescription = stringResource(R.string.cd_app_logo)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.config.homeName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "خوش آمدید • $liveClock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (state.unreadNotificationsCount > 0) {
                                Badge(containerColor = ext.critical) {
                                    Text(
                                        text = PersianFormat.intFa(state.unreadNotificationsCount.coerceAtMost(99)),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = stringResource(R.string.cd_notifications),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                        .clickable(onClick = onOpenProfile)
                        .testTag("home_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = stringResource(R.string.cd_user_profile),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // System Banners (Intrusion / Mock Prototype / Offline Cached)
        item {
            SystemStateBanners(
                connectionMode = state.config.connectionMode,
                connectionState = state.connectionState,
                lastSyncUtc = state.lastSyncUtc,
                activeIntrusionZone = state.activeIntrusionZone,
                onOpenServerConfig = onOpenServerConfig,
                onAcknowledgeAlarm = onAcknowledgeAlarm,
                canAcknowledge = state.isAdmin
            )
        }

        // 4 Main Status Cards (2x2 Grid)
        item {
            SectionHeader(title = "داشبورد وضعیت سیستم")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val (secText, secColor, secBg) = when (state.securityState) {
                        SecurityState.SECURE -> Triple("امن", ext.success, ext.successContainer)
                        SecurityState.ARMED -> Triple("مسلح", ext.info, ext.infoContainer)
                        SecurityState.DISARMED -> Triple("غیرفعال", ext.warning, ext.warningContainer)
                        SecurityState.INTRUSION_DETECTED -> Triple("نفوذ!", ext.critical, ext.criticalContainer)
                        SecurityState.SENSOR_OFFLINE -> Triple("سنسور قطع", ext.warning, ext.warningContainer)
                    }
                    StatusOverviewCard(
                        title = "امنیت",
                        primaryValue = secText,
                        secondaryLine = if (state.activeIntrusionZone != null) {
                            "زون: ${PersianFormat.zoneLabel(state.activeIntrusionZone)}"
                        } else {
                            "${PersianFormat.intFa(state.securityZones.size)} زون • ${PersianFormat.intFa(state.securitySensors.count { it.isOnline })}/${PersianFormat.intFa(state.securitySensors.size)} متصل"
                        },
                        statusColor = secColor,
                        statusBg = secBg,
                        illustration = IllustrationType.SECURITY_SENSOR,
                        onClick = onOpenSecurity,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_card_security")
                    )

                    val (pwrText, pwrColor, pwrBg) = when (state.powerStatus.state) {
                        PowerState.MAIN_POWER_AVAILABLE -> Triple("در دسترس", ext.success, ext.successContainer)
                        PowerState.POWER_RESTORED -> Triple("وصل شد", ext.cyan, ext.cyanContainer)
                        PowerState.POWER_FAILURE_DETECTED -> Triple("قطع برق", ext.critical, ext.criticalContainer)
                        PowerState.POWER_SENSOR_OFFLINE -> Triple("آفلاین", ext.warning, ext.warningContainer)
                    }
                    StatusOverviewCard(
                        title = "برق اصلی",
                        primaryValue = pwrText,
                        secondaryLine = "${PersianFormat.intFa(state.powerStatus.totalFailuresCount)} قطعی ثبت‌شده",
                        statusColor = pwrColor,
                        statusBg = pwrBg,
                        illustration = IllustrationType.ELECTRICITY,
                        onClick = onOpenPower,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_card_power")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val batt = state.batteryStatus
                    val (battLabel, battColor, battBg) = when (batt.state) {
                        BatteryState.FULL -> Triple("کامل", ext.success, ext.successContainer)
                        BatteryState.CHARGING -> Triple("در حال شارژ", ext.success, ext.successContainer)
                        BatteryState.DISCHARGING -> Triple("در حال مصرف", ext.info, ext.infoContainer)
                        BatteryState.LOW_BATTERY -> Triple("شارژ کم", ext.warning, ext.warningContainer)
                        BatteryState.CRITICAL_BATTERY -> Triple("بحرانی", ext.critical, ext.criticalContainer)
                        BatteryState.BATTERY_SENSOR_OFFLINE -> Triple("آفلاین", ext.warning, ext.warningContainer)
                    }
                    val battTitleValue = batt.percentage?.let { "${PersianFormat.intFa(it)}٪" } ?: "—"
                    val battVoltLine = batt.voltage?.let {
                        "${PersianFormat.doubleFa(it, 2)} ولت • $battLabel"
                    } ?: PersianFormat.NOT_AVAILABLE
                    StatusOverviewCard(
                        title = "وضعیت باتری",
                        primaryValue = battTitleValue,
                        secondaryLine = battVoltLine,
                        statusColor = battColor,
                        statusBg = battBg,
                        illustration = IllustrationType.BATTERY,
                        onClick = onOpenBattery,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_card_battery")
                    )

                    val (srvLabel, srvColor, srvBg) = when (state.connectionState) {
                        ConnectionState.ONLINE -> Triple("متصل", ext.success, ext.successContainer)
                        ConnectionState.CONNECTING -> Triple("در حال اتصال", ext.info, ext.infoContainer)
                        ConnectionState.RECONNECTING -> Triple("تلاش مجدد", ext.warning, ext.warningContainer)
                        ConnectionState.AUTH_FAILED -> Triple("خطای ورود", ext.critical, ext.criticalContainer)
                        ConnectionState.OFFLINE -> Triple("قطع ارتباط", ext.critical, ext.criticalContainer)
                    }
                    StatusOverviewCard(
                        title = "وضعیت سرور",
                        primaryValue = srvLabel,
                        secondaryLine = "${state.config.host}:${state.config.port}",
                        statusColor = srvColor,
                        statusBg = srvBg,
                        illustration = IllustrationType.RASPBERRY_PI,
                        onClick = onOpenServerConfig,
                        isLtrSecondary = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_card_server")
                    )
                }
            }
        }

        // Device Summary Counters
        item {
            SolidCard(
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "خلاصه دستگاه‌ها",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            state.isShowingCachedData -> "ذخیره‌شده (آفلاین)"
                            state.isMockData -> "شبیه‌سازی"
                            state.config.useWss -> "وب‌سوکت امن (WSS)"
                            else -> "وب‌سوکت زنده (WS)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isShowingCachedData || state.isMockData) ext.warning else ext.success
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryMetricTile(
                        icon = Icons.Filled.Lightbulb,
                        label = "روشنایی",
                        value = "${PersianFormat.intFa(state.activeLightsCount)}/${PersianFormat.intFa(state.lights.size)}",
                        tint = ext.warning,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        icon = Icons.Filled.Power,
                        label = "پریزها",
                        value = "${PersianFormat.intFa(state.activePlugsCount)}/${PersianFormat.intFa(state.smartPlugs.size)}",
                        tint = ext.success,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        icon = Icons.Filled.Sensors,
                        label = "سنسورها",
                        value = PersianFormat.intFa(state.securitySensors.size),
                        tint = ext.cyan,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        icon = Icons.Filled.Bolt,
                        label = "آفلاین",
                        value = PersianFormat.intFa(state.offlineDevicesCount),
                        tint = if (state.offlineDevicesCount > 0) ext.critical else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.lastSyncUtc != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "آخرین همگام‌سازی: ${PersianFormat.formatUtcToLocalJalali(state.lastSyncUtc)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Scenes Strip
        item {
            SectionHeader(
                title = "سناریوهای سریع",
                actionLabel = "همه و قوانین",
                onAction = onOpenAutomation
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                state.scenes.forEach { scene ->
                    val icon = sceneIcon(scene.iconKey)
                    val enabled = state.canControlHardware
                    SolidCard(
                        contentPadding = 12.dp,
                        cornerRadius = 16.dp,
                        onClick = if (enabled) ({ onExecuteScene(scene) }) else null,
                        containerColor = if (enabled) ext.cardSurface else ext.cardSurface.copy(alpha = 0.6f),
                        modifier = Modifier
                            .width(136.dp)
                            .testTag("quick_scene_${scene.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = scene.name,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = scene.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = scene.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Quick Controls (Top 6 relay devices)
        item {
            SectionHeader(
                title = "کنترل سریع دستگاه‌ها",
                actionLabel = "هر ۱۶ کانال",
                onAction = onOpenDevices
            )
            Spacer(Modifier.height(10.dp))
            val quickDevices = state.devices.take(6)
            if (quickDevices.isEmpty()) {
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "هنوز دستگاهی همگام‌سازی نشده است.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "برای دریافت وضعیت واقعی رله‌های ۱۶ کاناله، از بخش تنظیمات سرور به سرور وب‌سوکت رزبری‌پای متصل شوید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickDevices.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { dev ->
                                val isLight = dev.type == DeviceType.LIGHT
                                val activeColor = if (isLight) ext.warning else ext.success
                                SolidCard(
                                    contentPadding = 12.dp,
                                    cornerRadius = 18.dp,
                                    borderColor = if (dev.isOn) activeColor.copy(alpha = 0.65f) else ext.cardBorder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_device_ch_${dev.channel}")
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        DeviceIllustration3D(
                                            type = if (isLight) IllustrationType.SMART_LIGHT else IllustrationType.SMART_PLUG,
                                            size = 42.dp,
                                            isActive = dev.isOn
                                        )
                                        RelayToggleSwitch(
                                            checked = dev.isOn,
                                            isPendingAck = dev.isPendingAck,
                                            enabled = state.canControlHardware && dev.isOnline,
                                            onToggle = { onToggleRelay(dev.channel, it) },
                                            activeColor = activeColor,
                                            testTag = "quick_switch_ch_${dev.channel}"
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = dev.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${PersianFormat.channelFa(dev.channel)} • ${
                                            when {
                                                dev.isPendingAck -> "در انتظار تأیید"
                                                dev.isOn -> "روشن"
                                                else -> "خاموش"
                                            }
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dev.isOn) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Subtle Brand Footer preserving English identity
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                LtrText(
                    text = stringResource(R.string.app_brand_display),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LtrText(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun StatusOverviewCard(
    title: String,
    primaryValue: String,
    secondaryLine: String,
    statusColor: Color,
    statusBg: Color,
    illustration: IllustrationType,
    onClick: () -> Unit,
    isLtrSecondary: Boolean = false,
    modifier: Modifier = Modifier
) {
    SolidCard(
        onClick = onClick,
        contentPadding = 14.dp,
        borderColor = statusColor.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            DeviceIllustration3D(
                type = illustration,
                size = 44.dp,
                accentColor = statusColor
            )
            StatusPill(
                text = primaryValue,
                textColor = statusColor,
                containerColor = statusBg
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        if (isLtrSecondary) {
            LtrText(text = secondaryLine)
        } else {
            Text(
                text = secondaryLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SummaryMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val ext = SmartHomeThemeTokens.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ext.cardElevated)
            .padding(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

fun sceneIcon(key: String): ImageVector = when (key) {
    "home" -> Icons.Filled.Home
    "away" -> Icons.Filled.Shield
    "night" -> Icons.Filled.Nightlight
    "relax" -> Icons.Filled.Weekend
    "power_off" -> Icons.Filled.PowerSettingsNew
    else -> Icons.Filled.Bolt
}
