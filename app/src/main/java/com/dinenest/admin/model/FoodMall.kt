package com.dinenest.admin.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName

// Same fields as the user app, without EV charging.
// latitude and longitude come from the "Pick location on map" screen (0.0 = not set yet).
// imageBase64 is the food photo (empty = no photo).
// roomPrice is only filled when hasRestRooms is true. The rest room uses the hotel's own
// name and address, so they are not stored twice.
data class FoodMall(
    @DocumentId val id: String = "",
    val name: String = "",
    val address: String = "",
    val rating: Double = 0.0,
    val hasRestRooms: Boolean = false,
    val roomPrice: Double = 0.0,
    @get:PropertyName("isOpen") @set:PropertyName("isOpen")
    var isOpen: Boolean = true,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val servesVeg: Boolean = false,
    val servesNonVeg: Boolean = false,
    val imageBase64: String = ""
)