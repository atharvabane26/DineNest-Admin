package com.dinenest.admin.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.dinenest.admin.model.Facility
import com.dinenest.admin.model.FoodMall

// What the admin is editing right now. item = null means "adding a new one".
private sealed interface Editor {
    data class ForMall(val item: FoodMall?) : Editor
    data class ForFacility(val item: Facility?) : Editor
}

@Composable
fun AdminMainScreen(
    onLogout: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf<Editor?>(null) }

    val current = editor
    if (current != null) {
        BackHandler { editor = null }
        when (current) {
            is Editor.ForMall -> MallFormScreen(
                mall = current.item,
                onBack = { editor = null }
            )
            is Editor.ForFacility -> FacilityFormScreen(
                item = current.item,
                onBack = { editor = null }
            )
        }
        return
    }

    val titles = listOf("Home", "Restrooms", "Profile")
    val icons = listOf(Icons.Filled.Home, Icons.Filled.Place, Icons.Filled.Person)

    Scaffold(
        bottomBar = {
            NavigationBar {
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            when (tab) {
                0 -> MallsScreen(
                    onAdd = { editor = Editor.ForMall(null) },
                    onEdit = { editor = Editor.ForMall(it) }
                )
                1 -> FacilitiesAdminScreen(
                    onAdd = { editor = Editor.ForFacility(null) },
                    onEdit = { editor = Editor.ForFacility(it) },
                    onEditHotel = { editor = Editor.ForMall(it) }
                )
                else -> AdminProfileScreen(
                    darkMode = darkMode,
                    onDarkModeChange = onDarkModeChange,
                    onLogout = onLogout
                )
            }
        }
    }
}
