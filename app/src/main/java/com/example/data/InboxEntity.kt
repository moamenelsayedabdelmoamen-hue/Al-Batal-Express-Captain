package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object InboxTargetType {
    const val CAPTAIN = "captain"
    const val ALL = "all"
}

@Immutable
@Entity(
    tableName = "inbox_messages",
    indices = [
        Index(value = ["ownerCaptainUid"]),
        Index(value = ["createdAtMs"]),
        Index(value = ["isRead"])
    ]
)
data class InboxMessageEntity(
    @PrimaryKey val id: String,
    val sourceMessageId: String,
    val ownerCaptainUid: String,
    val title: String,
    val body: String,
    val imageUrl: String = "",
    val sourceCollection: String = "fcm",
    val sourceDocPath: String = "",
    val targetType: String = InboxTargetType.CAPTAIN,
    val senderName: String = "إدارة البطل إكسبريس",
    val createdAtMs: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val readAtMs: Long = 0L
)
