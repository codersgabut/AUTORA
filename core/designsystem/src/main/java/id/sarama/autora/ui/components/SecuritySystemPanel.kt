package id.sarama.autora.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.theme.ChakraPetchFamily

// "Keamanan & Sistem": satu bar dan satu lembar untuk kokpit Motor maupun Mobil.
// Modul fitur hanya menentukan isi (sakelar mana, status apa), bukan tampilannya.

/** Penanda singkat di bar, mis. BENGKEL atau REMOTE OFF. */
@Immutable
data class SecurityPill(val label: String, val tint: Color)

private fun panelTitleInk(isDark: Boolean) = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
private fun panelSubInk(isDark: Boolean) = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

@Composable
fun SecuritySystemBar(
    isDark: Boolean,
    isGlassMode: Boolean,
    accent: Color,
    @DrawableRes iconRes: Int,
    hint: String,
    featureCount: Int,
    pills: List<SecurityPill>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    alertColor: Color? = null,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val haptic = LocalHapticFeedback.current
    val bgAlpha = if (isGlassMode) (if (isDark) 0.78f else 0.86f) else 1f
    val bgTop = (if (isDark) Color(0xFF0E1B2A) else Color(0xFFFFFFFF)).copy(alpha = bgAlpha)
    val bgBot = (if (isDark) Color(0xFF09131E) else Color(0xFFF3F7FB)).copy(alpha = bgAlpha)
    val tint = alertColor ?: accent
    val targetBorderColor = when {
        alertColor != null -> alertColor.copy(alpha = 0.90f)
        pills.isNotEmpty() -> pills.first().tint.copy(alpha = 0.70f)
        isDark -> Color(0xFF263B50)
        else -> Color(0xFFCBD5E1)
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(200),
        label = "security_bar_border"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.982f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "security_bar_press_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(width = if (pills.isNotEmpty()) 1.3.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = if (isDark) 0.16f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = "Keamanan & Sistem",
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "KEAMANAN & SISTEM",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = panelTitleInk(isDark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (pills.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pills.take(3).forEach { pill ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pill.tint.copy(alpha = if (isDark) 0.20f else 0.14f))
                                .border(0.8.dp, pill.tint.copy(alpha = 0.60f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = pill.label,
                                fontFamily = ChakraPetchFamily,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = pill.tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = hint,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    color = panelSubInk(isDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "$featureCount fitur",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1
            )
            Text(
                text = "›",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySystemSheet(
    title: String,
    subtitle: String,
    isDark: Boolean,
    offlineNotice: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (isDark) Color(0xFF0D1724) else Color(0xFFF8FAFC),
        contentColor = panelTitleInk(isDark),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontFamily = ChakraPetchFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = panelTitleInk(isDark)
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = panelSubInk(isDark)
                )
            }
            if (offlineNotice != null) {
                val noticeBg = if (isDark) Color(0x28F59E0B) else Color(0x1FD97706)
                val noticeBorder = if (isDark) Color(0x66F59E0B) else Color(0x66D97706)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(noticeBg)
                        .border(1.dp, noticeBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = offlineNotice,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = panelTitleInk(isDark)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

/**
 * Baris di lembar Keamanan & Sistem.
 * [pillLabel] mengganti tulisan Aktif/Nonaktif, [actionLabel] menandai tombol aksi sekali tekan,
 * dan [onClick] null berarti baris itu hanya menampilkan status.
 */
@Composable
fun SecurityToggleRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    isActive: Boolean,
    accent: Color,
    isDark: Boolean,
    enabled: Boolean = true,
    pillLabel: String? = null,
    actionLabel: String? = null,
    onClick: (() -> Unit)?
) {
    val haptic = LocalHapticFeedback.current
    val rowShape = RoundedCornerShape(14.dp)
    val mutedInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val effectiveActive = isActive && enabled
    val bg = when {
        effectiveActive -> accent.copy(alpha = if (isDark) 0.14f else 0.10f)
        isDark -> Color(0xFF142233)
        else -> Color(0xFFFFFFFF)
    }
    val border = when {
        effectiveActive -> accent.copy(alpha = 0.72f)
        isDark -> Color(0xFF23384E)
        else -> Color(0xFFE2E8F0)
    }
    val pillBg = when {
        !enabled -> if (isDark) Color(0xFF223244) else Color(0xFFE2E8F0)
        actionLabel != null -> accent.copy(alpha = if (isDark) 0.22f else 0.14f)
        isActive -> accent
        isDark -> Color(0xFF223244)
        else -> Color(0xFFE2E8F0)
    }
    val pillInk = when {
        !enabled -> mutedInk
        actionLabel != null -> accent
        isActive -> if (isDark) Color(0xFF07111A) else Color(0xFFFFFFFF)
        isDark -> Color(0xFFCBD5E1)
        else -> Color(0xFF475569)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .alpha(if (enabled) 1f else 0.56f)
            .clip(rowShape)
            .background(bg)
            .border(width = if (effectiveActive) 1.3.dp else 1.dp, color = border, shape = rowShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) accent.copy(alpha = if (isDark) 0.18f else 0.12f)
                    else mutedInk.copy(alpha = if (isDark) 0.16f else 0.12f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = when {
                    !enabled -> mutedInk
                    isActive -> accent
                    else -> panelTitleInk(isDark).copy(alpha = 0.78f)
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) panelTitleInk(isDark) else mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = panelSubInk(isDark),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(pillBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel ?: pillLabel ?: if (isActive) "Aktif" else "Nonaktif",
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pillInk,
                maxLines = 1
            )
        }
    }
}
