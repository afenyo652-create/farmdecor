package com.farmdecor.app
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun vec(name: String, path: String) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()

private val IcRecords = vec("records", "M14,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z")
private val IcCloud = vec("weather", "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96z")
private val IcBook = vec("learn", "M21,5c-1.11,-0.35 -2.33,-0.5 -3.5,-0.5 -1.95,0 -4.05,0.4 -5.5,1.5 -1.45,-1.1 -3.55,-1.5 -5.5,-1.5S2.45,4.9 1,6v14.65c0,0.25 0.25,0.5 0.5,0.5 0.1,0 0.15,-0.05 0.25,-0.05C3.1,20.45 5.05,20 6.5,20c1.95,0 4.05,0.4 5.5,1.5 1.35,-0.85 3.8,-1.5 5.5,-1.5 1.65,0 3.35,0.3 4.75,1.05 0.1,0.05 0.15,0.05 0.25,0.05 0.25,0 0.5,-0.25 0.5,-0.5V6c-0.6,-0.45 -1.25,-0.75 -2,-1zM21,18.5c-1.1,-0.35 -2.3,-0.5 -3.5,-0.5 -1.7,0 -4.15,0.65 -5.5,1.5V8c1.35,-0.85 3.8,-1.5 5.5,-1.5 1.2,0 2.4,0.15 3.5,0.5v11.5z")
private val IcManage = vec("manage", "M12,2a2,2 0,0 1,2 2v1.1a7,7 0,0 1,1.7 1l.8-.8a2,2 0,0 1,2.8 2.8l-.8.8a7,7 0,0 1,1 1.7H20a2,2 0 0 1,0 4h-1.1a7,7 0 0 1,-1 1.7l.8.8a2,2 0 0 1,-2.8 2.8l-.8-.8a7,7 0 0 1,-1.7 1V20a2,2 0 0 1,-4 0v-1.1a7,7 0 0 1,-1.7 -1l-.8.8a2,2 0 0 1,-2.8 -2.8l.8-.8a7,7 0 0 1,-1 -1.7H4a2,2 0 0 1,0 -4h1.1a7,7 0 0 1,1 -1.7l-.8-.8a2,2 0 0 1,2.8 -2.8l.8.8a7,7 0 0 1,1.7 -1V4a2,2 0 0 1,2 -2zM12,9a3,3 0 1,0,0 6a3,3 0 0,0 0 -6z")

private val IcToday = vec("today", "M19,3h-1L18,1h-2v2L8,3L8,1L6,1v2L5,3c-1.11,0 -1.99,0.9 -1.99,2L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2L21,5c0,-1.1 -0.9,-2 -2,-2zM19,19L5,19L5,8h14v11zM7,10h5v5L7,15z")

enum class Dest(val labelRes: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, IcToday), MY_FARM(R.string.tab_my_farm, Icons.Filled.Home), MANAGE(R.string.tab_manage, IcManage),
    WEATHER(R.string.tab_weather, IcCloud), GUIDE(R.string.tab_learn, IcBook) }

/** Standard phone bottom navigation: icon + label, green pill behind the active tab, thin divider on top. Never more than five tabs. */
@Composable fun FarmBottomBar(items: List<Dest>, selected: Dest, onSelect: (Dest) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            items.forEach { d ->
                NavigationBarItem(selected = selected == d, onClick = { onSelect(d) }, alwaysShowLabel = true,
                    icon = { Icon(d.icon, stringResource(d.labelRes)) },
                    label = { Text(stringResource(d.labelRes), fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant))
            }
        }
    }
}
