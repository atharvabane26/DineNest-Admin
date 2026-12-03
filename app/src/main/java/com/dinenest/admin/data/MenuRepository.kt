package com.dinenest.admin.data

import com.dinenest.admin.model.MenuItem
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

object MenuRepository {
    const val VEG = "veg"
    const val NON_VEG = "nonveg"

    private fun menu(mallId: String): CollectionReference =
        FirebaseFirestore.getInstance()
            .collection("foodMalls").document(mallId).collection("menu")

    private fun friendly(e: Exception): String = when {
        e is FirebaseNetworkException -> "No internet connection. Please try again."
        e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Publish the updated Firestore rules (the menu part) " +
                    "in the Firebase console."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    // Live list of a hotel's menu. onChange(items, errorMessage): one of them is null.
    fun listen(
        mallId: String,
        onChange: (List<MenuItem>?, String?) -> Unit
    ): ListenerRegistration =
        menu(mallId).addSnapshotListener { snapshot, e ->
            if (e != null) {
                onChange(null, friendly(e))
                return@addSnapshotListener
            }
            onChange(snapshot?.toObjects(MenuItem::class.java) ?: emptyList(), null)
        }

    // itemId = null adds a new item, otherwise that item is updated.
    // onResult(null) = success, otherwise an error message.
    fun save(
        mallId: String,
        itemId: String?,
        name: String,
        price: Double,
        type: String,
        available: Boolean,
        onResult: (String?) -> Unit
    ) {
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "price" to price,
            "type" to type,
            "available" to available
        )
        if (itemId == null) {
            menu(mallId).add(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        } else {
            menu(mallId).document(itemId).update(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        }
    }

    fun delete(mallId: String, itemId: String, onResult: (String?) -> Unit) {
        menu(mallId).document(itemId).delete()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}