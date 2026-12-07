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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectionMode
import com.example.data.model.ConnectionState
import com.example.data.model.HardwareHealth
import com.example.data.model.ServerConfig
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.LtrText
import com.example.ui.components.SectionHeader
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun HardwareManagementScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSimIntrusion: () -> Unit,
    onSimMotion: () -> Unit,
    onSimClimate: () -> Unit,
    onSimPowerFail: () -> Unit,
    onSimPowerRestore: () -> Unit,
    onSimLowBatt: (Boolean) -> Unit,
    onSimSensorOffline: () -> Unit,
    onSimHardwareWarning: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "مدیریت سخت‌افزار",
                subtitle = "لایه سخت‌افزاری رزبری‌پای ۳ مدل B+ و گذرگاه I2C/GPIO",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "به‌روزرسانی وضعیت سخت‌افزار")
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DeviceIllustration3D(
                            type = IllustrationType.RASPBERRY_PI,
                            size = 76.dp,
                            isActive = state.connectionState == ConnectionState.ONLINE
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.controllerModel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "نسخه سرور: ${state.serverVersion} • زمان کارکرد: ${state.uptimeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "دمای پردازنده: ${state.cpuTempC?.let { "${PersianFormat.doubleFa(it, 1)} °C" } ?: PersianFormat.NOT_AVAILABLE}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.cyan
                            )
                        }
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
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = ext.warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "هشدار منطق ۳.۳ ولت و قطبیت رله: پایه‌های GPIO رزبری‌پای دقیقاً ۳.۳ ولتی هستند و هرگز نباید سیگنال ۵ ولت مستقیم به آن‌ها اعمال شود. پیش از فعال‌سازی خروجی‌های فیزیکی، قطبیت برد رله (Active-Low یا Active-High) را در فایل پیکربندی سرور بررسی کنید.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Mock Prototype Simulator — ONLY visible when MOCK_PROTOTYPE is active!
            if (state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) {
                item {
                    SolidCard(
                        borderColor = ext.warning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = ext.warning)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("شبیه‌ساز رویدادهای لحظه‌ای وب‌سوکت", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "فقط برای توسعه و تست — در حالت وب‌سوکت واقعی مخفی است.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onSimIntrusion,
                                colors = ButtonDefaults.buttonColors(containerColor = ext.critical),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("sim_intrusion_btn")
                            ) { Text("هشدار نفوذ", style = MaterialTheme.typography.labelMedium) }
                            FilledTonalButton(
                                onClick = onSimMotion,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("تشخیص حرکت", style = MaterialTheme.typography.labelMedium) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = onSimPowerFail,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("قطعی برق", style = MaterialTheme.typography.labelMedium) }
                            FilledTonalButton(
                                onClick = onSimPowerRestore,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("وصل برق", style = MaterialTheme.typography.labelMedium) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onSimLowBatt(false) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("باتری کم (۱۷٪)", style = MaterialTheme.typography.labelMedium) }
                            OutlinedButton(
                                onClick = { onSimLowBatt(true) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("بحرانی (۹٪)", style = MaterialTheme.typography.labelMedium) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onSimClimate,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("دما/رطوبت", style = MaterialTheme.typography.labelMedium) }
                            OutlinedButton(
                                onClick = onSimSensorOffline,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("قطع سنسور", style = MaterialTheme.typography.labelMedium) }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSimHardwareWarning,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("شبیه‌سازی هشدار سخت‌افزار I2C", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }

            item { SectionHeader(title = "ماژول‌های سخت‌افزاری (${PersianFormat.intFa(state.hardwareModules.size)})") }

            items(state.hardwareModules, key = { it.id }) { mod ->
                val (fg, bg) = when (mod.health) {
                    HardwareHealth.HEALTHY -> ext.success to ext.successContainer
                    HardwareHealth.WARNING -> ext.warning to ext.warningContainer
                    HardwareHealth.ERROR, HardwareHealth.OFFLINE -> ext.critical to ext.criticalContainer
                }
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mod.name, style = MaterialTheme.typography.titleMedium)
                            Text(mod.model, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(text = PersianFormat.healthLabel(mod.health), textColor = fg, containerColor = bg)
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.cardElevated)
                            .padding(10.dp)
                    ) {
                        Text("گذرگاه: ${mod.busInterface}", style = MaterialTheme.typography.labelSmall, color = ext.cyan)
                        Text("نگاشت پایه‌ها: ${mod.pinMapping}", style = MaterialTheme.typography.labelSmall)
                        Text(mod.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "ایمنی: ${mod.safetyNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.warning
                    )
                }
            }
        }
    }
}

@Composable
fun ServerConfigScreen(
    state: SmartHomeUiState,
    onBack: () -> Unit,
    onSave: (ServerConfig) -> Unit,
    onTestConnection: (ServerConfig) -> Unit,
    onConnect: (ServerConfig, String) -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    var host by remember(state.config.host) { mutableStateOf(state.config.host) }
    var portText by remember(state.config.port) { mutableStateOf(state.config.port.toString()) }
    var wsPath by remember(state.config.wsPath) { mutableStateOf(state.config.wsPath) }
    var timeoutText by remember(state.config.timeoutSeconds) { mutableStateOf(state.config.timeoutSeconds.toString()) }
    var homeName by remember(state.config.homeName) { mutableStateOf(state.config.homeName) }
    var username by remember(state.config.username) { mutableStateOf(state.config.username) }
    var password by remember { mutableStateOf("") }
    var autoReconnect by remember(state.config.autoReconnect) { mutableStateOf(state.config.autoReconnect) }
    var useWss by remember(state.config.useWss) { mutableStateOf(state.config.useWss) }
    var useMock by remember(state.config.connectionMode) { mutableStateOf(state.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) }

    fun draftConfig(): ServerConfig = state.config.copy(
        host = host.trim().ifEmpty { "192.168.1.100" },
        port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 8765,
        wsPath = wsPath.trim().ifEmpty { "/ws" },
        timeoutSeconds = timeoutText.toIntOrNull()?.coerceIn(2, 30) ?: 8,
        homeName = homeName.trim().ifEmpty { "منزل اصلی" },
        username = username.trim().ifEmpty { "admin" },
        autoReconnect = autoReconnect,
        useWss = useWss,
        connectionMode = if (useMock) ConnectionMode.MOCK_PROTOTYPE else ConnectionMode.REAL_WEBSOCKET
    )

    val connStatusFa = when (state.connectionState) {
        ConnectionState.ONLINE -> "متصل"
        ConnectionState.CONNECTING -> "در حال اتصال"
        ConnectionState.RECONNECTING -> "تلاش مجدد"
        ConnectionState.OFFLINE -> "قطع ارتباط"
        ConnectionState.AUTH_FAILED -> "خطای احراز هویت"
    }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = "پیکربندی سرور",
                subtitle = "ارتباط پایدار دوطرفه WebSocket (WS / WSS)",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val (sColor, sBg) = when (state.connectionState) {
                    ConnectionState.ONLINE -> ext.success to ext.successContainer
                    ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> ext.warning to ext.warningContainer
                    ConnectionState.OFFLINE, ConnectionState.AUTH_FAILED -> ext.critical to ext.criticalContainer
                }
                SolidCard(borderColor = sColor.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("وضعیت سرور", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "آخرین همگام‌سازی: ${PersianFormat.formatUtcToLocalJalali(state.lastSyncUtc)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            LtrText(text = draftConfig().buildWebSocketUrl(), color = ext.cyan)
                        }
                        StatusPill(text = connStatusFa, textColor = sColor, containerColor = sBg)
                    }
                }
            }

            item {
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Text("نشانی سرور وب‌سوکت رزبری‌پای", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = homeName,
                        onValueChange = { homeName = it },
                        label = { Text("نام نمایشی منزل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("نشانی IP یا دامنه رزبری‌پای") },
                        placeholder = { Text("192.168.1.100") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("server_ip_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit) },
                            label = { Text("پورت وب‌سوکت") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("server_port_input")
                        )
                        OutlinedTextField(
                            value = wsPath,
                            onValueChange = { wsPath = it },
                            label = { Text("مسیر (Path)") },
                            placeholder = { Text("/ws") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = timeoutText,
                        onValueChange = { timeoutText = it.filter(Char::isDigit) },
                        label = { Text("مهلت انتظار اتصال (ثانیه)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("اتصال مجدد خودکار و همگام‌سازی", style = MaterialTheme.typography.titleSmall)
                            Text("بازگردانی خودکار وب‌سوکت و دریافت وضعیت دستگاه‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoReconnect, onCheckedChange = { autoReconnect = it })
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("وب‌سوکت امن رمزنگاری‌شده (WSS)", style = MaterialTheme.typography.titleSmall)
                            Text("الزامی برای ارتباط امن از راه دور (TLS 1.2+)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = useWss, onCheckedChange = { useWss = it })
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حالت شبیه‌سازی آزمایشی (Mock)", style = MaterialTheme.typography.titleSmall)
                            Text("برای اتصال به سرور واقعی پایتون غیرفعال کنید", style = MaterialTheme.typography.bodySmall, color = if (useMock) ext.warning else ext.success)
                        }
                        Switch(checked = useMock, onCheckedChange = { useMock = it })
                    }
                }
            }

            item {
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Text("احراز هویت نشست وب‌سوکت", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "رمز عبور فقط در زمان احراز هویت ارسال می‌شود و هرگز روی حافظه ذخیره نمی‌گردد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("نام کاربری") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("رمز عبور") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            state.lastConnectionTest?.let { res ->
                item {
                    val color = if (res.reachable) ext.success else ext.critical
                    val bg = if (res.reachable) ext.successContainer else ext.criticalContainer
                    SolidCard(containerColor = bg, borderColor = color, contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (res.reachable) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                contentDescription = null,
                                tint = color
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(res.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = "تأخیر: ${PersianFormat.digits(res.latencyMs.toString())} میلی‌ثانیه • پروتکل: JSON روی ${if (res.wssUsed) "WSS" else "WS"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onTestConnection(draftConfig()) },
                        enabled = !state.isTestingConnection,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_connection_button")
                    ) {
                        if (state.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("تست اتصال")
                    }
                    FilledTonalButton(
                        onClick = { onSave(draftConfig()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("ذخیره تنظیمات") }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onConnect(draftConfig(), password) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("connect_server_button")
                ) {
                    Text(if (useMock) "فعال‌سازی کنترلر آزمایشی" else "ذخیره و اتصال با وب‌سوکت")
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
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ext.info, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "امنیت شبکه: برای ارتباط محلی روی Wi-Fi خانگی از WS و برای دسترسی از راه دور حتماً از WSS (TLS رمزنگاری‌شده) یا شبکه خصوصی امن (مانند WireGuard VPN) استفاده کنید.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
