package com.dinenest.admin.ui.theme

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dinenest.admin.model.Facility
import com.dinenest.admin.model.FoodMall
import com.google.firebase.firestore.FirebaseFirestore

private enum class AdminFacilityFilter(val label: String) {
    BOTH("All"),
    RESTROOM("Restroom"),
    HOTEL("Restroom + Hotel")
}

// Admin view of the restroom listings, including hotels that offer rest rooms.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilitiesAdminScreen(
    onAdd: () -> Unit,
    onEdit: (Facility) -> Unit,
    onEditHotel: (FoodMall) -> Unit
) {
    val focusManager = LocalFocusManager.current

    var all by remember { mutableStateOf<List<Facility>>(emptyList()) }
    var hotels by remember { mutableStateOf<List<FoodMall>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingHotels by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AdminFacilityFilter.BOTH) }

    DisposableEffect(Unit) {
        val db = FirebaseFirestore.getInstance()
        val registration = db
            .collection("facilities")
            .addSnapshotListener { snapshot, e ->
                loading = false
                if (e != null) {
                    error = e.message ?: "Something went wrong"
                    return@addSnapshotListener
                }
                error = ""
                all = snapshot?.toObjects(Facility::class.java) ?: emptyList()
            }
        val hotelRegistration = db.collection("foodMalls")
            .addSnapshotListener { snapshot, e ->
                loadingHotels = false
                if (e != null) {
                    error = e.message ?: "Something went wrong"
                    return@addSnapshotListener
                }
                hotels = snapshot?.toObjects(FoodMall::class.java) ?: emptyList()
            }
        onDispose {
            registration.remove()
            hotelRegistration.remove()
        }
    }

    val text = query.trim()
    val visible = all.filter { facility ->
        facility.type == "restroom" &&
                (text.isEmpty() ||
                        facility.name.contains(text, ignoreCase = true) ||
                        facility.address.contains(text, ignoreCase = true) ||
                        facility.details.contains(text, ignoreCase = true))
    }
    val visibleHotels = if (filter == AdminFacilityFilter.HOTEL || filter == AdminFacilityFilter.BOTH) {
        hotels.filter { hotel ->
            hotel.hasRestRooms && (text.isEmpty() ||
                    hotel.name.contains(text, ignoreCase = true) ||
                    hotel.address.contains(text, ignoreCase = true))
        }
    } else emptyList()
    val visibleFacilities = if (filter == AdminFacilityFilter.HOTEL) emptyList() else visible
    val total = visibleFacilities.size + visibleHotels.size

    val heading = when (filter) {
        AdminFacilityFilter.BOTH -> "All stops ($total)"
        AdminFacilityFilter.RESTROOM -> "Restroom (${visibleFacilities.size})"
        AdminFacilityFilter.HOTEL -> "Restroom + Hotel (${visibleHotels.size})"
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Restrooms and Hotels", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add rest room") }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search rest rooms and hotels") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminFacilityFilter.values().forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading || loadingHotels -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    error.isNotEmpty() -> Text(error, Modifier.padding(16.dp))
                    else -> LazyColumn(
                        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                heading,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        if (total == 0) {
                            item {
                                Text(
                                    "Nothing found",
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            items(visibleFacilities, key = { "facility_${it.id}" }) { facility ->
                                FacilityCard(
                                    item = facility,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .clickable { onEdit(facility) }
                                )
                            }
                            items(visibleHotels, key = { "hotel_${it.id}" }) { hotel ->
                                MallCard(mall = hotel, onClick = { onEditHotel(hotel) })
                            }
                        }
                    }
                }
            }
        }
    }
}
