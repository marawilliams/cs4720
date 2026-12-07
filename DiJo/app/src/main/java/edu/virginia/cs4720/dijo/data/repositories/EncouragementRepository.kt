package edu.virginia.cs4720.dijo.data.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import edu.virginia.cs4720.dijo.data.models.Encouragement
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class EncouragementRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val ownerUid = auth.currentUser?.uid

    suspend fun submitEncouragement(text: String, authorName: String = "Anonymous"): Result<Unit> = runCatching {
        val uid = ownerUid?.takeIf { it == auth.currentUser?.uid } ?: throw IllegalStateException("User not authenticated")
        require(text.isNotBlank() && text.length <= 500)
        val messageId = UUID.randomUUID().toString()
        val encouragement = Encouragement(
            messageId = messageId,
            text = text,
            authorUid = uid,
            authorName = authorName.ifBlank { "Anonymous" },
            createdAt = System.currentTimeMillis()
        )
        firestore.collection("encouragements").document(messageId)
            .set(encouragement)
            .await()
        Unit
    }

    fun getEncouragementsFlow(): Flow<List<Encouragement>> = callbackFlow {
        val listener = firestore.collection("encouragements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Encouragement::class.java) } ?: emptyList()
                trySend(list)
            }

        awaitClose { listener.remove() }
    }
}
