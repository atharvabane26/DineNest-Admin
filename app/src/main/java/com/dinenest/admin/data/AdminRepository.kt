package com.dinenest.admin.data

import com.dinenest.admin.model.RoomDefaults
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

object AdminRepository {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private const val MALLS = "foodMalls"
    private const val FACILITIES = "facilities"
    private const val ADMINS = "admins"

    private fun friendly(e: Exception): String = when {
        e is FirebaseAuthInvalidCredentialsException ||
                e is FirebaseAuthInvalidUserException -> "Incorrect email or password."
        e is FirebaseNetworkException -> "No internet connection. Please try again."
        e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Check that this account is listed in the admins collection " +
                    "and that the Firestore rules are published."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    fun currentEmail(): String = auth.currentUser?.email ?: ""

    // An admin is any signed-in user whose uid has a document in the "admins" collection.
    fun checkAdmin(onResult: (Boolean) -> Unit) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            onResult(false)
            return
        }
        db.collection(ADMINS).document(uid).get()
            .addOnSuccessListener { onResult(it.exists()) }
            .addOnFailureListener { onResult(false) }
    }

    // onResult(null) = success, otherwise an error message
    fun login(email: String, password: String, onResult: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener {
                checkAdmin { isAdmin ->
                    if (isAdmin) {
                        onResult(null)
                    } else {
                        auth.signOut()
                        onResult("This account is not an admin account.")
                    }
                }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun signOut() = auth.signOut()

    // ---------- Food malls ----------

    // Room fields that only exist while a hotel has rest rooms.
    private val ROOM_FIELDS = listOf(
        "roomPrice", "roomDetails", "roomPriceUnit", "roomCapacity"
    )

    // id = null adds a new mall, otherwise the mall with that id is updated.
    // Field names must match the user app exactly (note: "isOpen").
    // hasEvCharging is always saved as false: hotels show rest rooms only.
    // latitude and longitude are saved on every add or edit.
    // imageBase64: null = keep the current photo, "" = remove it, anything else = new photo.
    // When hasRestRooms is true the room price is saved together with the fixed values from
    // RoomDefaults (the room uses the hotel's own name and address). When it is false any old
    // room fields are removed.
    fun saveMall(
        id: String?,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        rating: Double,
        isOpen: Boolean,
        servesVeg: Boolean,
        servesNonVeg: Boolean,
        imageBase64: String?,
        hasRestRooms: Boolean,
        roomPrice: Double,
        onResult: (String?) -> Unit
    ) {
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "address" to address.trim(),
            "latitude" to latitude,
            "longitude" to longitude,
            "rating" to rating,
            "isOpen" to isOpen,
            "servesVeg" to servesVeg,
            "servesNonVeg" to servesNonVeg,
            "hasRestRooms" to hasRestRooms,
            "hasEvCharging" to false
        )
        if (imageBase64 != null) {
            if (imageBase64.isEmpty()) {
                if (id != null) data["imageBase64"] = FieldValue.delete()
            } else {
                data["imageBase64"] = imageBase64
            }
        }
        if (hasRestRooms) {
            data["roomPrice"] = roomPrice
            data["roomDetails"] = RoomDefaults.DETAILS
            data["roomPriceUnit"] = RoomDefaults.PRICE_UNIT
            data["roomCapacity"] = RoomDefaults.CAPACITY
        } else if (id != null) {
            ROOM_FIELDS.forEach { data[it] = FieldValue.delete() }
        }

        val col = db.collection(MALLS)
        if (id == null) {
            col.add(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        } else {
            col.document(id).update(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        }
    }

    fun deleteMall(id: String, onResult: (String?) -> Unit) {
        db.collection(MALLS).document(id).delete()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // ---------- Rest rooms and EV stations ----------

    // type must be "restroom" or "ev"
    fun saveFacility(
        id: String?,
        type: String,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        details: String,
        price: Double,
        priceUnit: String,
        capacity: Int,
        available: Boolean,
        onResult: (String?) -> Unit
    ) {
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "type" to type,
            "address" to address.trim(),
            "latitude" to latitude,
            "longitude" to longitude,
            "details" to details.trim(),
            "price" to price,
            "priceUnit" to priceUnit.trim(),
            "capacity" to capacity,
            "available" to available
        )
        val col = db.collection(FACILITIES)
        if (id == null) {
            col.add(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        } else {
            col.document(id).update(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        }
    }

    fun deleteFacility(id: String, onResult: (String?) -> Unit) {
        db.collection(FACILITIES).document(id).delete()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}