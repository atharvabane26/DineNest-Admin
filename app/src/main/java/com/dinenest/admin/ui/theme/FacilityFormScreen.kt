package com.dinenest.admin.ui.theme

import android.util.Patterns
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dinenest.admin.data.AdminRepository
import com.dinenest.admin.data.HotelRepository
import com.dinenest.admin.data.ManagerLogin
import com.dinenest.admin.data.RestroomRepository
import com.dinenest.admin.model.Facility

private val CONNECTORS = listOf("Type 2", "CCS2", "CHAdeMO", "Bharat AC-001")
private val EV_UNITS = listOf("per kWh", "per hour")
private const val SEP = " • "

private fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

// Add or edit a stand-alone rest room.
// Rest room: same form as the hotel (name, address, map location, rating and the manager's
// login). The manager sets the price, availability and the rest from their own screens.
@Composable
fun FacilityFormScreen(item: Facility?, onBack: () -> Unit) {
    val editing = item != null
    val context = LocalContext.current

    val parts = remember {
        (item?.details ?: "").split(SEP).map { it.trim() }.filter { it.isNotEmpty() }
    }
    val oldPower = remember {
        Regex("""(\d+(?:\.\d+)?)\s*kW""", RegexOption.IGNORE_CASE)
            .find(item?.details ?: "")?.groupValues?.get(1) ?: ""
    }

    var type by remember { mutableStateOf(item?.type ?: "restroom") }
    val isEv = type == "ev"

    var name by remember { mutableStateOf(item?.name ?: "") }
    var address by remember { mutableStateOf(item?.address ?: "") }

    // 0.0 means "not set", so an old listing without a location starts empty
    var latitude by remember { mutableStateOf(item?.latitude?.takeIf { it != 0.0 }) }
    var longitude by remember { mutableStateOf(item?.longitude?.takeIf { it != 0.0 }) }
    var picking by remember { mutableStateOf(false) }

    // Rest room only
    var ratingText by remember {
        mutableStateOf(if (item != null && item.type == "restroom") item.rating.toString() else "")
    }
    var login by remember { mutableStateOf<ManagerLogin?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // EV only
    var priceText by remember { mutableStateOf(if (item != null) fmt(item.price) else "") }
    var unit by remember {
        mutableStateOf(item?.priceUnit?.takeIf { it.isNotBlank() } ?: EV_UNITS[0])
    }
    var capacityText by remember { mutableStateOf(if (item != null) item.capacity.toString() else "") }
    var available by remember { mutableStateOf(item?.available ?: true) }
    var connector by remember {
        mutableStateOf(if (item?.type == "ev" && parts.isNotEmpty()) parts[0] else CONNECTORS[0])
    }
    var powerText by remember { mutableStateOf(oldPower) }

    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    // Load the manager login of an existing rest room
    DisposableEffect(item?.id) {
        val registration = if (item != null && item.type == "restroom") {
            HotelRepository.listenLogin(item.id) { value -> login = value }
        } else null
        onDispose { registration?.remove() }
    }

    fun save() {
        val lat = latitude
        val lng = longitude

        if (name.trim().length < 2) {
            error = "Enter a name."
            return
        }
        if (address.isBlank()) {
            error = "Enter the address (for example: Talegaon, Pune)."
            return
        }
        if (lat == null || lng == null) {
            error = "Pick the location on the map."
            return
        }

        if (!isEv) {
            val rating = ratingText.trim().toDoubleOrNull()
            val email = loginEmail.trim()
            // A new rest room must get a login. An old one without a login can get it, optional.
            val creatingLogin =
                login == null && (!editing || email.isNotEmpty() || loginPassword.isNotEmpty())

            if (rating == null || rating < 0.0 || rating > 5.0) {
                error = "Rating must be a number between 0 and 5."
                return
            }
            if (creatingLogin) {
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    error = "Enter a valid email for the rest room login."
                    return
                }
                if (loginPassword.length < 6) {
                    error = "The password needs at least 6 characters."
                    return
                }
            }
            error = ""
            saving = true
            RestroomRepository.saveRestroom(
                context = context,
                id = item?.id,
                name = name,
                address = address,
                latitude = lat,
                longitude = lng,
                rating = Math.round(rating * 10) / 10.0,
                loginEmail = if (creatingLogin) email else null,
                loginPassword = if (creatingLogin) loginPassword else null
            ) { err ->
                saving = false
                if (err == null) onBack() else error = err
            }
            return
        }

        // EV station
        val price = priceText.trim().toDoubleOrNull()
        val capacity = capacityText.trim().toIntOrNull()
        val power = powerText.trim().toDoubleOrNull()
        if (power == null || power <= 0.0) {
            error = "Enter the charger power in kW (for example 7)."
            return
        }
        if (price == null || price < 0.0) {
            error = "Enter a valid price."
            return
        }
        if (capacity == null || capacity < 1) {
            error = "Enter the number of charging ports."
            return
        }

        error = ""
        saving = true
        AdminRepository.saveFacility(
            id = item?.id,
            type = type,
            name = name,
            address = address,
            latitude = lat,
            longitude = lng,
            details = "$connector$SEP${fmt(power)} kW charger",
            price = price,
            priceUnit = unit,
            capacity = capacity,
            available = available
        ) { err ->
            saving = false
            if (err == null) onBack() else error = err
        }
    }

    // While the map is open it replaces the form. The typed values above are kept.
    if (picking) {
        LocationPickerScreen(
            initialLat = latitude,
            initialLng = longitude,
            onConfirm = { lat, lng ->
                latitude = lat
                longitude = lng
                picking = false
            },
            onCancel = { picking = false }
        )
        return
    }

    FormScaffold(
        title = if (editing) "Edit rest room" else "Add rest room",
        onBack = onBack
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (isEv) "Station name" else "Rest room name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address (place, district)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        LocationField(latitude = latitude, longitude = longitude) { picking = true }

        if (isEv) {
            SectionLabel("Connector")
            ChipRow(
                options = if (connector in CONNECTORS) CONNECTORS else CONNECTORS + connector,
                isSelected = { it == connector },
                onClick = { connector = it }
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = powerText,
                onValueChange = { powerText = it },
                label = { Text("Charger power (kW)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Price")
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Price in ₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            ChipRow(
                options = if (unit in EV_UNITS) EV_UNITS else EV_UNITS + unit,
                isSelected = { it == unit },
                onClick = { unit = it }
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = capacityText,
                onValueChange = { capacityText = it },
                label = { Text("Charging ports") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Status")
            SwitchRow("Available for booking", available) { available = it }
        } else {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = ratingText,
                onValueChange = { ratingText = it },
                label = { Text("Rating (0 to 5)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Rest room login")
            val existing = login
            if (existing != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Visible to admin only", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("Email: ${existing.email}")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Password: " + if (showPassword) existing.password else "••••••••",
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(if (showPassword) "Hide" else "Show")
                            }
                        }
                    }
                }
            } else {
                Text(
                    if (editing) "This rest room has no login yet. Add one below (optional)."
                    else "The manager uses this email and password to log in and run the rest room.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = loginEmail,
                    onValueChange = { loginEmail = it },
                    label = { Text("Rest room email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        keyboardType = KeyboardType.Email
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                PasswordField(
                    value = loginPassword,
                    onValueChange = { loginPassword = it },
                    label = "Rest room password",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Price, availability and the other rest room details are managed by the " +
                        "rest room manager.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        ErrorText(error)
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = { save() },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (saving) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(if (editing) "Save changes" else if (isEv) "Add EV station" else "Add rest room")
            }
        }

        if (editing) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { confirmDelete = true },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete && item != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this listing?") },
            text = { Text("\"${item.name}\" will be removed from the user app too.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    saving = true
                    val done: (String?) -> Unit = { err ->
                        saving = false
                        if (err == null) onBack() else error = err
                    }
                    if (item.type == "restroom") {
                        RestroomRepository.deleteRestroom(item.id, done)
                    } else {
                        AdminRepository.deleteFacility(item.id, done)
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
