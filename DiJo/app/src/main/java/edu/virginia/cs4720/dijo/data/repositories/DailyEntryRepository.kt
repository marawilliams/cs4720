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
    private val ownerUid: String? = auth.currentUser?.uid

    private val currentUid: String?
        get() = ownerUid?.takeIf {
            auth.currentUser?.uid == it
        }

    suspend fun saveEntry(entry: DailyEntry, expectedUpdatedAt: Long? = null): Result<Unit> = runCatching {
        val uid = currentUid ?: throw IllegalStateException("User not authenticated")
        val dateId = entry.dateId.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        }
        val entryToSave = entry.copy(
            dateId = dateId,
            updatedAt = entry.updatedAt
        )
        val ref = firestore.collection("users").document(uid).collection("dailyEntries").document(dateId)
        firestore.runTransaction { transaction ->
            val current = transaction.get(ref)
            if ((current.exists() && current.getLong("updatedAt") != expectedUpdatedAt) || (!current.exists() && expectedUpdatedAt != null)) {
                throw IllegalStateException("Entry changed on another device. Your local draft is retained.")
            }
            transaction.set(ref, entryToSave)
            Unit
        }.await()
    }

    suspend fun getEntry(dateId: String): DailyEntry? {
        val uid = currentUid
            ?: throw IllegalStateException("User not autheticated")

        val snapshot = firestore
            .collection("users")
            .document(uid)
            .collection("dailyEntries")
            .document(dateId)
            .get()
            .await()

        return snapshot.toObject(DailyEntry::class.java)
    }

    suspend fun getAllEntries(): List<DailyEntry> = runCatching {
        val uid = currentUid ?: return@runCatching emptyList()
        val snapshot = firestore.collection("users").document(uid)
            .collection("dailyEntries")
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toObject(DailyEntry::class.java) }
    }.getOrElse { emptyList() }

    fun getEntriesFlow(): Flow<List<DailyEntry>> =
        callbackFlow {

            val uid = currentUid

            if (uid == null) {
                close(
                    IllegalStateException(
                        "User not authenticated"
                    )
                )
                return@callbackFlow
            }

            val listener = firestore
                .collection("users")
                .document(uid)
                .collection("dailyEntries")
                .addSnapshotListener { snapshot, error ->

                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }

                    if (snapshot == null) {
                        close(
                            IllegalStateException(
                                "Unable to retrieve journal entries"
                            )
                        )
                        return@addSnapshotListener
                    }

                    val entries = snapshot.documents
                        .mapNotNull {
                            it.toObject(DailyEntry::class.java)
                        }

                    trySend(entries)
                }

            awaitClose {
                listener.remove()
            }
        }
}
