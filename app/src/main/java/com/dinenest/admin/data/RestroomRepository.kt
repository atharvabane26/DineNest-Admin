package com.dinenest.admin.data

import android.content.Context
import com.dinenest.admin.model.RoomDefaults
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

object RestroomRepository {
    private val db get() = FirebaseFirestore.getInstance()

    private const val FACILITIES = "facilities"
    private const val MANAGERS = "managers"
    private const val LOGINS = "managerLogins"

    private fun friendly(e: Exception): String = when {
        e is FirebaseAuthUserCollisionException ->
            "That email is already used by another account."
        e is FirebaseAuthWeakPasswordException ->
            "Password is too weak. Use at least 6 characters."
        e is FirebaseAuthInvalidCredentialsException -> "Enter a valid email address."
        e is FirebaseNetworkException -> "No internet connection. Please try again."
        e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Publish the updated Firestore rules in the Firebase console."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    // Same second Firebase connection that HotelRepository uses, so the admin stays signed in.
    private fun secondaryAuth(context: Context): FirebaseAuth {
        val name = "managerCreation"
        val app = try {
            FirebaseApp.getInstance(name)
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(
                context.applicationContext,
                FirebaseApp.getInstance().options,
                name
            )
        }
        return FirebaseAuth.getInstance(app)
    }

    // id = null adds a new rest room (it starts unavailable; the manager sets the rest later).
    // loginEmail / loginPassword create the manager login (null = no new login).
    // onResult(null) = success, otherwise an error message.
    fun saveRestroom(
        context: Context,
        id: String?,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        rating: Double,
        loginEmail: String?,
        loginPassword: String?,
        onResult: (String?) -> Unit
    ) {
        val basics = hashMapOf<String, Any>(
            "name" to name.trim(),
            "address" to address.trim(),
            "latitude" to latitude,
            "longitude" to longitude,
            "rating" to rating
        )

        // No new login: only update the admin's own fields.
        if (id != null && loginEmail == null) {
            db.collection(FACILITIES).document(id).update(basics)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
            return
        }

        val email = loginEmail?.trim().orEmpty()
        val password = loginPassword.orEmpty()
        val ref = if (id == null) {
            db.collection(FACILITIES).document()
        } else {
            db.collection(FACILITIES).document(id)
        }

        val auth = secondaryAuth(context)
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    auth.signOut()
                    onResult("Could not create the rest room login.")
                    return@addOnSuccessListener
                }

                val batch = db.batch()
                if (id == null) {
                    val data = HashMap<String, Any>(basics)
                    data["type"] = "restroom"
                    data["details"] = RoomDefaults.DETAILS
                    data["price"] = 0.0
                    data["priceUnit"] = RoomDefaults.PRICE_UNIT
                    data["capacity"] = RoomDefaults.CAPACITY
                    data["available"] = false
                    batch.set(ref, data)
                } else {
                    batch.update(ref, basics)
                }
                batch.set(
                    db.collection(MANAGERS).document(user.uid),
                    mapOf(
                        "facilityId" to ref.id,
                        "facilityName" to name.trim(),
                        "email" to email,
                        "kind" to "restroom"
                    )
                )
                batch.set(
                    db.collection(LOGINS).document(ref.id),
                    mapOf("email" to email, "password" to password, "uid" to user.uid)
                )
                batch.commit()
                    .addOnSuccessListener {
                        auth.signOut()
                        onResult(null)
                    }
                    .addOnFailureListener { e ->
                        // Undo: remove the account that was just created
                        user.delete().addOnCompleteListener {
                            auth.signOut()
                            onResult(friendly(e))
                        }
                    }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // Removes the rest room and its login records. The login account itself stays in
    // Firebase Authentication (delete it there if you want it gone).
    fun deleteRestroom(id: String, onResult: (String?) -> Unit) {
        db.collection(LOGINS).document(id).get()
            .addOnSuccessListener { snapshot ->
                val uid = snapshot.getString("uid")
                val batch = db.batch()
                batch.delete(db.collection(FACILITIES).document(id))
                batch.delete(db.collection(LOGINS).document(id))
                if (!uid.isNullOrEmpty()) batch.delete(db.collection(MANAGERS).document(uid))
                batch.commit()
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(friendly(it)) }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}