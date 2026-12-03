package com.dinenest.admin.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment as LayoutAlignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dinenest.admin.data.MenuRepository
import com.dinenest.admin.model.MenuItem

private fun menuPrice(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

// The admin adds, edits and deletes the food items and prices of one hotel.
// Veg / Non-veg sections follow what the hotel serves (the switches on the food mall form).
@Composable
fun MenuScreen(
    mallId: String,
    mallName: String,
    servesVeg: Boolean,
    servesNonVeg: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var items by remember { mutableStateOf<List<MenuItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf("") }

    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MenuItem?>(null) }
    var deleting by remember { mutableStateOf<MenuItem?>(null) }

    // An old hotel with neither switch on can have both kinds of items.
    val neither = !servesVeg && !servesNonVeg
    val vegAllowed = servesVeg || neither
    val nonVegAllowed = servesNonVeg || neither

    DisposableEffect(mallId) {
        val registration = MenuRepository.listen(mallId) { list, err ->
            loading = false
            if (err != null) {
                error = err
            } else {
                error = ""
                items = list ?: emptyList()
            }
        }
        onDispose { registration.remove() }
    }

    val vegItems = items.filter { it.type == MenuRepository.VEG }
        .sortedBy { it.name.lowercase() }
    val nonVegItems = items.filter { it.type == MenuRepository.NON_VEG }
        .sortedBy { it.name.lowercase() }

    FormScaffold(title = "Food menu", onBack = onBack) {
        Text(mallName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Add the food items and prices that users will see.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                editing = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add food item")
        }

        if (loading) {
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        }
        ErrorText(error)
        ErrorText(actionError)

        if (vegAllowed || vegItems.isNotEmpty()) {
            MenuSection(
                title = "Veg",
                list = vegItems,
                onEdit = {
                    editing = it
                    showForm = true
                },
                onDelete = { deleting = it }
            )
        }
        if (nonVegAllowed || nonVegItems.isNotEmpty()) {
            MenuSection(
                title = "Non-veg",
                list = nonVegItems,
                onEdit = {
                    editing = it
                    showForm = true
                },
                onDelete = { deleting = it }
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showForm) {
        MenuItemDialog(
            mallId = mallId,
            initial = editing,
            vegAllowed = vegAllowed,
            nonVegAllowed = nonVegAllowed,
            onDismiss = {
                showForm = false
                editing = null
            }
        )
    }

    val toDelete = deleting
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete food item?") },
            text = { Text("\"${toDelete.name}\" will be removed from the menu.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    actionError = ""
                    MenuRepository.delete(mallId, toDelete.id) { err ->
                        if (err != null) actionError = err
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MenuSection(
    title: String,
    list: List<MenuItem>,
    onEdit: (MenuItem) -> Unit,
    onDelete: (MenuItem) -> Unit
) {
    SectionLabel("$title (${list.size})")
    if (list.isEmpty()) {
        Text("No items yet.", style = MaterialTheme.typography.bodyMedium)
    }
    list.forEach { item ->
        MenuItemRow(item, onEdit = { onEdit(item) }, onDelete = { onDelete(item) })
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MenuItemRow(item: MenuItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!item.available) {
                        Text(
                            "Unavailable",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(
                    "₹${menuPrice(item.price)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// The small form for adding or editing one food item.
@Composable
private fun MenuItemDialog(
    mallId: String,
    initial: MenuItem?,
    vegAllowed: Boolean,
    nonVegAllowed: Boolean,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var priceText by remember {
        mutableStateOf(
            if (initial != null) menuPrice(initial.price) else ""
        )
    }
    var type by remember {
        mutableStateOf(
            initial?.type ?: if (vegAllowed) MenuRepository.VEG else MenuRepository.NON_VEG
        )
    }
    var available by remember { mutableStateOf(initial?.available ?: true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val editing = initial != null

    fun save() {
        val price = priceText.trim().toDoubleOrNull()
        if (name.trim().length < 2) {
            error = "Enter the food item name."
            return
        }
        if (price == null || price <= 0.0) {
            error = "Enter a price in rupees."
            return
        }
        error = ""
        saving = true
        MenuRepository.save(
            mallId = mallId,
            itemId = initial?.id,
            name = name,
            price = price,
            type = type,
            available = available
        ) { err ->
            saving = false
            if (err == null) onDismiss() else error = err
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (editing) "Edit food item" else "Add food item") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Food item name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price in ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (vegAllowed && nonVegAllowed) {
                    Spacer(Modifier.height(12.dp))
                    ChipRow(
                        options = listOf("Veg", "Non-veg"),
                        isSelected = { (it == "Veg") == (type == MenuRepository.VEG) },
                        onClick = {
                            type = if (it == "Veg") MenuRepository.VEG else MenuRepository.NON_VEG
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow("Available", available) { available = it }
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = { save() }, enabled = !saving) {
                if (saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (editing) "Save" else "Add")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        }
    )
}