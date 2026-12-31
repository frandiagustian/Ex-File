package com.exfile.explorer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.exfile.explorer.model.ProviderType

/**
 * Renders each Cloud / NAS / LAN provider's own recognizable brand icon.
 */
@Composable
fun ProviderBrandIcon(
    type: ProviderType?,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        when (type) {
            ProviderType.GOOGLE_DRIVE -> {
                // Google Drive 3-ribbon triangle
                val top = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.14f)
                    lineTo(w * 0.90f, h * 0.60f)
                    lineTo(w * 0.64f, h * 0.60f)
                    close()
                }
                drawPath(top, Color(0xFFFFC107)) // Yellow

                val left = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.50f, h * 0.38f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.10f, h * 0.60f)
                    close()
                }
                drawPath(left, Color(0xFF0F9D58)) // Green

                val bottom = Path().apply {
                    moveTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.60f)
                    lineTo(w * 0.90f, h * 0.60f)
                    lineTo(w * 0.76f, h * 0.84f)
                    close()
                }
                drawPath(bottom, Color(0xFF4285F4)) // Blue
            }

            ProviderType.DROPBOX -> {
                val c = Color(0xFF0061FF)
                fun diamond(cx: Float, cy: Float) {
                    val p = Path().apply {
                        moveTo(cx, cy - h * 0.16f)
                        lineTo(cx + w * 0.22f, cy)
                        lineTo(cx, cy + h * 0.16f)
                        lineTo(cx - w * 0.22f, cy)
                        close()
                    }
                    drawPath(p, c)
                }
                diamond(w * 0.28f, h * 0.26f)
                diamond(w * 0.72f, h * 0.26f)
                diamond(w * 0.28f, h * 0.58f)
                diamond(w * 0.72f, h * 0.58f)
                diamond(w * 0.50f, h * 0.76f)
            }

            ProviderType.ONEDRIVE -> {
                drawCircle(Color(0xFF0364B8), radius = w * 0.24f, center = Offset(w * 0.40f, h * 0.48f))
                drawCircle(Color(0xFF0078D4), radius = w * 0.22f, center = Offset(w * 0.66f, h * 0.52f))
                drawRoundRect(
                    color = Color(0xFF28A8EA),
                    topLeft = Offset(w * 0.16f, h * 0.48f),
                    size = Size(w * 0.68f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                )
            }

            ProviderType.MEGA -> {
                drawCircle(Color(0xFFD9272E), radius = w * 0.44f, center = Offset(w * 0.5f, h * 0.5f))
                val m = Path().apply {
                    moveTo(w * 0.28f, h * 0.68f)
                    lineTo(w * 0.28f, h * 0.34f)
                    lineTo(w * 0.50f, h * 0.54f)
                    lineTo(w * 0.72f, h * 0.34f)
                    lineTo(w * 0.72f, h * 0.68f)
                }
                drawPath(m, Color.White, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
            }

            ProviderType.TERABOX -> {
                // TeraBox blue rounded badge with stylized white T-cloud
                drawRoundRect(
                    color = Color(0xFF006EFF),
                    topLeft = Offset(w * 0.08f, h * 0.08f),
                    size = Size(w * 0.84f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.28f, h * 0.34f),
                    end = Offset(w * 0.72f, h * 0.34f),
                    strokeWidth = w * 0.11f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF5CE1E6),
                    start = Offset(w * 0.50f, h * 0.34f),
                    end = Offset(w * 0.50f, h * 0.72f),
                    strokeWidth = w * 0.11f,
                    cap = StrokeCap.Round
                )
            }

            ProviderType.ICLOUD -> {
                // Apple iCloud soft-blue cloud emblem
                drawCircle(Color(0xFF5AC8FA), radius = w * 0.22f, center = Offset(w * 0.44f, h * 0.44f))
                drawCircle(Color(0xFF007AFF), radius = w * 0.18f, center = Offset(w * 0.66f, h * 0.52f))
                drawCircle(Color(0xFF34AADC), radius = w * 0.17f, center = Offset(w * 0.28f, h * 0.56f))
                drawRoundRect(
                    color = Color(0xFF007AFF),
                    topLeft = Offset(w * 0.18f, h * 0.52f),
                    size = Size(w * 0.64f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
            }

            ProviderType.SYNOLOGY_DRIVE -> {
                // Synology Drive: Blue-teal circular sync emblem + drive icon
                drawRoundRect(
                    color = Color(0xFF0077C8),
                    topLeft = Offset(w * 0.08f, h * 0.14f),
                    size = Size(w * 0.84f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.20f, w * 0.20f)
                )
                drawArc(
                    color = Color.White,
                    startAngle = -35f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(w * 0.26f, h * 0.28f),
                    size = Size(w * 0.48f, h * 0.44f),
                    style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
                )
                drawCircle(Color(0xFF4DD0E1), radius = w * 0.09f, center = Offset(w * 0.50f, h * 0.50f))
            }

            ProviderType.SYNOLOGY_DSM -> {
                // Synology NAS tower
                drawRoundRect(
                    color = Color(0xFF0288D1),
                    topLeft = Offset(w * 0.18f, h * 0.12f),
                    size = Size(w * 0.64f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                drawLine(Color.White, Offset(w * 0.32f, h * 0.34f), Offset(w * 0.68f, h * 0.34f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.32f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawCircle(Color(0xFF69F0AE), radius = w * 0.06f, center = Offset(w * 0.62f, h * 0.70f))
            }

            ProviderType.OPENMEDIAVAULT -> {
                // OpenMediaVault blue-cyan NAS box
                drawRoundRect(
                    color = Color(0xFF5DACDF),
                    topLeft = Offset(w * 0.12f, h * 0.18f),
                    size = Size(w * 0.76f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawCircle(Color.White, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = w * 0.07f))
                drawCircle(Color(0xFF0F172A), radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.50f))
            }

            ProviderType.SSH -> {
                // PuTTY-style dark terminal >_
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(w * 0.12f, h * 0.16f),
                    size = Size(w * 0.76f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawLine(Color(0xFF4ADE80), Offset(w * 0.28f, h * 0.38f), Offset(w * 0.44f, h * 0.50f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color(0xFF4ADE80), Offset(w * 0.44f, h * 0.50f), Offset(w * 0.28f, h * 0.62f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color(0xFF38BDF8), Offset(w * 0.52f, h * 0.62f), Offset(w * 0.72f, h * 0.62f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }

            ProviderType.NEXTCLOUD -> {
                val c = Color(0xFF0082C9)
                drawCircle(c, radius = w * 0.16f, center = Offset(w * 0.22f, h * 0.50f), style = Stroke(width = w * 0.08f))
                drawCircle(c, radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = w * 0.08f))
                drawCircle(c, radius = w * 0.16f, center = Offset(w * 0.78f, h * 0.50f), style = Stroke(width = w * 0.08f))
            }

            ProviderType.OWNCLOUD -> {
                val c = Color(0xFF1D2D44)
                drawCircle(c, radius = w * 0.18f, center = Offset(w * 0.34f, h * 0.52f))
                drawCircle(c, radius = w * 0.22f, center = Offset(w * 0.52f, h * 0.44f))
                drawCircle(c, radius = w * 0.16f, center = Offset(w * 0.68f, h * 0.56f))
                drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.52f, h * 0.44f), style = Stroke(width = w * 0.04f))
            }

            ProviderType.WEBDAV -> {
                val c = Color(0xFF26A69A)
                drawCircle(c, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = w * 0.08f))
                drawLine(c, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.88f, h * 0.50f), strokeWidth = w * 0.06f)
                drawLine(c, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.88f), strokeWidth = w * 0.06f)
            }

            ProviderType.SMB -> {
                // LAN / Shared folder
                drawRoundRect(
                    color = Color(0xFFFFA726),
                    topLeft = Offset(w * 0.12f, h * 0.22f),
                    size = Size(w * 0.76f, h * 0.54f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                drawLine(Color.White, Offset(w * 0.24f, h * 0.84f), Offset(w * 0.76f, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }

            ProviderType.SFTP -> {
                drawRoundRect(
                    color = Color(0xFF7E57C2),
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawLine(Color.White, Offset(w * 0.28f, h * 0.42f), Offset(w * 0.46f, h * 0.56f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.46f, h * 0.56f), Offset(w * 0.28f, h * 0.68f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.54f, h * 0.68f), Offset(w * 0.72f, h * 0.68f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }

            ProviderType.FTP, ProviderType.FTPS -> {
                val c = if (type == ProviderType.FTPS) Color(0xFFEF5350) else Color(0xFFFF7043)
                drawRoundRect(
                    color = c,
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawLine(Color.White, Offset(w * 0.30f, h * 0.42f), Offset(w * 0.70f, h * 0.42f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.30f, h * 0.60f), Offset(w * 0.58f, h * 0.60f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }

            null -> {
                drawCircle(Color(0xFF26A69A), radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}
