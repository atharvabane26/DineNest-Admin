package com.dinenest.admin.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

// A restaurant manager's login, saved so the admin can see it: managerLogins/{hotelId}
data class ManagerLogin(
    val email: String = "",
    val password: String = "",
    val uid: String = ""
)

object HotelRepository {
    private val db get() = FirebaseFirestore.getInstance()

    private const val MALLS = "foodMalls"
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

    // A second Firebase connection used only to create the manager's account, so the
    // admin stays signed in on the main one.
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

    fun listenLogin(hotelId: String, onChange: (ManagerLogin?) -> Unit): ListenerRegistration =
        db.collection(LOGINS).document(hotelId).addSnapshotListener { snapshot, _ ->
            onChange(snapshot?.toObject(ManagerLogin::class.java))
        }

    // id = null adds a new hotel (it starts closed; the manager sets everything else up).
    // loginEmail / loginPassword create the restaurant login: needed for a new hotel, and
    // for an old hotel that has no login yet. null means "no new login".
    // onResult(null) = success, otherwise an error message.
    fun saveHotel(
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
            db.collection(MALLS).document(id).update(basics)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
            return
        }

        val email = loginEmail?.trim().orEmpty()
        val password = loginPassword.orEmpty()
        val hotelRef = if (id == null) {
            db.collection(MALLS).document()
        } else {
            db.collection(MALLS).document(id)
        }

        val auth = secondaryAuth(context)
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    auth.signOut()
                    onResult("Could not create the restaurant login.")
                    return@addOnSuccessListener
                }

                val batch = db.batch()
                if (id == null) {
                    val data = HashMap<String, Any>(basics)
                    data["isOpen"] = false
                    data["servesVeg"] = false
                    data["servesNonVeg"] = false
                    data["hasRestRooms"] = false
                    data["hasEvCharging"] = false
                    batch.set(hotelRef, data)
                } else {
                    batch.update(hotelRef, basics)
                }
                batch.set(
                    db.collection(MANAGERS).document(user.uid),
                    mapOf("hotelId" to hotelRef.id, "hotelName" to name.trim(), "email" to email)
                )
                batch.set(
                    db.collection(LOGINS).document(hotelRef.id),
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

    // Removes the hotel and its login records. The login account itself stays in
    // Firebase Authentication (delete it there if you want it gone).
    fun deleteHotel(id: String, onResult: (String?) -> Unit) {
        db.collection(LOGINS).document(id).get()
            .addOnSuccessListener { snapshot ->
                val uid = snapshot.getString("uid")
                val batch = db.batch()
                batch.delete(db.collection(MALLS).document(id))
                batch.delete(db.collection(LOGINS).document(id))
                if (!uid.isNullOrEmpty()) batch.delete(db.collection(MANAGERS).document(uid))
                batch.commit()
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(friendly(it)) }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}