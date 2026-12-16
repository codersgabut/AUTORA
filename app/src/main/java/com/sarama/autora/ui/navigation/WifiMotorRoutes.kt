package com.sarama.autora.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.ui.graphics.vector.ImageVector
import com.sarama.autora.ui.components.SaramaCarFilledIcon
import com.sarama.autora.ui.components.SaramaCarOutlinedIcon

object WifiMotorRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_MOTORS = "pilih_motor"
    const val ROUTE_NETWORK = "ip_scan"
    const val ROUTE_SETTINGS = "setingan"
    const val ROUTE_PASSWORD = "setting_password"
    const val ROUTE_SERIAL = "serial"
    const val ROUTE_GUIDE_ABOUT = "guide_about"
}

data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val topLevelDestinations = listOf(
    TopLevelDestination(
        route = WifiMotorRoutes.ROUTE_DASHBOARD,
        label = "Kokpit",
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_dashboard"
    ),
    TopLevelDestination(
        route = WifiMotorRoutes.ROUTE_MOTORS,
        label = "Motor",
        selectedIcon = Icons.Filled.TwoWheeler,
        unselectedIcon = Icons.Outlined.TwoWheeler,
        testTag = "nav_motors"
    ),
    TopLevelDestination(
        route = WifiMotorRoutes.ROUTE_NETWORK,
        label = "Jaringan",
        selectedIcon = Icons.Filled.Router,
        unselectedIcon = Icons.Outlined.Router,
        testTag = "nav_network"
    ),
    TopLevelDestination(
        route = WifiMotorRoutes.ROUTE_SETTINGS,
        label = "Setelan",
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_settings"
    ),
    TopLevelDestination(
        route = WifiMotorRoutes.ROUTE_GUIDE_ABOUT,
        label = "Panduan",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_guide"
    )
)

val compactTopLevelDestinations = topLevelDestinations.filter {
    it.route != WifiMotorRoutes.ROUTE_GUIDE_ABOUT
}

fun destinationsForMenuLayout(
    style: com.sarama.autora.data.MenuLayoutStyle,
    isCarMode: Boolean = false
): List<TopLevelDestination> {
    val base = if (style.usesCompactFourTabs) compactTopLevelDestinations else topLevelDestinations
    if (!isCarMode) return base
    return base.map { dest ->
        if (dest.route == WifiMotorRoutes.ROUTE_MOTORS) {
            dest.copy(
                label = "Mobil",
                selectedIcon = SaramaCarFilledIcon,
                unselectedIcon = SaramaCarOutlinedIcon
            )
        } else {
            dest
        }
    }
}
