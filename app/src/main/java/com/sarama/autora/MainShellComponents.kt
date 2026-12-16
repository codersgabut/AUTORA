package com.sarama.autora

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.network.HapticHelper
import com.sarama.autora.ui.navigation.WifiMotorRoutes
import com.sarama.autora.ui.theme.StatusDanger
import com.sarama.autora.ui.theme.StatusDangerLight
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.StatusWarning
import com.sarama.autora.ui.theme.StatusWarningBright
import com.sarama.autora.ui.theme.StatusWarningContainerDark
import com.sarama.autora.ui.theme.StatusWarningContainerLight
import com.sarama.autora.ui.theme.StatusWarningLight
import com.sarama.autora.ui.theme.StatusWarningOnLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import com.sarama.autora.viewmodel.CommandFeedbackToast
import kotlinx.coroutines.launch

@Composable
internal fun OverlayPermissionDialog(
    isCarMode: Boolean = false,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val vehicleLabel = if (isCarMode) "Mobil" else "Motor"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Izin Kontrol Melayang",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = "Untuk menampilkan tombol cepat Hidup / Mati $vehicleLabel di atas aplikasi lain, izinkan opsi \"Tampilkan di atas aplikasi lain\" untuk Autora.",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_grant_overlay")
            ) {
                Text("Buka Setelan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Nanti")
            }
        }
    )
}

@Composable
internal fun AutoReconnectTopStatusBar(
    visible: Boolean,
    attempt: Int,
    isCarMode: Boolean = false,
    onRetryNow: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val bannerBg = if (isDark) StatusWarningContainerDark else StatusWarningContainerLight
    val bannerText = if (isDark) StatusWarningBright else StatusWarningOnLight
    val bannerAccent = if (isDark) StatusWarning else StatusWarningLight
    val vehicleNoun = if (isCarMode) "mobil" else "motor"

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Surface(
            color = bannerBg,
            contentColor = bannerText,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("banner_auto_reconnect_status")
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = bannerAccent
                    )
                    Text(
                        text = if (attempt > 0) {
                            "Menyambung ulang perangkat $vehicleNoun (#$attempt)..."
                        } else {
                            "Menyambung ulang perangkat $vehicleNoun..."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = bannerText,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetryNow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_global_reconnect_now")
                    ) {
                        Text(
                            text = "Coba",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = bannerAccent
                        )
                    }
                }
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = bannerAccent,
                    trackColor = bannerAccent.copy(alpha = 0.24f)
                )
            }
        }
    }
}

@Composable
internal fun CockpitFloatingNavBar(
    currentRoute: String,
    isModuleConnected: Boolean,
    isAutoReconnecting: Boolean,
    isSerialConfigured: Boolean,
    menuLayoutStyle: com.sarama.autora.data.MenuLayoutStyle = com.sarama.autora.data.MenuLayoutStyle.CLASSIC,
    isCarMode: Boolean = false,
    hasCustomBg: Boolean = false,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val destinations = remember(menuLayoutStyle, isCarMode) {
        com.sarama.autora.ui.navigation.destinationsForMenuLayout(menuLayoutStyle, isCarMode)
    }

    when (menuLayoutStyle) {
        com.sarama.autora.data.MenuLayoutStyle.CLASSIC -> {
            val navShape = if (hasCustomBg) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (hasCustomBg) {
                            Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = when {
                        hasCustomBg && isDark -> Color(0x7A09101A)
                        hasCustomBg -> Color(0xA6FFFFFF)
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = navShape,
                    border = if (hasCustomBg) {
                        androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.32f)
                        )
                    } else null,
                    tonalElevation = if (hasCustomBg) 0.dp else 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .testTag("floating_cockpit_nav_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (hasCustomBg) Modifier else Modifier.navigationBarsPadding())
                            .padding(horizontal = 8.dp, vertical = if (hasCustomBg) 5.dp else 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        val onItemClick = remember(onNavigate, dest.route, context) {
                            {
                                HapticHelper.vibrateTick(context, strong = false)
                                onNavigate(dest.route)
                            }
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        val pillColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            label = "nav_pill_${dest.route}"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                            label = "nav_icon_${dest.route}"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                            label = "nav_label_${dest.route}"
                        )
                        val iconScaleState = animateFloatAsState(
                            targetValue = if (selected) 1.04f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "nav_scale_${dest.route}"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    onClick = onItemClick
                                )
                                .padding(vertical = 2.dp)
                                .testTag(dest.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(24.dp)
                                    .clip(CircleShape)
                                    .background(pillColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        val s = iconScaleState.value * 0.88f
                                        scaleX = s
                                        scaleY = s
                                    }
                                ) {
                                    NavIconWithStatusDot(
                                        route = dest.route,
                                        icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = iconTint,
                                        isModuleConnected = isModuleConnected,
                                        isAutoReconnecting = isAutoReconnecting,
                                        isSerialConfigured = isSerialConfigured,
                                        isDark = isDark
                                    )
                                }
                            }
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp
                                ),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            }
        }

        com.sarama.autora.data.MenuLayoutStyle.MODERN_COMPACT -> {
            // Tampilan Baru #1: Kapsul Melayang 4 Tab dengan glass border halus
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = if (hasCustomBg) 4.dp else 8.dp)
                    .testTag("floating_cockpit_nav_bar"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = when {
                        hasCustomBg && isDark -> Color(0x7A09101A)
                        hasCustomBg -> Color(0xA6FFFFFF)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.94f else 0.96f)
                    },
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = if (hasCustomBg) 0.dp else 6.dp,
                    shadowElevation = if (hasCustomBg) 0.dp else 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .border(
                            width = 1.dp,
                            color = if (hasCustomBg) {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.32f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.35f)
                            },
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                label = "modern_pill_${dest.route}"
                            )
                            val tintColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(160, easing = FastOutSlowInEasing),
                                label = "modern_tint_${dest.route}"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(pillColor)
                                    .clickable {
                                        HapticHelper.vibrateTick(context, strong = false)
                                        onNavigate(dest.route)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag(dest.testTag),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                NavIconWithStatusDot(
                                    route = dest.route,
                                    icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = tintColor,
                                    isModuleConnected = isModuleConnected,
                                    isAutoReconnecting = isAutoReconnecting,
                                    isSerialConfigured = isSerialConfigured,
                                    isDark = isDark
                                )
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tintColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD -> {
            // Tampilan Baru #2: Sport HUD Instrumen Balap dengan garis indikator menyala
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("floating_cockpit_nav_bar"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = when {
                        hasCustomBg && isDark -> Color(0x7A09101A)
                        hasCustomBg -> Color(0xA6FFFFFF)
                        isDark -> Color(0xEE0D121B)
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
                    },
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = if (hasCustomBg) 0.dp else 4.dp,
                    shadowElevation = if (hasCustomBg) 0.dp else 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .border(
                            width = 1.2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.30f),
                            shape = RoundedCornerShape(18.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val accent = MaterialTheme.colorScheme.primary
                            val tintColor by animateColorAsState(
                                targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(160),
                                label = "sport_tint_${dest.route}"
                            )
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) accent.copy(alpha = 0.14f) else Color.Transparent,
                                animationSpec = tween(160),
                                label = "sport_bg_${dest.route}"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bgColor)
                                    .clickable {
                                        HapticHelper.vibrateTick(context, strong = false)
                                        onNavigate(dest.route)
                                    }
                                    .padding(top = 6.dp, bottom = 5.dp)
                                    .testTag(dest.testTag),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                NavIconWithStatusDot(
                                    route = dest.route,
                                    icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = tintColor,
                                    isModuleConnected = isModuleConnected,
                                    isAutoReconnecting = isAutoReconnecting,
                                    isSerialConfigured = isSerialConfigured,
                                    isDark = isDark
                                )
                                Text(
                                    text = dest.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.7.sp
                                    ),
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = tintColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 26.dp else 0.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) accent else Color.Transparent)
                                )
                            }
                        }
                    }
                }
            }
        }

        com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN -> {
            // Tampilan Baru #3: Minimalis Expandable Pill (tab aktif melebar dengan label, non-aktif ikon bersih)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("floating_cockpit_nav_bar"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = when {
                        hasCustomBg && isDark -> Color(0x7A09101A)
                        hasCustomBg -> Color(0xA6FFFFFF)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.94f else 0.97f)
                    },
                    shape = CircleShape,
                    tonalElevation = if (hasCustomBg) 0.dp else 6.dp,
                    shadowElevation = if (hasCustomBg) 0.dp else 6.dp,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .border(
                            width = 1.dp,
                            color = if (hasCustomBg) {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.32f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            },
                            shape = CircleShape
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                label = "zen_bg_${dest.route}"
                            )
                            val contentTint by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                label = "zen_tint_${dest.route}"
                            )

                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .clickable {
                                        HapticHelper.vibrateTick(context, strong = false)
                                        onNavigate(dest.route)
                                    }
                                    .padding(
                                        horizontal = if (selected) 14.dp else 10.dp,
                                        vertical = 10.dp
                                    )
                                    .testTag(dest.testTag),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NavIconWithStatusDot(
                                    route = dest.route,
                                    icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = contentTint,
                                    isModuleConnected = isModuleConnected,
                                    isAutoReconnecting = isAutoReconnecting,
                                    isSerialConfigured = isSerialConfigured,
                                    isDark = isDark
                                )
                                AnimatedVisibility(visible = selected) {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = contentTint,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CockpitTopNavBar(
    currentRoute: String,
    isModuleConnected: Boolean,
    isAutoReconnecting: Boolean,
    isSerialConfigured: Boolean,
    menuLayoutStyle: com.sarama.autora.data.MenuLayoutStyle = com.sarama.autora.data.MenuLayoutStyle.CLASSIC,
    isCarMode: Boolean = false,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = com.sarama.autora.ui.components.LocalHasCustomBackground.current
    val destinations = remember(menuLayoutStyle, isCarMode) {
        com.sarama.autora.ui.navigation.destinationsForMenuLayout(menuLayoutStyle, isCarMode)
    }
    val navSurfaceColor = when {
        hasCustomBg && isDark -> Color(0x7A09101A)
        hasCustomBg -> Color(0xA6FFFFFF)
        menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD ->
            if (isDark) Color(0xEE0D121B) else MaterialTheme.colorScheme.surfaceContainerHighest
        menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.MODERN_COMPACT ||
            menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN ->
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.94f else 0.96f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val barShape = if (menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD) {
        RoundedCornerShape(16.dp)
    } else {
        RoundedCornerShape(24.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("top_cockpit_nav_bar"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = navSurfaceColor,
            shape = barShape,
            tonalElevation = 3.dp,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .then(
                    if (menuLayoutStyle != com.sarama.autora.data.MenuLayoutStyle.CLASSIC) {
                        Modifier.border(
                            width = 1.dp,
                            color = if (menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
                            },
                            shape = barShape
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val onItemClick = remember(onNavigate, dest.route, context) {
                        {
                            HapticHelper.vibrateTick(context, strong = false)
                            onNavigate(dest.route)
                        }
                    }
                    val interactionSource = remember { MutableInteractionSource() }
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            if (menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        label = "top_nav_pill_${dest.route}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) {
                            when (menuLayoutStyle) {
                                com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN -> MaterialTheme.colorScheme.onPrimary
                                com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD,
                                com.sarama.autora.data.MenuLayoutStyle.MODERN_COMPACT -> MaterialTheme.colorScheme.primary
                                com.sarama.autora.data.MenuLayoutStyle.CLASSIC -> MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(160, easing = FastOutSlowInEasing),
                        label = "top_nav_icon_${dest.route}"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(160, easing = FastOutSlowInEasing),
                        label = "top_nav_label_${dest.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                onClick = onItemClick
                            )
                            .padding(vertical = 3.dp)
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(pillColor),
                            contentAlignment = Alignment.Center
                        ) {
                            NavIconWithStatusDot(
                                route = dest.route,
                                icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = iconTint,
                                isModuleConnected = isModuleConnected,
                                isAutoReconnecting = isAutoReconnecting,
                                isSerialConfigured = isSerialConfigured,
                                isDark = isDark
                            )
                        }
                        if (menuLayoutStyle != com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN || selected) {
                            Text(
                                text = if (menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD) {
                                    dest.label.uppercase()
                                } else {
                                    dest.label
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp
                                ),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CockpitSideNavRail(
    currentRoute: String,
    isModuleConnected: Boolean,
    isAutoReconnecting: Boolean,
    isSerialConfigured: Boolean,
    menuLayoutStyle: com.sarama.autora.data.MenuLayoutStyle = com.sarama.autora.data.MenuLayoutStyle.CLASSIC,
    isCarMode: Boolean = false,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = com.sarama.autora.ui.components.LocalHasCustomBackground.current
    val destinations = remember(menuLayoutStyle, isCarMode) {
        com.sarama.autora.ui.navigation.destinationsForMenuLayout(menuLayoutStyle, isCarMode)
    }
    Surface(
        color = when {
            hasCustomBg && isDark -> Color(0x7A09101A)
            hasCustomBg -> Color(0xA6FFFFFF)
            menuLayoutStyle == com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD && isDark -> Color(0xEE0D121B)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(24.dp),
        tonalElevation = if (hasCustomBg) 0.dp else 3.dp,
        modifier = Modifier
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
            .widthIn(min = 72.dp, max = 80.dp)
            .testTag("side_cockpit_nav_rail")
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets(0, 0, 0, 0)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationRailItem(
                    selected = selected,
                    onClick = {
                        HapticHelper.vibrateTick(context, strong = false)
                        onNavigate(dest.route)
                    },
                    alwaysShowLabel = menuLayoutStyle != com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN,
                    colors = NavigationRailItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        NavIconWithStatusDot(
                            route = dest.route,
                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            isModuleConnected = isModuleConnected,
                            isAutoReconnecting = isAutoReconnecting,
                            isSerialConfigured = isSerialConfigured,
                            isDark = isDark
                        )
                    },
                    label = {
                        Text(
                            text = dest.label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(dest.testTag)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun CommandFeedbackToastOverlay(
    feedback: CommandFeedbackToast?,
    onDismiss: () -> Unit,
    onScanIp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(feedback?.nonce) { Animatable(1f) }
    val dragOffsetY = remember(feedback?.nonce) { Animatable(0f) }
    var isDragging by remember(feedback?.nonce) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 44.dp.toPx() }
    val maxUpDragPx = with(density) { 120.dp.toPx() }
    val maxDownDragPx = with(density) { 18.dp.toPx() }
    val alphaFadeRangePx = with(density) { 140.dp.toPx() }

    LaunchedEffect(feedback?.nonce, isDragging) {
        if (feedback != null && !isDragging) {
            val durationMs = if (feedback.isError) 3800 else 2400
            val remainingMs = (durationMs * progress.value).toInt().coerceAtLeast(1)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            if (progress.value <= 0f) {
                onDismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = feedback != null,
        enter = slideInVertically(
            initialOffsetY = { fullHeight -> -(fullHeight + 36) },
            animationSpec = tween(190, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(160)) + expandVertically(expandFrom = Alignment.Top),
        exit = slideOutVertically(
            targetOffsetY = { fullHeight -> -(fullHeight + 36) },
            animationSpec = tween(170, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(150)) + shrinkVertically(shrinkTowards = Alignment.Top),
        modifier = modifier
    ) {
        val current = feedback ?: return@AnimatedVisibility
        val isDark = isCockpitDarkTheme()
        val accent = if (current.isError) {
            if (isDark) StatusDanger else StatusDangerLight
        } else {
            if (isDark) StatusOnline else StatusOnlineLight
        }
        val containerColor = if (current.isError) {
            if (isDark) Color(0xF02B1117) else Color(0xFFFDF2F4)
        } else {
            if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLowest
        }
        val contentColor = if (current.isError) {
            if (isDark) Color(0xFFFFD9DF) else Color(0xFF7F1D1D)
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val shape = RoundedCornerShape(22.dp)
        Surface(
            shape = shape,
            color = containerColor,
            tonalElevation = if (isDark) 8.dp else 4.dp,
            shadowElevation = 10.dp,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = accent.copy(alpha = if (isDark) 0.50f else 0.35f)
            ),
            modifier = Modifier
                .widthIn(min = 196.dp, max = 380.dp)
                .semantics {
                    liveRegion = if (current.isError) {
                        LiveRegionMode.Assertive
                    } else {
                        LiveRegionMode.Polite
                    }
                }
                .graphicsLayer {
                    val currentOffset = dragOffsetY.value
                    translationY = currentOffset.coerceAtMost(maxDownDragPx)
                    alpha = (1f + (currentOffset / alphaFadeRangePx)).coerceIn(0.45f, 1f)
                }
                .clip(shape)
                .pointerInput(current.nonce) {
                    detectVerticalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            if (dragOffsetY.value < -dismissThresholdPx) {
                                onDismiss()
                            } else {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            scope.launch {
                                val next = (dragOffsetY.value + dragAmount)
                                    .coerceIn(-maxUpDragPx, maxDownDragPx)
                                dragOffsetY.snapTo(next)
                            }
                        }
                    )
                }
                .clickable(onClick = onDismiss)
                .testTag("toast_command_feedback")
        ) {
            Column(
                modifier = Modifier.widthIn(min = 196.dp, max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (current.isError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 17.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (current.showScanAction) {
                        Surface(
                            onClick = onScanIp,
                            color = accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("btn_toast_scan_ip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = stringResource(R.string.toast_command_action_connect_desc),
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.toast_command_action_connect),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(accent.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(accent)
                    )
                }
            }
        }
    }
}

@Composable
internal fun NavIconWithStatusDot(
    route: String,
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isModuleConnected: Boolean,
    isAutoReconnecting: Boolean,
    isSerialConfigured: Boolean,
    isDark: Boolean = isCockpitDarkTheme()
) {
    val dotColor: Color? = when (route) {
        WifiMotorRoutes.ROUTE_NETWORK -> when {
            isAutoReconnecting -> if (isDark) StatusWarning else StatusWarningLight
            isModuleConnected -> if (isDark) StatusOnline else StatusOnlineLight
            else -> if (isDark) StatusDanger else StatusDangerLight
        }
        WifiMotorRoutes.ROUTE_SETTINGS -> if (!isSerialConfigured) {
            if (isDark) StatusWarning else StatusWarningLight
        } else {
            null
        }
        else -> null
    }
    val shouldPulse = route == WifiMotorRoutes.ROUTE_NETWORK && isAutoReconnecting
    val pulseAlphaState = if (shouldPulse) {
        val transition = rememberInfiniteTransition(label = "nav_dot_pulse")
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "nav_dot_alpha"
        )
    } else {
        null
    }

    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-2).dp)
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlphaState?.value ?: 1f }
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            )
        }
    }
}
