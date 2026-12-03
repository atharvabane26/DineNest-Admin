package com.dinenest.admin.model

// Fixed room details. These are the same for every hotel, so the admin never types them.
// Change them here (and re-save the hotels) if they ever need to change.
object RoomDefaults {
    const val DETAILS = "AC room • Double Bed • Wi-Fi"
    const val PRICE_UNIT = "per 12 hours"
    const val CAPACITY = 5
}
