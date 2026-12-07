package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BatteryHistoryPoint
import com.example.data.model.ConnectionMode
import com.example.data.model.ConnectionState
import com.example.data.model.NotificationSeverity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.util.PersianFormat

/**
 * Renders technical identifiers (IP, ws:// URL, brand name, GPIO pins) cleanly in LTR inside an RTL layout.
 */
@Composable
fun LtrText(
    text: String,
    style: TextStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
}

/**
 * Solid matte rectangular card — NO glassmorphism, NO blur, NO transparent glass panels.
 */
@Composable
fun SolidCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SmartHomeThemeTokens.colors.cardBorder,
    containerColor: Color = SmartHomeThemeTokens.colors.cardSurface,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        color = containerColor,
        shape = shape,
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(shape)
            .border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Premium hardware toggle switch with built-in ACK loading spinner.
 * Visually waits for Raspberry Pi WebSocket server confirmation before snapping state.
 * Works seamlessly in RTL layout (Modifier.offset mirrors x automatically in RTL!).
 */
@Composable
fun RelayToggleSwitch(
    checked: Boolean,
    isPendingAck: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String = "relay_switch"
) {
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant
            checked -> activeColor
            else -> SmartHomeThemeTokens.colors.cardElevated
        },
        label = "trackColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thumbOffset"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .testTag(testTag)
            .size(width = 54.dp, height = 32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked && enabled) activeColor else SmartHomeThemeTokens.colors.cardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = enabled && !isPendingAck) { onToggle(!checked) }
            .padding(2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        ) {
            if (isPendingAck) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = activeColor
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    containerColor: Color,
    dotColor: Color? = textColor,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SystemStateBanners(
    connectionMode: ConnectionMode,
    connectionState: ConnectionState,
    lastSyncUtc: String?,
    activeIntrusionZone: String?,
    onOpenServerConfig: () -> Unit,
    onAcknowledgeAlarm: () -> Unit,
    canAcknowledge: Boolean
) {
    val ext = SmartHomeThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (activeIntrusionZone != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.critical)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "هشدار نفوذ",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "هشدار نفوذ تشخیص داده شد!",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "زون: ${PersianFormat.zoneLabel(activeIntrusionZone)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
                if (canAcknowledge) {
                    Button(
                        onClick = onAcknowledgeAlarm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = ext.critical
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("banner_ack_alarm_button")
                    ) {
                        Text("تأیید", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (connectionMode == ConnectionMode.MOCK_PROTOTYPE) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.warningContainer)
                    .border(1.dp, ext.warning.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenServerConfig)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Science,
                    contentDescription = "حالت شبیه‌سازی",
                    tint = ext.warning,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.mock_mode_banner),
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.warning,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "پیکربندی",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.warning
                )
            }
        }

        if (connectionState != ConnectionState.ONLINE) {
            val label = when (connectionState) {
                ConnectionState.CONNECTING -> "در حال برقراری اتصال وب‌سوکت با سرور..."
                ConnectionState.RECONNECTING -> "قطع ارتباط با سرور — تلاش خودکار برای اتصال مجدد"
                ConnectionState.AUTH_FAILED -> "خطای احراز هویت — نام کاربری و رمز را بررسی کنید"
                ConnectionState.OFFLINE -> "قطع ارتباط با سرور — کنترل‌ها غیرفعال (نمایش وضعیت ذخیره‌شده)"
                ConnectionState.ONLINE -> ""
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.criticalContainer)
                    .border(1.dp, ext.critical.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenServerConfig)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "قطع ارتباط با سرور",
                    tint = ext.critical,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.critical
                    )
                    if (lastSyncUtc != null) {
                        Text(
                            text = "آخرین همگام‌سازی: ${PersianFormat.formatUtcToLocalJalali(lastSyncUtc)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("subscreen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun BatteryArcGauge(
    percentage: Int?,
    color: Color,
    trackColor: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(164.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = 14.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (percentage != null) {
                val sweep = (percentage.coerceIn(0, 100) / 100f) * 260f
                drawArc(
                    color = color,
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (percentage != null) "${PersianFormat.intFa(percentage)}٪" else "—",
                style = MaterialTheme.typography.displaySmall,
                color = if (percentage != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
    }
}

@Composable
fun BatteryHistoryChart(
    points: List<BatteryHistoryPoint>,
    lineColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            Text(
                text = "در دسترس نیست — در انتظار ثبت نمونه‌های کافی از سخت‌افزار",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    // Render time-series chart consistently left-to-right (oldest -> newest)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val w = size.width
                val h = size.height
                val padY = 12.dp.toPx()
                val usableH = h - padY * 2
                for (i in 0..3) {
                    val y = padY + (usableH * i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
                val stepX = w / (points.size - 1).coerceAtLeast(1)
                val path = Path()
                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val y = padY + usableH * (1f - (pt.percentage.coerceIn(0, 100) / 100f))
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val y = padY + usableH * (1f - (pt.percentage.coerceIn(0, 100) / 100f))
                    drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                points.forEach { pt ->
                    Text(
                        text = PersianFormat.digits(pt.label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun severityColors(severity: NotificationSeverity): Pair<Color, Color> {
    val ext = SmartHomeThemeTokens.colors
    return when (severity) {
        NotificationSeverity.NORMAL -> ext.success to ext.successContainer
        NotificationSeverity.INFO -> ext.info to ext.infoContainer
        NotificationSeverity.WARNING -> ext.warning to ext.warningContainer
        NotificationSeverity.CRITICAL -> ext.critical to ext.criticalContainer
    }
}

fun formatShortUtc(utc: String?): String = PersianFormat.formatUtcToLocalJalali(utc)
