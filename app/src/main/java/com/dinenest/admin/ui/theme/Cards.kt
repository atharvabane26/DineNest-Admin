package com.dinenest.admin.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dinenest.admin.model.Facility
import com.dinenest.admin.model.FoodMall
import com.dinenest.admin.model.RoomDefaults

// These cards are copied from the user app so the lists look exactly the same.

@Composable
fun MallCard(mall: FoodMall, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(mall.name, style = MaterialTheme.typography.titleMedium)
            Text(mall.address, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text("Rating: ${mall.rating}")
            if (mall.hasRestRooms) {
                Text("Rest rooms")
                if (mall.roomPrice > 0.0) {
                    Text(
                        "Room: ₹${mall.roomPrice.toInt()} " +
                                priceUnitLabel(RoomDefaults.PRICE_UNIT),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "Tap to add the room price",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(if (mall.isOpen) "Open now" else "Closed")
        }
    }
}

fun priceUnitLabel(unit: String): String {
    val trimmed = unit.trim()
    val cleaned = if (trimmed.startsWith("per ", ignoreCase = true)) {
        trimmed.substring(4).trim()
    } else {
        trimmed
    }
    return if (cleaned.isEmpty()) "" else "/ $cleaned"
}

@Composable
private fun StatusPill(available: Boolean) {
    val tone = if (available) Color(0xFF16A34A) else Color(0xFFDC2626)
    Surface(
        shape = RoundedCornerShape(50),
        color = tone.copy(alpha = 0.15f)
    ) {
        Text(
            text = if (available) "Available" else "Unavailable",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tone,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun FacilityCard(
    item: Facility,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(item.address, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(item.available)
                }

                Spacer(Modifier.height(8.dp))
                Text(item.details)
                Text(
                    if (item.type == "restroom") {
                        "Sleeps up to ${item.capacity} person(s)"
                    } else {
                        "${item.capacity} charging port(s)"
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (item.available) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "₹${item.price.toInt()}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.available) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = priceUnitLabel(item.priceUnit),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.available) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}