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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.BatteryState
import com.example.data.model.ConnectionMode
import com.example.data.model.PowerState
import com.example.data.model.UserRole
import com.example.ui.components.LtrText
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun SettingsScreen(
    state: SmartHomeUiState,
    onToggleTheme: (Boolean) -> Unit,
    onSwitchMode: (ConnectionMode) -> Unit,
    onOpenServerConfig: () -> Unit,
    onOpenHardware: () -> Unit,
    onOpenAutomation: () -> Unit,
    onOpenPower: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onLogin: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    var showLoginDialog by remember { mutableStateOf(false) }

    val powerSummary = when (state.powerStatus.state) {
        PowerState.MAIN_POWER_AVAILABLE -> "برق اصلی در دسترس"
        PowerState.POWER_FAILURE_DETECTED -> "قطعی برق تشخیص داده شد"
        PowerState.POWER_RESTORED -> "برق اصلی وصل شد"
        PowerState.POWER_SENSOR_OFFLINE -> "سنسور برق آفلاین"
    }
    val battStateFa = when (state.batteryStatus.state) {
        BatteryState.CHARGING -> "در حال شارژ"
        BatteryState.DISCHARGING -> "در حال مصرف"
        BatteryState.FULL -> "کامل"
        BatteryState.LOW_BATTERY -> "شارژ کم"
        BatteryState.CRITICAL_BATTERY -> "بحرانی"
        BatteryState.BATTERY_SENSOR_OFFLINE -> "آفلاین"
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen_list")
    ) {
        item {
            Text(
                text = "تنظیمات",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LtrText(
                    text = "SMART HOME PRO — Intelligent Living, Simplified.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Account & Role Session Card
        item {
            SolidCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "حساب کاربری",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userSession.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.userSession.isAuthenticated) {
                                "${state.userSession.username} • نشست وب‌سوکت احراز‌شده"
                            } else {
                                "احراز هویت نشده — کنترل سخت‌افزار قفل است"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = when {
                            state.userSession.isAuthenticated && state.userSession.role == UserRole.ADMIN -> "مدیر"
                            state.userSession.isAuthenticated -> "کاربر"
                            else -> "مهمان"
                        },
                        textColor = if (state.isAdmin) ext.info else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (state.isAdmin) ext.infoContainer else ext.cardElevated
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (state.userSession.isAuthenticated) {
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروج")
                        }
                        Button(
                            onClick = { showLoginDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("تغییر حساب")
                        }
                    } else {
                        Button(
                            onClick = { showLoginDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_login_button")
                        ) {
                            Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ورود و اتصال")
                        }
                    }
                }
            }
        }

        // Appearance & Operation Mode
        item { SectionHeader(title = "ظاهر و حالت ارتباط") }
        item {
            SolidCard(contentPadding = 0.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("پوسته تاریک", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (state.config.isDarkTheme) "سرمه‌ای شب و ذغالی عمیق" else "سفید تمیز و خاکستری ملایم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.config.isDarkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ext.cardBorder)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.Science, contentDescription = null, tint = ext.warning)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("حالت شبیه‌سازی آزمایشی (Mock)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) {
                                "فعال — پاسخ‌های شبیه‌سازی‌شده برای توسعه و پیش‌نمایش"
                            } else {
                                "غیرفعال — استفاده از ارتباط واقعی WebSocket"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) ext.warning else ext.success
                        )
                    }
                    Switch(
                        checked = state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE,
                        onCheckedChange = { mock ->
                            onSwitchMode(if (mock) ConnectionMode.MOCK_PROTOTYPE else ConnectionMode.REAL_WEBSOCKET)
                        },
                        modifier = Modifier.testTag("mock_mode_toggle_switch")
                    )
                }
            }
        }

        // Dedicated System Screens
        item { SectionHeader(title = "کنترلر و پایش سیستم") }
        item {
            SolidCard(contentPadding = 0.dp, modifier = Modifier.fillMaxWidth()) {
                SettingsNavRow(
                    icon = Icons.Filled.Dns,
                    iconTint = ext.cyan,
                    title = "پیکربندی سرور",
                    subtitle = "${if (state.config.useWss) "WSS امن" else "WS محلی"} • ${state.config.host}:${state.config.port}",
                    onClick = onOpenServerConfig,
                    testTag = "nav_server_config"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Memory,
                    iconTint = ext.info,
                    title = "مدیریت سخت‌افزار",
                    subtitle = "رزبری‌پای ۳ مدل B+، ماژول MCP23017 و رله ۱۶ کاناله",
                    onClick = onOpenHardware,
                    testTag = "nav_hardware_mgmt"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.AutoAwesome,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "اتوماسیون و سناریوها",
                    subtitle = "${PersianFormat.intFa(state.scenes.size)} سناریو • ${PersianFormat.intFa(state.automationRules.count { it.isEnabled })} قانون فعال",
                    onClick = onOpenAutomation,
                    testTag = "nav_automation"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Bolt,
                    iconTint = ext.warning,
                    title = "پایش برق اصلی",
                    subtitle = powerSummary,
                    onClick = onOpenPower,
                    testTag = "nav_power_monitoring"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.BatteryChargingFull,
                    iconTint = ext.success,
                    title = "وضعیت باتری پشتیبان",
                    subtitle = state.batteryStatus.percentage?.let { "${PersianFormat.intFa(it)}٪ • $battStateFa" } ?: PersianFormat.NOT_AVAILABLE,
                    onClick = onOpenBattery,
                    testTag = "nav_battery_monitoring"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.History,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "تاریخچه رویدادها",
                    subtitle = "گزارش یکپارچه امنیت، برق و اتوماسیون (به وقت محلی)",
                    onClick = onOpenHistory,
                    testTag = "nav_event_history"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Notifications,
                    iconTint = ext.critical,
                    title = "مرکز اعلان‌ها",
                    subtitle = "${PersianFormat.intFa(state.unreadNotificationsCount)} اعلان خوانده‌نشده",
                    onClick = onOpenNotifications,
                    testTag = "nav_notifications"
                )
            }
        }

        item {
            Text(
                text = "نسخه ۲.۰.۰ • سرویس ارتباطی پایدار WebSocket (WS / WSS)\nنکته امنیتی: برای دسترسی از راه دور خارج از شبکه محلی، از وب‌سوکت امن (WSS) یا شبکه خصوصی VPN استفاده کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showLoginDialog) {
        var username by remember { mutableStateOf(state.config.username) }
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLoginDialog = false },
            title = { Text("احراز هویت نشست وب‌سوکت") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) {
                            "در حالت شبیه‌سازی: نام کاربری «admin» را برای دسترسی مدیر یا هر نام دیگری را برای کاربر عادی وارد کنید."
                        } else {
                            "اتصال به ${state.config.buildWebSocketUrl()} برقرار می‌شود. رمز عبور هرگز روی دستگاه ذخیره نمی‌شود."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("نام کاربری") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("رمز عبور") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.authError != null) {
                        Text(
                            text = state.authError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.critical
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onLogin(username.trim(), password)
                    showLoginDialog = false
                }) { Text("ورود و اتصال") }
            },
            dismissButton = {
                TextButton(onClick = { showLoginDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f))
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 64.dp)
            .height(1.dp)
            .background(SmartHomeThemeTokens.colors.cardBorder)
    )
}
