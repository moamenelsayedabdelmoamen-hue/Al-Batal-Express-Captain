package com.example.data

import com.example.data.storage.FirebaseStorageRepository
import com.example.notifications.CaptainNotificationManager
import com.google.firebase.Timestamp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object InboxManager {
    private val CAIRO_TZ: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val ARABIC_LOCALE: Locale = Locale("ar", "EG")

    private val BROADCAST_TARGET_VALUES = setOf(
        "all",
        "broadcast",
        "all_captains",
        "allcaptains",
        "all-captains",
        "all captains",
        "all_approved_captains",
        "approved_captains",
        "captains",
        "all_drivers",
        "alldrivers",
        "drivers",
        "all_users",
        "everyone",
        "public",
        "global",
        "*"
    )
    private val NON_CAPTAIN_AUDIENCE_VALUES = setOf(
        "merchant",
        "merchants",
        "restaurant",
        "restaurants",
        "store",
        "stores",
        "vendor",
        "vendors",
        "customer",
        "customers",
        "client",
        "clients",
        "user",
        "users",
        "admin",
        "admins"
    )
    private val DEDICATED_BROADCAST_COLLECTIONS = setOf(
        "broadcast",
        "broadcasts",
        "announcements",
        "captain_broadcasts"
    )
    private val RESERVED_OPERATIONAL_TYPES = setOf("new_order", "order_offer", "shift_start", "shift_end")

    private val TARGET_UID_KEYS = listOf(
        "captainId",
        "captain_id",
        "captainUid",
        "captain_uid",
        "targetCaptainId",
        "target_captain_id",
        "targetCaptainUid",
        "driverId",
        "driver_id",
        "driverUid",
        "driver_uid",
        "userId",
        "user_id",
        "targetUserId",
        "target_user_id",
        "recipientId",
        "recipient_id",
        "recipientUid",
        "recipient_uid",
        "targetId",
        "target_id",
        "toUid",
        "toUserId",
        "uid"
    )

    private val TARGET_UID_LIST_KEYS = listOf(
        "captainIds",
        "captain_ids",
        "targetCaptainIds",
        "target_captain_ids",
        "driverIds",
        "driver_ids",
        "userIds",
        "user_ids",
        "recipientIds",
        "recipient_ids",
        "uids",
        "targets"
    )

    private val TARGET_PHONE_KEYS = listOf(
        "captainPhone",
        "captain_phone",
        "driverPhone",
        "driver_phone",
        "targetPhone",
        "target_phone",
        "recipientPhone",
        "recipient_phone"
    )

    private val TARGET_TYPE_KEYS = listOf(
        "targetType",
        "target_type",
        "audience",
        "targetAudience",
        "target_audience",
        "recipientType",
        "recipient_type",
        "scope",
        "targetRole",
        "target_role",
        "role",
        "userType",
        "user_type",
        "sendTo",
        "send_to"
    )

    /**
     * Canonical notification image fields used across Firebase Cloud Messaging payloads
     * and Firestore notification documents from the admin dashboard.
     */
    val NOTIFICATION_IMAGE_KEYS = listOf(
        "imageUrl",
        "image_url",
        "image",
        "picture",
        "photoUrl",
        "photo_url",
        "bigPicture",
        "big_picture",
        "notificationImage",
        "notification_image",
        "mediaUrl",
        "media_url",
        "attachmentUrl",
        "attachment_url",
        "bannerUrl",
        "banner_url",
        "imagePath",
        "image_path",
        "storagePath",
        "storage_path",
        "mediaPath",
        "media_path"
    )

    private val NESTED_IMAGE_KEYS = listOf("url", "imageUrl", "image_url", "path", "storagePath", "gsUrl", "src")
    private val ALLOWED_STORAGE_BUCKETS = setOf(
        "${FirebaseStorageRepository.PROJECT_ID}.firebasestorage.app",
        "${FirebaseStorageRepository.PROJECT_ID}.appspot.com"
    )

    fun buildScopedRecordId(ownerCaptainUid: String, sourceMessageId: String): String {
        return "${ownerCaptainUid.trim()}::${sourceMessageId.trim()}"
    }

    fun isCaptainPrivateDocPath(docPath: String, uid: String): Boolean {
        if (uid.isBlank() || docPath.isBlank()) return false
        return docPath.startsWith("captains/$uid/inbox/") ||
            docPath.startsWith("captains/$uid/notifications/")
    }

    fun isReadReceiptSubcollectionDocPath(docPath: String, uid: String): Boolean {
        return isCaptainPrivateDocPath(docPath, uid)
    }

    fun isDedicatedBroadcastCollection(sourceCollection: String): Boolean {
        return sourceCollection.trim().lowercase() in DEDICATED_BROADCAST_COLLECTIONS
    }

    private fun isTruthyFlag(raw: Any?): Boolean {
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() == 1
            is String -> raw.trim().lowercase() in setOf("true", "1", "yes")
            else -> false
        }
    }

    private fun extractStringList(raw: Any?): List<String> {
        return when (raw) {
            is Collection<*> -> raw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            is Array<*> -> raw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            is String -> {
                val trimmed = raw.trim()
                if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                    trimmed.removeSurrounding("[", "]")
                        .split(',')
                        .map { it.trim().trim('"', '\'') }
                        .filter { it.isNotBlank() }
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
    }

    private fun flattenDocumentPayload(data: Map<String, Any?>): Map<String, Any?> {
        val merged = linkedMapOf<String, Any?>()
        val nestedData = data["data"] as? Map<*, *>
        if (nestedData != null) {
            nestedData.forEach { (k, v) ->
                val key = k?.toString()?.trim().orEmpty()
                if (key.isNotBlank() && v != null) merged[key] = v
            }
        }
        val nestedNotification = data["notification"] as? Map<*, *>
        if (nestedNotification != null) {
            nestedNotification.forEach { (k, v) ->
                val key = k?.toString()?.trim().orEmpty()
                if (key.isNotBlank() && v != null) merged.putIfAbsent(key, v)
            }
        }
        data.forEach { (k, v) ->
            if (v != null) merged[k] = v
        }
        return merged
    }

    private fun extractExplicitTargetUid(docData: Map<String, Any?>): String {
        for (key in TARGET_UID_KEYS) {
            val value = firstNonBlankString(docData[key])
            if (value.isNotBlank()) return value
        }
        val toScalar = (docData["to"] as? String)?.trim().orEmpty()
        if (toScalar.isNotBlank() && !toScalar.equals("null", ignoreCase = true)) {
            return toScalar
        }
        val targetMap = docData["target"] as? Map<*, *>
        if (targetMap != null) {
            for (key in TARGET_UID_KEYS) {
                val value = firstNonBlankString(targetMap[key])
                if (value.isNotBlank()) return value
            }
        }
        return ""
    }

    private fun extractExplicitTargetPhones(docData: Map<String, Any?>): List<String> {
        val phones = mutableListOf<String>()
        for (key in TARGET_PHONE_KEYS) {
            val value = firstNonBlankString(docData[key])
            if (value.isNotBlank()) phones.add(value)
        }
        return phones
    }

    private fun extractTargetUidList(docData: Map<String, Any?>): List<String> {
        val collected = mutableListOf<String>()
        for (key in TARGET_UID_LIST_KEYS) {
            collected.addAll(extractStringList(docData[key]))
        }
        return collected.distinct()
    }

    private fun extractTargetTypeToken(docData: Map<String, Any?>): String {
        for (key in TARGET_TYPE_KEYS) {
            val value = firstNonBlankString(docData[key]).lowercase()
            if (value.isNotBlank()) return value
        }
        val targetScalar = (docData["target"] as? String)?.trim()?.lowercase().orEmpty()
        if (targetScalar.isNotBlank() && !targetScalar.equals("null", ignoreCase = true)) {
            return targetScalar
        }
        val targetMap = docData["target"] as? Map<*, *>
        if (targetMap != null) {
            val nestedType = firstNonBlankString(
                targetMap["type"],
                targetMap["targetType"],
                targetMap["audience"],
                targetMap["role"]
            ).lowercase()
            if (nestedType.isNotBlank()) return nestedType
        }
        val toScalar = (docData["to"] as? String)?.trim()?.lowercase().orEmpty()
        if (toScalar in BROADCAST_TARGET_VALUES || toScalar in NON_CAPTAIN_AUDIENCE_VALUES) {
            return toScalar
        }
        return ""
    }

    private fun matchesPhoneIdentifier(candidate: String, normalizedCaptainPhone: String): Boolean {
        if (candidate.isBlank() || normalizedCaptainPhone.isBlank()) return false
        val normalizedCandidate = PhoneAuthRegistry.normalizeEgyptianPhone(candidate)
        return candidate.trim() == normalizedCaptainPhone ||
            (normalizedCandidate.isNotBlank() && normalizedCandidate == normalizedCaptainPhone)
    }

    fun shouldBelongToCaptain(
        docData: Map<String, Any?>,
        currentUid: String,
        implicitCaptainPrivate: Boolean = false,
        captainPhone: String = "",
        implicitBroadcast: Boolean = false
    ): Boolean {
        val cleanUid = currentUid.trim()
        if (cleanUid.isBlank()) return false
        val normalizedCaptainPhone = PhoneAuthRegistry.normalizeEgyptianPhone(captainPhone)
            .ifBlank { captainPhone.trim() }

        val flatData = flattenDocumentPayload(docData)

        val excludedList = extractStringList(flatData["excludedCaptainIds"]) +
            extractStringList(flatData["excludedUserIds"])
        if (cleanUid in excludedList) return false

        val explicitTargetUid = extractExplicitTargetUid(flatData)
        val explicitTargetPhones = extractExplicitTargetPhones(flatData)
        val targetUidList = extractTargetUidList(flatData)
        val targetTypeRaw = extractTargetTypeToken(flatData)
        val rawRole = firstNonBlankString(
            flatData["targetRole"],
            flatData["target_role"],
            flatData["role"],
            flatData["recipientRole"]
        ).lowercase()
        val hasNonCaptainOwnerField = listOf(
            flatData["merchantId"],
            flatData["restaurantId"],
            flatData["storeId"],
            flatData["customerId"],
            flatData["clientId"]
        ).any { firstNonBlankString(it).isNotBlank() }

        val isBroadcastFlag = isTruthyFlag(flatData["isBroadcast"]) ||
            isTruthyFlag(flatData["broadcast"]) ||
            isTruthyFlag(flatData["forAllCaptains"]) ||
            isTruthyFlag(flatData["allCaptains"]) ||
            isTruthyFlag(flatData["isPublic"]) ||
            targetTypeRaw in BROADCAST_TARGET_VALUES

        if (explicitTargetUid.isNotBlank()) {
            val lowerTarget = explicitTargetUid.lowercase()
            return if (lowerTarget in BROADCAST_TARGET_VALUES) {
                true
            } else {
                explicitTargetUid == cleanUid ||
                    matchesPhoneIdentifier(explicitTargetUid, normalizedCaptainPhone)
            }
        }

        if (explicitTargetPhones.isNotEmpty()) {
            return explicitTargetPhones.any { matchesPhoneIdentifier(it, normalizedCaptainPhone) }
        }

        if (targetUidList.isNotEmpty()) {
            if (isBroadcastFlag && targetTypeRaw in BROADCAST_TARGET_VALUES) return true
            return cleanUid in targetUidList ||
                (normalizedCaptainPhone.isNotBlank() &&
                    targetUidList.any { matchesPhoneIdentifier(it, normalizedCaptainPhone) })
        }

        if (rawRole in NON_CAPTAIN_AUDIENCE_VALUES ||
            (targetTypeRaw in NON_CAPTAIN_AUDIENCE_VALUES && targetTypeRaw !in BROADCAST_TARGET_VALUES)
        ) {
            return false
        }

        if (hasNonCaptainOwnerField && !isBroadcastFlag) {
            return false
        }

        if (isBroadcastFlag) return true
        if (implicitCaptainPrivate) return true
        return implicitBroadcast &&
            (targetTypeRaw.isBlank() || targetTypeRaw == "captain" || targetTypeRaw in BROADCAST_TARGET_VALUES)
    }

    fun resolveTargetType(
        docData: Map<String, Any?>,
        implicitCaptainPrivate: Boolean = false,
        implicitBroadcast: Boolean = false
    ): String {
        val flatData = flattenDocumentPayload(docData)
        val explicitTargetUid = extractExplicitTargetUid(flatData).lowercase()
        val targetTypeRaw = extractTargetTypeToken(flatData)
        val targetUidList = extractTargetUidList(flatData)
        val explicitPhones = extractExplicitTargetPhones(flatData)

        val isExplicitBroadcast = isTruthyFlag(flatData["isBroadcast"]) ||
            isTruthyFlag(flatData["broadcast"]) ||
            isTruthyFlag(flatData["forAllCaptains"]) ||
            isTruthyFlag(flatData["allCaptains"]) ||
            isTruthyFlag(flatData["isPublic"]) ||
            targetTypeRaw in BROADCAST_TARGET_VALUES ||
            explicitTargetUid in BROADCAST_TARGET_VALUES

        val isImplicitBroadcast = !implicitCaptainPrivate &&
            implicitBroadcast &&
            explicitTargetUid.isBlank() &&
            targetUidList.isEmpty() &&
            explicitPhones.isEmpty()

        return if (isExplicitBroadcast || isImplicitBroadcast) InboxTargetType.ALL else InboxTargetType.CAPTAIN
    }

    fun fromFirestoreDocument(
        docId: String,
        docPath: String,
        sourceCollection: String,
        data: Map<String, Any?>,
        currentUid: String,
        readDocIds: Set<String> = emptySet(),
        implicitCaptainPrivate: Boolean = false,
        captainPhone: String = "",
        implicitBroadcast: Boolean = isDedicatedBroadcastCollection(sourceCollection)
    ): InboxMessageEntity? {
        val cleanUid = currentUid.trim()
        if (cleanUid.isBlank()) return null

        val flatData = flattenDocumentPayload(data)
        val rawType = firstNonBlankString(flatData["type"], flatData["notificationType"], flatData["notification_type"]).lowercase()
        if (rawType in RESERVED_OPERATIONAL_TYPES) return null

        if (!shouldBelongToCaptain(
                docData = flatData,
                currentUid = cleanUid,
                implicitCaptainPrivate = implicitCaptainPrivate,
                captainPhone = captainPhone,
                implicitBroadcast = implicitBroadcast
            )
        ) return null

        val title = firstNonBlankString(
            flatData["title"],
            flatData["subject"],
            flatData["heading"],
            flatData["notificationTitle"],
            flatData["notification_title"],
            flatData["notifTitle"],
            flatData["header"],
            flatData["name"]
        )
        val body = firstNonBlankString(
            flatData["body"],
            flatData["message"],
            flatData["content"],
            flatData["text"],
            flatData["description"],
            flatData["notificationBody"],
            flatData["notification_body"],
            flatData["notifBody"],
            flatData["details"],
            flatData["msg"]
        )
        val hasExplicitHasImage = flatData.containsKey("hasImage") || flatData.containsKey("has_image")
        val hasImageAllowed = if (hasExplicitHasImage) {
            isTruthyFlag(flatData["hasImage"] ?: flatData["has_image"])
        } else {
            true
        }
        val rawImageUrl = if (hasImageAllowed) extractNotificationImageRef(flatData) else ""
        val imageUrl = if (isAuthorizedNotificationImageRef(rawImageUrl, cleanUid)) rawImageUrl else ""
        if (title.isBlank() && body.isBlank() && imageUrl.isBlank()) return null

        val sourceMessageId = firstNonBlankString(
            flatData["notificationId"],
            flatData["notification_id"],
            flatData["dedupeKey"],
            flatData["messageId"],
            flatData["message_id"],
            docId
        ).ifBlank { buildDeterministicKey(title, body, imageUrl) }

        val targetType = resolveTargetType(flatData, implicitCaptainPrivate, implicitBroadcast)
        val rawSender = firstNonBlankString(
            flatData["senderName"],
            flatData["sender_name"],
            flatData["sentBy"],
            flatData["sent_by"],
            flatData["sender"],
            flatData["from"]
        )
        val senderName = if (
            rawSender.isBlank() ||
            rawSender.equals("admin", ignoreCase = true) ||
            rawSender.equals("system", ignoreCase = true)
        ) {
            "إدارة البطل إكسبريس"
        } else {
            rawSender
        }

        val createdAtMs = parseTimestampMillis(
            flatData["sentAt"]
                ?: flatData["sent_at"]
                ?: flatData["sentAtMs"]
                ?: flatData["createdAt"]
                ?: flatData["created_at"]
                ?: flatData["timestamp"]
                ?: flatData["createdAtMs"]
                ?: flatData["date"]
                ?: flatData["time"]
                ?: flatData["updatedAt"],
            fallbackMs = System.currentTimeMillis()
        )

        val serverMarkedRead = when {
            implicitCaptainPrivate || targetType == InboxTargetType.CAPTAIN -> {
                isTruthyFlag(flatData["isRead"]) ||
                    isTruthyFlag(flatData["read"]) ||
                    parseTimestampMillis(flatData["readAt"] ?: flatData["read_at"], fallbackMs = 0L) > 0L
            }
            else -> false
        }
        val isRead = serverMarkedRead ||
            (sourceMessageId in readDocIds) ||
            (docId in readDocIds)
        val readAtMs = if (isRead) {
            parseTimestampMillis(flatData["readAt"] ?: flatData["read_at"], fallbackMs = createdAtMs).coerceAtLeast(1L)
        } else {
            0L
        }

        return InboxMessageEntity(
            id = buildScopedRecordId(cleanUid, sourceMessageId),
            sourceMessageId = sourceMessageId,
            ownerCaptainUid = cleanUid,
            title = title.ifBlank { "إشعار من الإدارة" },
            body = body,
            imageUrl = imageUrl,
            sourceCollection = sourceCollection,
            sourceDocPath = docPath,
            targetType = targetType,
            senderName = senderName,
            createdAtMs = createdAtMs,
            isRead = isRead,
            readAtMs = readAtMs
        )
    }

    fun fromFcmPayload(
        currentUid: String,
        remoteMessageId: String?,
        data: Map<String, String>,
        notifTitle: String?,
        notifBody: String?,
        imageUrl: String?,
        receivedAtMs: Long = System.currentTimeMillis(),
        captainPhone: String = ""
    ): InboxMessageEntity? {
        val cleanUid = currentUid.trim()
        if (cleanUid.isBlank()) return null

        val rawType = (data["type"] ?: data["notificationType"] ?: data["notification_type"] ?: "").trim().lowercase()
        if (rawType in RESERVED_OPERATIONAL_TYPES) return null

        val dataAsAny = data.mapValues { it.value as Any? }
        if (!shouldBelongToCaptain(
                docData = dataAsAny,
                currentUid = cleanUid,
                implicitCaptainPrivate = true,
                captainPhone = captainPhone
            )
        ) {
            return null
        }

        val title = listOfNotNull(
            notifTitle,
            data["title"],
            data["notificationTitle"],
            data["notification_title"],
            data["subject"]
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val body = listOfNotNull(
            notifBody,
            data["body"],
            data["message"],
            data["content"],
            data["notificationBody"],
            data["notification_body"],
            data["text"]
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val hasExplicitHasImage = dataAsAny.containsKey("hasImage") || dataAsAny.containsKey("has_image")
        val hasImageAllowed = if (hasExplicitHasImage) {
            isTruthyFlag(dataAsAny["hasImage"] ?: dataAsAny["has_image"])
        } else {
            true
        }
        val rawImage = if (hasImageAllowed) {
            imageUrl?.trim().orEmpty().ifBlank { extractNotificationImageRef(dataAsAny) }
        } else {
            ""
        }
        val cleanImage = if (isAuthorizedNotificationImageRef(rawImage, cleanUid)) rawImage else ""
        if (title.isBlank() && body.isBlank() && cleanImage.isBlank()) return null

        val sourceMessageId = listOfNotNull(
            data["notificationId"],
            data["notification_id"],
            data["dedupeKey"],
            data["messageId"],
            data["id"],
            remoteMessageId
        ).firstOrNull { it.isNotBlank() }?.trim()
            ?: buildDeterministicKey(title, body, cleanImage)

        val targetType = resolveTargetType(dataAsAny, implicitCaptainPrivate = false)
        val rawSender = listOfNotNull(
            data["senderName"],
            data["sender_name"],
            data["sentBy"],
            data["sent_by"],
            data["sender"]
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val senderName = if (
            rawSender.isBlank() ||
            rawSender.equals("admin", ignoreCase = true) ||
            rawSender.equals("system", ignoreCase = true)
        ) {
            "إدارة البطل إكسبريس"
        } else {
            rawSender
        }

        val createdAtMs = parseTimestampMillis(
            data["sentAt"]
                ?: data["sent_at"]
                ?: data["createdAt"]
                ?: data["created_at"]
                ?: data["timestamp"]
                ?: data["sentAtMs"]
                ?: data["createdAtMs"],
            fallbackMs = receivedAtMs
        )

        return InboxMessageEntity(
            id = buildScopedRecordId(cleanUid, sourceMessageId),
            sourceMessageId = sourceMessageId,
            ownerCaptainUid = cleanUid,
            title = title.ifBlank { "إشعار من الإدارة" },
            body = body,
            imageUrl = cleanImage,
            sourceCollection = "fcm",
            sourceDocPath = data["docPath"].orEmpty(),
            targetType = targetType,
            senderName = senderName,
            createdAtMs = createdAtMs,
            isRead = false,
            readAtMs = 0L
        )
    }

    /**
     * Parses a general admin notification from an Android Intent / FCM notification bundle
     * (such as background system-tray deliveries or tapped notification intents).
     */
    fun fromFcmIntentExtras(
        currentUid: String,
        extras: android.os.Bundle?,
        receivedAtMs: Long = System.currentTimeMillis(),
        captainPhone: String = ""
    ): InboxMessageEntity? {
        if (extras == null) return null
        val dataMap = linkedMapOf<String, String>()
        for (key in extras.keySet()) {
            val strVal = extras.get(key)?.toString()?.trim()
            if (!strVal.isNullOrBlank() && !strVal.equals("null", ignoreCase = true)) {
                dataMap[key] = strVal
            }
        }
        val title = listOfNotNull(
            dataMap["gcm.n.title"],
            dataMap["gcm.notification.title"],
            dataMap["el_batal_notif_title"],
            dataMap["title"],
            dataMap["notificationTitle"],
            dataMap["subject"]
        ).firstOrNull { it.isNotBlank() }
        val body = listOfNotNull(
            dataMap["gcm.n.body"],
            dataMap["gcm.notification.body"],
            dataMap["el_batal_notif_body"],
            dataMap["body"],
            dataMap["message"],
            dataMap["content"],
            dataMap["text"]
        ).firstOrNull { it.isNotBlank() }
        val image = listOfNotNull(
            dataMap["el_batal_notif_image"],
            dataMap["gcm.n.image"],
            dataMap["gcm.notification.image"]
        ).firstOrNull { it.isNotBlank() }
        val msgId = listOfNotNull(
            dataMap["notificationId"],
            dataMap["notification_id"],
            dataMap["google.message_id"],
            dataMap["message_id"],
            dataMap["dedupeKey"]
        ).firstOrNull { it.isNotBlank() }

        return fromFcmPayload(
            currentUid = currentUid,
            remoteMessageId = msgId,
            data = dataMap,
            notifTitle = title,
            notifBody = body,
            imageUrl = image,
            receivedAtMs = receivedAtMs,
            captainPhone = captainPhone
        )
    }

    fun parseTimestampMillis(raw: Any?, fallbackMs: Long): Long {
        if (raw == null) return fallbackMs
        return when (raw) {
            is Timestamp -> raw.toDate().time
            is Date -> raw.time
            is Number -> {
                val value = raw.toLong()
                when {
                    value <= 0L -> fallbackMs
                    value < 10_000_000_000L -> value * 1000L
                    else -> value
                }
            }
            is Map<*, *> -> {
                val seconds = (raw["seconds"] as? Number)?.toLong()
                    ?: (raw["_seconds"] as? Number)?.toLong()
                val nanos = (raw["nanoseconds"] as? Number)?.toLong()
                    ?: (raw["_nanoseconds"] as? Number)?.toLong()
                    ?: 0L
                if (seconds != null && seconds > 0L) {
                    seconds * 1000L + (nanos / 1_000_000L)
                } else {
                    fallbackMs
                }
            }
            is String -> {
                val trimmed = raw.trim()
                val numeric = trimmed.toLongOrNull()
                if (numeric != null) {
                    if (numeric <= 0L) fallbackMs else if (numeric < 10_000_000_000L) numeric * 1000L else numeric
                } else {
                    parseIsoDateString(trimmed) ?: fallbackMs
                }
            }
            else -> fallbackMs
        }
    }

    private fun parseIsoDateString(raw: String): Long? {
        if (raw.isBlank()) return null
        val patternsWithTz = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in patternsWithTz) {
            runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(raw)?.time
            }.getOrNull()?.let { return it }
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    fun formatInboxDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val sdf = SimpleDateFormat("dd MMM yyyy • hh:mm a", ARABIC_LOCALE).apply {
            timeZone = CAIRO_TZ
        }
        return sdf.format(Date(timestampMs))
    }

    fun formatInboxListTimestamp(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
        val calNow = Calendar.getInstance(CAIRO_TZ).apply { timeInMillis = nowMs }
        val calMsg = Calendar.getInstance(CAIRO_TZ).apply { timeInMillis = timestampMs }
        val sameDay = calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
        return if (sameDay) {
            val timeFmt = SimpleDateFormat("hh:mm a", ARABIC_LOCALE).apply { timeZone = CAIRO_TZ }
            "اليوم ${timeFmt.format(Date(timestampMs))}"
        } else {
            val dateFmt = SimpleDateFormat("dd MMM • hh:mm a", ARABIC_LOCALE).apply { timeZone = CAIRO_TZ }
            dateFmt.format(Date(timestampMs))
        }
    }

    fun extractNotificationImageRef(data: Map<String, Any?>): String {
        val flatData = flattenDocumentPayload(data)
        for (key in NOTIFICATION_IMAGE_KEYS) {
            val extracted = extractImageStringFromValue(flatData[key])
            if (extracted.isNotBlank()) return extracted
        }
        val attachment = flatData["attachment"]
        val fromAttachment = extractImageStringFromValue(attachment)
        if (fromAttachment.isNotBlank()) return fromAttachment
        return ""
    }

    private fun extractImageStringFromValue(raw: Any?): String {
        return when (raw) {
            is String -> raw.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }.orEmpty()
            is Map<*, *> -> {
                for (nestedKey in NESTED_IMAGE_KEYS) {
                    val nested = raw[nestedKey]?.toString()?.trim().orEmpty()
                    if (nested.isNotBlank() && !nested.equals("null", ignoreCase = true)) {
                        return nested
                    }
                }
                ""
            }
            else -> ""
        }
    }

    /**
     * Validates that a notification image reference is safe and authorized for [currentCaptainUid]:
     * - Public HTTPS URLs validated by [CaptainNotificationManager.isSafeNotificationImageHttpUrl].
     * - `gs://` URLs targeting our Firebase project bucket with authorized paths.
     * - Relative Firebase Storage paths (`notifications/...`, `captains/{currentCaptainUid}/...`, etc.)
     *   blocking traversal, private order receipts, and any other captain's `captains/{otherUid}/...` path.
     */
    fun isAuthorizedNotificationImageRef(
        rawImageRef: String?,
        currentCaptainUid: String?
    ): Boolean {
        val trimmed = rawImageRef?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        val cleanUid = currentCaptainUid?.trim().orEmpty()

        if (trimmed.startsWith("gs://", ignoreCase = true)) {
            val withoutScheme = trimmed.substring(5)
            val slashIdx = withoutScheme.indexOf('/')
            if (slashIdx <= 0) return false
            val bucket = withoutScheme.substring(0, slashIdx).lowercase()
            if (bucket !in ALLOWED_STORAGE_BUCKETS) return false
            val path = withoutScheme.substring(slashIdx + 1).trimStart('/')
            return isAuthorizedStorageRelativePath(path, cleanUid)
        }

        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return CaptainNotificationManager.isSafeNotificationImageHttpUrl(trimmed)
        }

        val hasDisallowedScheme = trimmed.contains("://") ||
            lower.startsWith("content:") ||
            lower.startsWith("file:") ||
            lower.startsWith("javascript:") ||
            lower.startsWith("data:")
        if (hasDisallowedScheme) return false

        return isAuthorizedStorageRelativePath(trimmed, cleanUid)
    }

    private fun isAuthorizedStorageRelativePath(rawPath: String, currentCaptainUid: String): Boolean {
        val path = rawPath.trim().trimStart('/')
        if (path.isBlank() || path.contains("..") || path.contains('\\') || path.contains('\u0000')) {
            return false
        }
        if (!path.contains('/')) return false

        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.size < 2) return false
        val root = segments[0].lowercase()
        if (root == "captains") {
            val targetCaptainUid = segments[1].trim()
            return currentCaptainUid.isNotBlank() && targetCaptainUid == currentCaptainUid
        }
        if (root == "orders") {
            return false
        }
        return true
    }

    fun canCaptainAccessMessageImage(
        message: InboxMessageEntity,
        activeCaptainUid: String?
    ): Boolean {
        if (message.imageUrl.isBlank()) return false
        val cleanActive = activeCaptainUid?.trim().orEmpty()
        if (cleanActive.isNotBlank() && message.ownerCaptainUid != cleanActive) {
            return false
        }
        val effectiveOwner = cleanActive.ifBlank { message.ownerCaptainUid }
        return isAuthorizedNotificationImageRef(message.imageUrl, effectiveOwner)
    }

    private fun firstNonBlankString(vararg values: Any?): String {
        for (value in values) {
            val text = value?.toString()?.trim().orEmpty()
            if (text.isNotBlank() && !text.equals("null", ignoreCase = true)) return text
        }
        return ""
    }

    private fun buildDeterministicKey(title: String, body: String, imageUrl: String): String {
        val raw = "${title.trim()}|${body.trim()}|${imageUrl.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "msg_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
