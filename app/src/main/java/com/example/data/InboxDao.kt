package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface InboxDao {
    @Query(
        """
        SELECT * FROM inbox_messages
        WHERE ownerCaptainUid = :captainUid
        ORDER BY createdAtMs DESC
        """
    )
    fun getInboxMessagesFlow(captainUid: String): Flow<List<InboxMessageEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM inbox_messages
        WHERE ownerCaptainUid = :captainUid AND isRead = 0
        """
    )
    fun getUnreadCountFlow(captainUid: String): Flow<Int>

    @Query("SELECT * FROM inbox_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InboxMessageEntity?

    @Query(
        """
        SELECT * FROM inbox_messages
        WHERE ownerCaptainUid = :captainUid AND sourceMessageId = :sourceMessageId
        LIMIT 1
        """
    )
    suspend fun getByCaptainAndSourceId(
        captainUid: String,
        sourceMessageId: String
    ): InboxMessageEntity?

    @Query("SELECT * FROM inbox_messages WHERE ownerCaptainUid = :captainUid ORDER BY createdAtMs DESC")
    suspend fun getAllForCaptain(captainUid: String): List<InboxMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(message: InboxMessageEntity)

    /**
     * Upserts a message for a single captain while strictly preserving local read status
     * and non-empty fields so repeated FCM deliveries or Firestore snapshot updates never
     * duplicate entries or reset an already-read message back to unread.
     */
    @Transaction
    suspend fun upsertPreserveReadState(message: InboxMessageEntity) {
        if (message.ownerCaptainUid.isBlank()) return
        val existing = getById(message.id)
            ?: getByCaptainAndSourceId(message.ownerCaptainUid, message.sourceMessageId)

        if (existing == null) {
            insertOrReplace(message)
            return
        }

        val effectiveIsRead = existing.isRead || message.isRead
        val effectiveReadAt = when {
            existing.readAtMs > 0L -> existing.readAtMs
            message.readAtMs > 0L -> message.readAtMs
            effectiveIsRead -> System.currentTimeMillis()
            else -> 0L
        }

        val merged = existing.copy(
            sourceMessageId = message.sourceMessageId.ifBlank { existing.sourceMessageId },
            title = message.title.ifBlank { existing.title },
            body = message.body.ifBlank { existing.body },
            imageUrl = message.imageUrl.ifBlank { existing.imageUrl },
            sourceCollection = if (existing.sourceCollection == "fcm" && message.sourceCollection != "fcm") {
                message.sourceCollection
            } else {
                existing.sourceCollection.ifBlank { message.sourceCollection }
            },
            sourceDocPath = message.sourceDocPath.ifBlank { existing.sourceDocPath },
            targetType = if (existing.targetType == InboxTargetType.ALL || message.targetType == InboxTargetType.ALL) {
                InboxTargetType.ALL
            } else {
                message.targetType.ifBlank { existing.targetType }
            },
            senderName = message.senderName.ifBlank { existing.senderName },
            createdAtMs = when {
                existing.createdAtMs <= 0L -> message.createdAtMs
                message.createdAtMs <= 0L -> existing.createdAtMs
                message.sourceCollection == "captains_inbox" -> message.createdAtMs
                else -> minOf(existing.createdAtMs, message.createdAtMs)
            },
            isRead = effectiveIsRead,
            readAtMs = effectiveReadAt
        )
        insertOrReplace(merged)
    }

    @Query(
        """
        UPDATE inbox_messages
        SET isRead = 1,
            readAtMs = CASE WHEN readAtMs > 0 THEN readAtMs ELSE :readAtMs END
        WHERE id = :id AND ownerCaptainUid = :captainUid
        """
    )
    suspend fun markAsRead(id: String, captainUid: String, readAtMs: Long)

    @Query(
        """
        UPDATE inbox_messages
        SET isRead = 1,
            readAtMs = CASE WHEN readAtMs > 0 THEN readAtMs ELSE :readAtMs END
        WHERE sourceMessageId = :sourceMessageId AND ownerCaptainUid = :captainUid
        """
    )
    suspend fun markAsReadBySourceId(sourceMessageId: String, captainUid: String, readAtMs: Long)

    @Query("DELETE FROM inbox_messages WHERE ownerCaptainUid = :captainUid AND sourceMessageId = :sourceMessageId AND sourceCollection = :sourceCollection")
    suspend fun deleteBySource(captainUid: String, sourceMessageId: String, sourceCollection: String)

    @Query("SELECT COUNT(*) FROM inbox_messages")
    suspend fun countAll(): Int
}
