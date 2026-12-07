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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceIconKey
import com.example.data.model.DeviceType
import com.example.data.model.RelayDevice
import com.example.data.model.Room
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.RelayToggleSwitch
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun DevicesScreen(
    state: SmartHomeUiState,
    onToggleRelay: (Int, Boolean) -> Unit,
    onAllLights: (Boolean) -> Unit,
    onUpdateDevice: (Int, String, String, DeviceIconKey) -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = روشنایی, 1 = پریز هوشمند
    var editingDevice by remember { mutableStateOf<RelayDevice?>(null) }

    val list = if (selectedTab == 0) state.lights else state.smartPlugs

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("devices_screen_list")
    ) {
        item {
            Text(
                text = "دستگاه‌ها",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "کنترلر رله ۱۶ کاناله • تغییر وضعیت فقط پس از تأیید سرور",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.cardSurface)
                    .padding(4.dp)
            ) {
                SegmentTabButton(
                    label = "روشنایی (${PersianFormat.intFa(state.activeLightsCount)}/${PersianFormat.intFa(state.lights.size)})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_lighting")
                )
                SegmentTabButton(
                    label = "پریز هوشمند (${PersianFormat.intFa(state.activePlugsCount)}/${PersianFormat.intFa(state.smartPlugs.size)})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_smart_plugs")
                )
            }
        }

        if (selectedTab == 0) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onAllLights(true) },
                        enabled = state.canControlHardware && !state.isBulkCommandPending,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.warning,
                            contentColor = Color(0xFF0B1120)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("all_lights_on_button")
                    ) {
                        Icon(Icons.Filled.FlashOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("روشن همه", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onAllLights(false) },
                        enabled = state.canControlHardware && !state.isBulkCommandPending,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("all_lights_off_button")
                    ) {
                        Icon(Icons.Filled.FlashOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("خاموش همه", maxLines = 1)
                    }
                }
            }
        } else {
            item {
                val totalWatts = state.smartPlugs.mapNotNull { it.powerWatts }.sum()
                val totalKwh = state.smartPlugs.mapNotNull { it.energyKwhToday }.sum()
                SolidCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("توان مصرفی کل پریزها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${PersianFormat.doubleFa(totalWatts, 1)} وات",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ext.success
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("مصرف انرژی امروز", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${PersianFormat.doubleFa(totalKwh, 2)} کیلووات‌ساعت",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ext.cyan
                            )
                        }
                    }
                }
            }
        }

        items(list, key = { it.id }) { dev ->
            val roomName = state.rooms.firstOrNull { it.id == dev.roomId }?.name ?: "تعیین‌نشده"
            RelayDeviceCard(
                device = dev,
                roomName = roomName,
                canControl = state.canControlHardware,
                onToggle = { onToggleRelay(dev.channel, it) },
                onEdit = { editingDevice = dev }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    editingDevice?.let { dev ->
        EditDeviceDialog(
            device = dev,
            rooms = state.rooms,
            onDismiss = { editingDevice = null },
            onSave = { name, roomId, icon ->
                onUpdateDevice(dev.channel, name, roomId, icon)
                editingDevice = null
            }
        )
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RelayDeviceCard(
    device: RelayDevice,
    roomName: String,
    canControl: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val ext = SmartHomeThemeTokens.colors
    val isLight = device.type == DeviceType.LIGHT
    val activeColor = if (isLight) ext.warning else ext.success

    SolidCard(
        borderColor = when {
            device.lastError != null -> ext.critical
            device.isOn -> activeColor.copy(alpha = 0.65f)
            else -> ext.cardBorder
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_ch_${device.channel}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            DeviceIllustration3D(
                type = if (isLight) IllustrationType.SMART_LIGHT else IllustrationType.SMART_PLUG,
                size = 54.dp,
                isActive = device.isOn && device.isOnline
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = PersianFormat.channelFa(device.channel),
                        textColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        dotColor = null
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$roomName • ${if (device.isOnline) "متصل" else "قطع ارتباط"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (device.isOnline) MaterialTheme.colorScheme.onSurfaceVariant else ext.critical
                )
                Text(
                    text = when {
                        device.isPendingAck -> "در انتظار تأیید وب‌سوکت سرور..."
                        device.isOn -> "وضعیت واقعی: روشن • ${PersianFormat.formatUtcToLocalTime(device.lastUpdatedUtc)}"
                        else -> "وضعیت واقعی: خاموش • ${PersianFormat.formatUtcToLocalTime(device.lastUpdatedUtc)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.isPendingAck) ext.cyan else if (device.isOn) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.cd_edit_device),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            RelayToggleSwitch(
                checked = device.isOn,
                isPendingAck = device.isPendingAck,
                enabled = canControl && device.isOnline,
                onToggle = onToggle,
                activeColor = activeColor,
                testTag = "device_switch_ch_${device.channel}"
            )
        }

        if (!isLight) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ext.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "توان: ${device.powerWatts?.let { "${PersianFormat.doubleFa(it, 1)} وات" } ?: PersianFormat.NOT_AVAILABLE}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.powerWatts != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "امروز: ${device.energyKwhToday?.let { "${PersianFormat.doubleFa(it, 2)} kWh" } ?: PersianFormat.NOT_AVAILABLE}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.energyKwhToday != null) ext.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (device.lastError != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "خطای اجرا: ${device.lastError}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.critical
            )
        }
    }
}

@Composable
private fun EditDeviceDialog(
    device: RelayDevice,
    rooms: List<Room>,
    onDismiss: () -> Unit,
    onSave: (String, String, DeviceIconKey) -> Unit
) {
    var name by remember { mutableStateOf(device.name) }
    var selectedRoomId by remember { mutableStateOf(device.roomId) }
    var selectedIcon by remember { mutableStateOf(device.iconKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("پیکربندی ${PersianFormat.channelFa(device.channel)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام دستگاه") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("انتخاب اتاق", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(180.dp)
                ) {
                    items(rooms, key = { it.id }) { room ->
                        val isSelected = selectedRoomId == room.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else SmartHomeThemeTokens.colors.cardElevated
                                )
                                .clickable { selectedRoomId = room.id }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = room.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, selectedRoomId, selectedIcon) }) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
