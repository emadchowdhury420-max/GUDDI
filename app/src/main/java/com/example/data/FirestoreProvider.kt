package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore

object FirestoreProvider {
    @Volatile
    private var instance: FirebaseFirestore? = null

    fun getDatabase(context: Context): FirebaseFirestore {
        return instance ?: synchronized(this) {
            instance ?: run {
                val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                runCatching {
                    val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                        .setCacheSizeBytes(25L * 1024L * 1024L)
                        .build()
                    db.firestoreSettings = settings
                }
                db.also { instance = it }
            }
        }
    }
}
