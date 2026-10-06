package com.capstone.ekalinga.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

internal fun observeUserCollectionSnapshots(
    firestore: FirebaseFirestore,
    userId: String,
    collectionName: String
): Flow<QuerySnapshot> = callbackFlow {
    if (userId.isBlank()) {
        close(IllegalArgumentException("A user ID is required to observe shared data."))
        return@callbackFlow
    }

    val registration = firestore.collection("users")
        .document(userId)
        .collection(collectionName)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.e("FirestoreSync", "Listener failed for $collectionName under user $userId", error)
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot)
            }
        }
    awaitClose { registration.remove() }
}.buffer(Channel.CONFLATED)
