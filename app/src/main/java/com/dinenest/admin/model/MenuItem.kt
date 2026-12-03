package com.dinenest.admin.model

import com.google.firebase.firestore.DocumentId

// One food item on a hotel's menu: foodMalls/{hotelId}/menu/{itemId}
// type is "veg" or "nonveg" (the user app groups the menu by these exact values)
data class MenuItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val type: String = "veg",
    val available: Boolean = true
)