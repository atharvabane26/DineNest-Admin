package com.dinenest.admin.model

import com.google.firebase.firestore.DocumentId

// type is "restroom" or "ev" (the user app filters on these exact values)
// latitude and longitude come from the "Pick location on map" screen (0.0 = not set yet)
// rating is only used by rest rooms (set by the admin)
data class Facility(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = "",
    val address: String = "",
    val details: String = "",
    val price: Double = 0.0,
    val priceUnit: String = "",
    val capacity: Int = 0,
    val available: Boolean = true,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val rating: Double = 0.0
)