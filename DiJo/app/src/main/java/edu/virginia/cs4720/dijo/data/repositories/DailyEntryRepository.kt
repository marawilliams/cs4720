package edu.virginia.cs4720.dijo.data.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import edu.virginia.cs4720.dijo.data.models.DailyEntry
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DailyEntryRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val currentUid: String?
        get() = auth.currentUser?.uid

    suspend fun saveEntry(entry: DailyEntry): Result<Unit> = runCatching {
        val uid = currentUid ?: throw IllegalStateException("User not authenticated")
        val dateId = entry.dateId.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        }
        val entryToSave = entry.copy(
            dateId = dateId,
            updatedAt = System.currentTimeMillis()
        )
        firestore.collection("users").document(uid)
            .collection("dailyEntries").document(dateId)
            .set(entryToSave)
            .await()
    }

    suspend fun getEntry(dateId: String): DailyEntry? = runCatching {
        val uid = currentUid ?: return@runCatching null
        val snapshot = firestore.collection("users").document(uid)
            .collection("dailyEntries").document(dateId)
            .get()
            .await()
        snapshot.toObject(DailyEntry::class.java)
    }.getOrNull()

    suspend fun getAllEntries(): List<DailyEntry> = runCatching {
        val uid = currentUid ?: return@runCatching emptyList()
        val snapshot = firestore.collection("users").document(uid)
            .collection("dailyEntries")
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toObject(DailyEntry::class.java) }
    }.getOrElse { emptyList() }

    fun getEntriesFlow(): Flow<List<DailyEntry>> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection("users").document(uid)
            .collection("dailyEntries")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val entries = snapshot?.documents?.mapNotNull { it.toObject(DailyEntry::class.java) } ?: emptyList()
                trySend(entries)
            }

        awaitClose { listener.remove() }
    }
}
