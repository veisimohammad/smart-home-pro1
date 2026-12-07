package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceType
import com.example.data.model.Room
import com.example.ui.components.DeviceIllustration3D
import com.example.ui.components.IllustrationType
import com.example.ui.components.RelayToggleSwitch
import com.example.ui.components.SolidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat
import com.example.ui.viewmodel.SmartHomeUiState

@Composable
fun RoomsScreen(
    state: SmartHomeUiState,
    onOpenRoom: (String) -> Unit,
    onCreateRoom: (String, String) -> Unit,
    onToggleRoomAll: (String, Boolean) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("rooms_screen_list")
        ) {
            item {
                Text(
                    text = "اتاق‌ها",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${PersianFormat.intFa(state.rooms.size)} فضا • برای مدیریت دستگاه‌ها روی اتاق ضربه بزنید",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
            }

            items(state.rooms.chunked(2)) { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    pair.forEach { room ->
                        val roomDevices = state.devices.filter { it.roomId == room.id }
                        val activeCount = roomDevices.count { it.isOn }
                        val accent = Color(room.accentHex)
                        RoomCard(
                            room = room,
                            totalDevices = roomDevices.size,
                            activeDevices = activeCount,
                            accent = accent,
                            controlsEnabled = state.canControlHardware && roomDevices.isNotEmpty(),
                            onClick = { onOpenRoom(room.id) },
                            onMasterToggle = { onToggleRoomAll(room.id, activeCount == 0) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("room_card_${room.id}")
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_room_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_room))
        }
    }

    if (showCreateDialog) {
        var roomName by remember { mutableStateOf("") }
        var selectedIcon by remember { mutableStateOf("living") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("ایجاد اتاق جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { roomName = it },
                        label = { Text("نام اتاق") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_room_name_input")
                    )
                    Text("انتخاب آیکون", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("living", "bedroom", "kitchen", "office", "bathroom", "other").forEach { key ->
                            val selected = selectedIcon == key
                            IconButton(
                                onClick = { selectedIcon = key },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else SmartHomeThemeTokens.colors.cardElevated
                                    )
                            ) {
                                Icon(
                                    imageVector = roomIconForKey(key),
                                    contentDescription = roomIconLabel(key),
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (roomName.isNotBlank()) {
                            onCreateRoom(roomName, selectedIcon)
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_create_room_button")
                ) { Text("ایجاد") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun RoomCard(
    room: Room,
    totalDevices: Int,
    activeDevices: Int,
    accent: Color,
    controlsEnabled: Boolean,
    onClick: () -> Unit,
    onMasterToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = SmartHomeThemeTokens.colors
    SolidCard(
        onClick = onClick,
        contentPadding = 14.dp,
        borderColor = if (activeDevices > 0) accent.copy(alpha = 0.65f) else ext.cardBorder,
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = roomIconForKey(room.iconKey),
                    contentDescription = room.name,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (room.temperatureC != null) {
                StatusPill(
                    text = "${PersianFormat.doubleFa(room.temperatureC, 1)}°C",
                    textColor = ext.cyan,
                    containerColor = ext.cyanContainer,
                    dotColor = null
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = room.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${PersianFormat.intFa(activeDevices)} از ${PersianFormat.intFa(totalDevices)} فعال",
            style = MaterialTheme.typography.bodySmall,
            color = if (activeDevices > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onMasterToggle,
            enabled = controlsEnabled,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (activeDevices > 0) "خاموش کردن همه" else "روشن کردن همه",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun RoomDetailScreen(
    roomId: String,
    state: SmartHomeUiState,
    onBack: () -> Unit,
    onRenameRoom: (String, String) -> Unit,
    onToggleRelay: (Int, Boolean) -> Unit,
    onToggleRoomAll: (String, Boolean) -> Unit,
    onAssignDevice: (Int, String) -> Unit
) {
    val room = state.rooms.firstOrNull { it.id == roomId }
    val roomDevices = state.devices.filter { it.roomId == roomId }
    val otherDevices = state.devices.filter { it.roomId != roomId }
    val ext = SmartHomeThemeTokens.colors

    var showRenameDialog by remember { mutableStateOf(false) }
    var showAssignDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = room?.name ?: "اتاق",
                subtitle = "${PersianFormat.intFa(roomDevices.count { it.isOn })} فعال • ${PersianFormat.intFa(roomDevices.size)} مدار اختصاص‌یافته",
                onBack = onBack,
                actions = {
                    if (room != null) {
                        IconButton(onClick = { showRenameDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "تغییر نام اتاق")
                        }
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
            if (room?.temperatureC != null) {
                item {
                    SolidCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DeviceIllustration3D(
                                type = IllustrationType.TEMPERATURE_SENSOR,
                                size = 48.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("دما و رطوبت محیط", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "دما: ${PersianFormat.doubleFa(room.temperatureC, 1)}°C • رطوبت: ${
                                        room.humidityPercent?.let { "${PersianFormat.intFa(it)}٪" } ?: PersianFormat.NOT_AVAILABLE
                                    }",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.cyan
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onToggleRoomAll(roomId, true) },
                        enabled = state.canControlHardware && roomDevices.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("روشن همه") }
                    OutlinedButton(
                        onClick = { onToggleRoomAll(roomId, false) },
                        enabled = state.canControlHardware && roomDevices.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("خاموش همه") }
                    FilledTonalButton(
                        onClick = { showAssignDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("افزودن") }
                }
            }

            if (roomDevices.isEmpty()) {
                item {
                    SolidCard(modifier = Modifier.fillMaxWidth()) {
                        Text("هیچ دستگاهی به این اتاق اختصاص نیافته است", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "برای انتقال هر یک از چراغ‌ها یا پریزهای هوشمند به این اتاق، دکمه «افزودن» را لمس کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(roomDevices, key = { it.id }) { dev ->
                    val isLight = dev.type == DeviceType.LIGHT
                    val activeColor = if (isLight) ext.warning else ext.success
                    SolidCard(
                        borderColor = if (dev.isOn) activeColor.copy(alpha = 0.6f) else ext.cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DeviceIllustration3D(
                                type = if (isLight) IllustrationType.SMART_LIGHT else IllustrationType.SMART_PLUG,
                                size = 48.dp,
                                isActive = dev.isOn
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${PersianFormat.channelFa(dev.channel)} • ${if (isLight) "روشنایی" else "پریز هوشمند"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (roomId != "other") {
                                TextButton(onClick = { onAssignDevice(dev.channel, "other") }) {
                                    Text("حذف", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            RelayToggleSwitch(
                                checked = dev.isOn,
                                isPendingAck = dev.isPendingAck,
                                enabled = state.canControlHardware && dev.isOnline,
                                onToggle = { onToggleRelay(dev.channel, it) },
                                activeColor = activeColor
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && room != null) {
        var nameInput by remember { mutableStateOf(room.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("تغییر نام اتاق") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("نام جدید اتاق") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameRoom(room.id, nameInput)
                    showRenameDialog = false
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showAssignDialog) {
        AlertDialog(
            onDismissRequest = { showAssignDialog = false },
            title = { Text("افزودن دستگاه به اتاق") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(280.dp)
                ) {
                    items(otherDevices, key = { it.id }) { dev ->
                        val currentRoomName = state.rooms.firstOrNull { it.id == dev.roomId }?.name ?: dev.roomId
                        SolidCard(
                            contentPadding = 10.dp,
                            cornerRadius = 12.dp,
                            onClick = {
                                onAssignDevice(dev.channel, roomId)
                                showAssignDialog = false
                            }
                        ) {
                            Text(dev.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${PersianFormat.channelFa(dev.channel)} • مکان فعلی: $currentRoomName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAssignDialog = false }) { Text("بستن") }
            }
        )
    }
}

fun roomIconForKey(key: String): ImageVector = when (key) {
    "living" -> Icons.Filled.Weekend
    "bedroom" -> Icons.Filled.Bed
    "kitchen" -> Icons.Filled.Kitchen
    "bathroom" -> Icons.Filled.Bathtub
    "office" -> Icons.Filled.Computer
    "hallway" -> Icons.Filled.DoorFront
    else -> Icons.Filled.GridView
}

private fun roomIconLabel(key: String): String = when (key) {
    "living" -> "نشیمن"
    "bedroom" -> "اتاق خواب"
    "kitchen" -> "آشپزخانه"
    "bathroom" -> "حمام"
    "office" -> "اتاق کار"
    "hallway" -> "راهرو"
    else -> "سایر"
}
