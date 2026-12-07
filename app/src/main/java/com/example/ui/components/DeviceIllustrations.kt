package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

enum class IllustrationType {
    APP_LOGO,
    SMART_LIGHT,
    SMART_PLUG,
    SECURITY_SENSOR,
    RASPBERRY_PI,
    DOOR_SENSOR,
    MOTION_DETECTOR,
    BATTERY,
    ELECTRICITY,
    TEMPERATURE_SENSOR
}

/**
 * Modern custom 3D-inspired device illustrations.
 * Combines pre-rendered 3D matte product artwork with solid matte-3D Canvas illustrations
 * for all 9 required hardware categories (zero glassmorphism).
 */
@Composable
fun DeviceIllustration3D(
    type: IllustrationType,
    size: Dp = 56.dp,
    isActive: Boolean = true,
    accentColor: Color? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.26f)
    val bgColor = Color(0xFF131B2E)

    when (type) {
        IllustrationType.APP_LOGO -> {
            Image(
                painter = painterResource(R.drawable.ic_smarthome_logo_fg_1796675961570),
                contentDescription = contentDescription ?: "لوگوی SMART HOME PRO",
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(shape)
            )
        }
        IllustrationType.SMART_LIGHT -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = if (isActive) Color(0xFFF59E0B) else Color(0xFF263352),
                        shape = shape
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.img_device_light_3d_1796675963502),
                    contentDescription = contentDescription ?: "تصویر چراغ هوشمند",
                    contentScale = ContentScale.Crop,
                    alpha = if (isActive) 1f else 0.48f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        IllustrationType.SMART_PLUG -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = if (isActive) Color(0xFF10B981) else Color(0xFF263352),
                        shape = shape
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.img_device_plug_3d_1796675963713),
                    contentDescription = contentDescription ?: "تصویر پریز هوشمند",
                    contentScale = ContentScale.Crop,
                    alpha = if (isActive) 1f else 0.48f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        IllustrationType.SECURITY_SENSOR -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = accentColor ?: if (isActive) Color(0xFF2563EB) else Color(0xFF263352),
                        shape = shape
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.img_device_security_3d_1796675966040),
                    contentDescription = contentDescription ?: "تصویر سنسور امنیتی",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        IllustrationType.RASPBERRY_PI -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = accentColor ?: if (isActive) Color(0xFF06B6D4) else Color(0xFFEF4444),
                        shape = shape
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.img_device_rpi_3d_1796675965457),
                    contentDescription = contentDescription ?: "تصویر کنترلر رزبری پای",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        IllustrationType.DOOR_SENSOR -> {
            Matte3DCanvasFrame(size = size, border = accentColor ?: Color(0xFF263352), modifier = modifier) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    // Contact shadow
                    drawOval(
                        color = Color(0xFF060A14),
                        topLeft = Offset(w * 0.18f, h * 0.78f),
                        size = Size(w * 0.64f, h * 0.10f)
                    )
                    // Main sensor body (3D bevel)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                            start = Offset(w * 0.22f, h * 0.18f),
                            end = Offset(w * 0.56f, h * 0.78f)
                        ),
                        topLeft = Offset(w * 0.22f, h * 0.18f),
                        size = Size(w * 0.34f, h * 0.60f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                    )
                    // Status LED
                    val ledColor = accentColor ?: if (isActive) Color(0xFFEF4444) else Color(0xFF10B981)
                    drawCircle(
                        color = ledColor,
                        radius = w * 0.045f,
                        center = Offset(w * 0.39f, h * 0.34f)
                    )
                    // Magnetic reed bar (offset slightly when open/triggered)
                    val gap = if (isActive) w * 0.10f else w * 0.03f
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8)),
                            start = Offset(w * 0.56f + gap, h * 0.26f),
                            end = Offset(w * 0.76f + gap, h * 0.72f)
                        ),
                        topLeft = Offset(w * 0.56f + gap, h * 0.26f),
                        size = Size(w * 0.17f, h * 0.44f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                    )
                }
            }
        }
        IllustrationType.MOTION_DETECTOR -> {
            Matte3DCanvasFrame(size = size, border = accentColor ?: Color(0xFF263352), modifier = modifier) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val waveColor = accentColor ?: if (isActive) Color(0xFFF59E0B) else Color(0xFF06B6D4)
                    // Base housing
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))),
                        topLeft = Offset(w * 0.26f, h * 0.16f),
                        size = Size(w * 0.48f, h * 0.42f),
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                    )
                    // Fresnel PIR dome
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8)),
                            center = Offset(w * 0.46f, h * 0.34f),
                            radius = w * 0.22f
                        ),
                        radius = w * 0.15f,
                        center = Offset(w * 0.50f, h * 0.38f)
                    )
                    // Detection arcs
                    drawArc(
                        color = waveColor,
                        startAngle = 35f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.27f, h * 0.45f),
                        size = Size(w * 0.46f, h * 0.24f),
                        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = waveColor.copy(alpha = 0.65f),
                        startAngle = 30f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.52f),
                        size = Size(w * 0.68f, h * 0.32f),
                        style = Stroke(width = w * 0.04f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        IllustrationType.BATTERY -> {
            Matte3DCanvasFrame(size = size, border = accentColor ?: Color(0xFF10B981), modifier = modifier) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val fill = accentColor ?: Color(0xFF10B981)
                    // Top terminal cap
                    drawRoundRect(
                        color = Color(0xFF94A3B8),
                        topLeft = Offset(w * 0.38f, h * 0.14f),
                        size = Size(w * 0.24f, h * 0.09f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    // Matte cylinder housing
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF1E293B))
                        ),
                        topLeft = Offset(w * 0.25f, h * 0.22f),
                        size = Size(w * 0.50f, h * 0.62f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    // Charge core bar
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(fill, fill.copy(alpha = 0.72f))
                        ),
                        topLeft = Offset(w * 0.31f, h * 0.36f),
                        size = Size(w * 0.38f, h * 0.42f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                    )
                    // Lightning bolt emblem
                    val bolt = Path().apply {
                        moveTo(w * 0.53f, h * 0.41f)
                        lineTo(w * 0.42f, h * 0.57f)
                        lineTo(w * 0.50f, h * 0.57f)
                        lineTo(w * 0.47f, h * 0.72f)
                        lineTo(w * 0.58f, h * 0.55f)
                        lineTo(w * 0.50f, h * 0.55f)
                        close()
                    }
                    drawPath(bolt, color = Color(0xFF0B1120))
                }
            }
        }
        IllustrationType.ELECTRICITY -> {
            Matte3DCanvasFrame(size = size, border = accentColor ?: Color(0xFF3B82F6), modifier = modifier) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val boltPrimary = accentColor ?: Color(0xFFF59E0B)
                    // Ground disc
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
                        radius = w * 0.36f,
                        center = Offset(w * 0.50f, h * 0.50f)
                    )
                    // Shadow bolt
                    val shadowBolt = Path().apply {
                        moveTo(w * 0.56f, h * 0.20f)
                        lineTo(w * 0.32f, h * 0.54f)
                        lineTo(w * 0.49f, h * 0.54f)
                        lineTo(w * 0.44f, h * 0.84f)
                        lineTo(w * 0.70f, h * 0.48f)
                        lineTo(w * 0.53f, h * 0.48f)
                        close()
                    }
                    drawPath(shadowBolt, color = Color(0xFF060A14))
                    // 3D shaded bolt
                    val bolt = Path().apply {
                        moveTo(w * 0.54f, h * 0.17f)
                        lineTo(w * 0.30f, h * 0.51f)
                        lineTo(w * 0.47f, h * 0.51f)
                        lineTo(w * 0.42f, h * 0.81f)
                        lineTo(w * 0.68f, h * 0.45f)
                        lineTo(w * 0.51f, h * 0.45f)
                        close()
                    }
                    drawPath(
                        path = bolt,
                        brush = Brush.verticalGradient(listOf(Color.White, boltPrimary))
                    )
                }
            }
        }
        IllustrationType.TEMPERATURE_SENSOR -> {
            Matte3DCanvasFrame(size = size, border = accentColor ?: Color(0xFF06B6D4), modifier = modifier) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    // Matte tube
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF475569))),
                        topLeft = Offset(w * 0.40f, h * 0.16f),
                        size = Size(w * 0.20f, h * 0.48f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    // Bulb housing
                    drawCircle(
                        color = Color(0xFF94A3B8),
                        radius = w * 0.19f,
                        center = Offset(w * 0.50f, h * 0.68f)
                    )
                    // Mercury stem + bulb
                    val tint = accentColor ?: Color(0xFF06B6D4)
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.45f, h * 0.34f),
                        size = Size(w * 0.10f, h * 0.34f),
                        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                    )
                    drawCircle(
                        color = tint,
                        radius = w * 0.13f,
                        center = Offset(w * 0.50f, h * 0.68f)
                    )
                }
            }
        }
    }
}

@Composable
private fun Matte3DCanvasFrame(
    size: Dp,
    border: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(size * 0.26f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF131B2E))
            .border(1.dp, border, shape)
    ) {
        content()
    }
}
