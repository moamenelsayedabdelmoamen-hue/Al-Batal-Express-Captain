package com.example.notifications

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import com.example.data.AppDatabase
import com.example.data.InboxManager
import com.example.data.ShiftManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class CaptainFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "Refreshed FCM token received")
        com.example.data.CaptainRepository.fcmTokenHardFailureDetected = false
        CaptainNotificationManager.saveFcmToken(applicationContext, token)

        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        if (!uid.isNullOrBlank()) {
            val payload = mapOf<String, Any>(
                "fcmToken" to token,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching {
                FirebaseFirestore.getInstance().collection("captains").document(uid).update(payload)
            }
        }
    }

    override fun handleIntent(intent: Intent) {
        persistBackgroundTextNotificationToInbox(intent)
        super.handleIntent(prepareIntentForImageNotification(intent))
    }

    private fun persistBackgroundTextNotificationToInbox(intent: Intent) {
        val extras = intent.extras ?: return
        val isFcmNotification =
            "1" == extras.getString("gcm.n.e") || "1" == extras.getString("gcm.notification.e")
        if (!isFcmNotification) return

        val type = extras.getString("type").orEmpty().trim().lowercase()
        // Never write operational notifications or `admin_notification` from background FCM into Room;
        // `admin_notification` is already persisted by the backend in Firestore `captains/{uid}/inbox/{notificationId}`.
        if (type in RESERVED_SPECIAL_TYPES || type == TYPE_ADMIN_NOTIFICATION) return

        // Image notifications are routed through onMessageReceived, which handles Inbox persistence.
        val imageUrl = extractImageUrlFromBundle(extras)
        if (!imageUrl.isNullOrBlank()) return

        runCatching {
            runBlocking(Dispatchers.IO) {
                val db = AppDatabase.getDatabase(applicationContext)
                val captain = db.captainDao().getCaptain()
                if (captain == null || !captain.isLoggedIn) return@runBlocking
                val activeUid = captain.uid.takeIf { it.isNotBlank() }
                    ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
                if (activeUid.isBlank()) return@runBlocking

                val entry = InboxManager.fromFcmIntentExtras(
                    currentUid = activeUid,
                    extras = extras,
                    captainPhone = captain.phoneNumber
                ) ?: return@runBlocking
                db.inboxDao().upsertPreserveReadState(entry)
            }
        }.onFailure { err ->
            Log.d(TAG, "Background FCM Inbox persistence notice: ${err.message}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"].orEmpty().trim().lowercase()

        runBlocking(Dispatchers.IO) {
            try {
                val db = AppDatabase.getDatabase(applicationContext)
                val captain = db.captainDao().getCaptain()
                if (captain == null || !captain.isLoggedIn) {
                    Log.d(TAG, "Ignoring FCM notification because captain is logged out")
                    return@runBlocking
                }

                when (type) {
                    "new_order", "order_offer" -> {
                        // Strict rule: never notify/assign orders if offline, account inactive, or outside shift hours
                        val accountStatus = captain.status.trim().lowercase()
                        val accountActive = accountStatus !in listOf(
                            "banned", "suspended", "disabled", "blocked", "pending", "inactive"
                        )
                        if (!captain.isOnline || !accountActive) {
                            Log.i(TAG, "Blocked new_order push: captain is offline or inactive")
                            return@runBlocking
                        }

                        val shifts = if (captain.uid.isNotBlank()) {
                            db.shiftDao().getShiftsForCaptainFlow(captain.uid).firstOrNull()
                                ?: db.shiftDao().getAllShiftsFlow().firstOrNull()
                                ?: emptyList()
                        } else {
                            db.shiftDao().getAllShiftsFlow().firstOrNull() ?: emptyList()
                        }

                        if (!ShiftManager.calculateShiftStatus(shifts).isAvailableForOrders) {
                            Log.i(TAG, "Blocked new_order push: captain is outside working shift hours")
                            return@runBlocking
                        }

                        val orderKey = data["orderId"]
                            ?: data["firestoreDocId"]
                            ?: remoteMessage.messageId
                            ?: System.currentTimeMillis().toString()
                        val storeName = data["storeName"]
                            ?: remoteMessage.notification?.title
                            ?: "مطعم مسجل"
                        val pickup = data["pickupAddress"].orEmpty()
                        val delivery = data["deliveryAddress"].orEmpty()
                        val fee = data["deliveryFee"]?.toDoubleOrNull() ?: 25.0
                        val distanceKm = data["distanceKm"]?.toDoubleOrNull() ?: 3.0
                        val orderCode = data["orderCode"]
                            ?: data["orderCodes"]
                            ?: data["Ordar codes"]
                            ?: data["code"]
                            ?: ""
                        val storeLocationUrl = (
                            data["storeLocationUrl"]
                                ?: data["store_location_url"]
                                ?: data["storeLocationLink"]
                                ?: ""
                        ).trim()
                        val nowMs = System.currentTimeMillis()
                        val parsedExpiresAt = data["offerExpiresAt"]?.toLongOrNull() ?: 0L
                        val effectiveExpiresAt = if (parsedExpiresAt > nowMs) parsedExpiresAt else nowMs + 60_000L

                        val numericId = orderKey.hashCode().toLong().let { if (it < 0) -it else it }.let {
                            if (it == 0L) 1L else it
                        }
                        val pushedOrder = com.example.data.OrderEntity(
                            id = numericId,
                            orderNumber = orderKey.trim().trimStart('#').takeLast(6).uppercase().ifBlank { "NEW" },
                            orderCode = orderCode.trim().trimStart('#').trim(),
                            customerName = data["customerName"].orEmpty().ifBlank { "عميل البطل" },
                            customerPhone = data["customerPhone"].orEmpty(),
                            storeName = storeName,
                            storePhone = data["storePhone"].orEmpty(),
                            storeImage = com.example.data.resolveMerchantImageReference(
                                storeImage = data["storeImage"],
                                storeImagePath = data["storeImagePath"]
                            ),
                            pickupAddress = pickup.ifBlank { "مقر التاجر" },
                            deliveryAddress = delivery.ifBlank { "عنوان العميل" },
                            storeLocationUrl = storeLocationUrl,
                            itemsSummary = data["itemsSummary"].orEmpty().ifBlank { "طلب توصيل جديد" },
                            itemsCount = data["itemsCount"]?.toIntOrNull() ?: 1,
                            orderTotalAmount = data["orderTotalAmount"]?.toDoubleOrNull() ?: 0.0,
                            deliveryFee = fee,
                            distanceKm = distanceKm,
                            status = com.example.data.OrderStatus.PENDING,
                            firestoreDocId = orderKey,
                            offerExpiresAt = effectiveExpiresAt
                        )
                        val savedOrderId = runCatching {
                            db.orderDao().upsertByFirestoreId(pushedOrder)
                        }.getOrDefault(numericId)

                        CaptainNotificationManager.showNewOrderNotification(
                            context = applicationContext,
                            orderKey = orderKey,
                            storeName = storeName,
                            pickupAddress = pickup,
                            deliveryAddress = delivery,
                            deliveryFee = fee,
                            orderCode = orderCode,
                            storeLocationUrl = storeLocationUrl,
                            orderId = savedOrderId,
                            offerExpiresAtMs = effectiveExpiresAt,
                            distanceKm = distanceKm,
                            startContinuousBell = true
                        )
                    }

                    "shift_start" -> {
                        CaptainNotificationManager.showShiftStartNotification(
                            context = applicationContext,
                            dayNameArabic = data["dayNameArabic"].orEmpty().ifBlank { "اليوم" },
                            startFormatted = data["startFormatted"].orEmpty(),
                            endFormatted = data["endFormatted"].orEmpty(),
                            dedupeKey = data["dedupeKey"].orEmpty().ifBlank { "fcm_start_${System.currentTimeMillis() / 3600_000L}" }
                        )
                    }

                    "shift_end" -> {
                        CaptainNotificationManager.showShiftEndNotification(
                            context = applicationContext,
                            dayNameArabic = data["dayNameArabic"].orEmpty().ifBlank { "اليوم" },
                            endFormatted = data["endFormatted"].orEmpty(),
                            dedupeKey = data["dedupeKey"].orEmpty().ifBlank { "fcm_end_${System.currentTimeMillis() / 3600_000L}" }
                        )
                    }

                    TYPE_ADMIN_NOTIFICATION -> {
                        // Independent handler for `admin_notification`:
                        // 1. NEVER treated as a delivery order, NEVER invokes showNewOrderNotification or order bell.
                        // 2. NEVER inserts a second copy into local Room Inbox (`captains/{uid}/inbox/{notificationId}` in Firestore is the canonical source of truth).
                        // 3. Displays only an optional system-tray alert informing the captain of a new admin notification.
                        val notifTitle = firstNonBlank(
                            remoteMessage.notification?.title,
                            data[EXTRA_FALLBACK_NOTIF_TITLE],
                            data["title"]
                        )
                        val notifBody = firstNonBlank(
                            remoteMessage.notification?.body,
                            data[EXTRA_FALLBACK_NOTIF_BODY],
                            data["body"],
                            data["message"]
                        ).orEmpty()
                        val hasImageExplicitlyDisabled = data["hasImage"]?.trim()?.equals("false", ignoreCase = true) == true ||
                            data["has_image"]?.trim()?.equals("false", ignoreCase = true) == true
                        val imageUrl = if (hasImageExplicitlyDisabled) null else extractNotificationImageUrl(remoteMessage)
                        if (notifTitle.isNullOrBlank() && notifBody.isBlank() && imageUrl.isNullOrBlank()) {
                            return@runBlocking
                        }

                        val activeUid = captain.uid.takeIf { it.isNotBlank() }
                            ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
                        if (activeUid.isNotBlank()) {
                            val dataAsAny = data.mapValues { it.value as Any? }
                            if (!InboxManager.shouldBelongToCaptain(
                                    docData = dataAsAny,
                                    currentUid = activeUid,
                                    implicitCaptainPrivate = true,
                                    captainPhone = captain.phoneNumber
                                )
                            ) {
                                Log.d(TAG, "Skipping admin_notification targeted to a different captain")
                                return@runBlocking
                            }
                        }

                        val channelId = firstNonBlank(
                            remoteMessage.notification?.channelId,
                            data[EXTRA_FALLBACK_NOTIF_CHANNEL_ID],
                            data["channelId"],
                            data["android_channel_id"]
                        ) ?: CaptainNotificationManager.CHANNEL_ADMIN_INBOX_ID

                        val dedupeKey = firstNonBlank(
                            data["notificationId"],
                            data["notification_id"],
                            data["id"],
                            data["dedupeKey"],
                            remoteMessage.messageId
                        ).orEmpty()

                        val bitmap = loadImageWithHardTimeout(imageUrl)

                        CaptainNotificationManager.showGeneralNotification(
                            context = applicationContext,
                            title = notifTitle.orEmpty(),
                            body = notifBody,
                            imageBitmap = bitmap,
                            notificationKey = dedupeKey,
                            preferredChannelId = channelId
                        )
                    }

                    else -> {
                        val notifTitle = firstNonBlank(
                            remoteMessage.notification?.title,
                            data[EXTRA_FALLBACK_NOTIF_TITLE],
                            data["title"]
                        )
                        val notifBody = firstNonBlank(
                            remoteMessage.notification?.body,
                            data[EXTRA_FALLBACK_NOTIF_BODY],
                            data["body"],
                            data["message"]
                        ).orEmpty()
                        val imageUrl = extractNotificationImageUrl(remoteMessage)
                        if (notifTitle.isNullOrBlank() && notifBody.isBlank() && imageUrl.isNullOrBlank()) {
                            return@runBlocking
                        }

                        val activeUid = captain.uid.takeIf { it.isNotBlank() }
                            ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()

                        if (activeUid.isNotBlank()) {
                            val inboxEntry = InboxManager.fromFcmPayload(
                                currentUid = activeUid,
                                remoteMessageId = remoteMessage.messageId,
                                data = data,
                                notifTitle = notifTitle,
                                notifBody = notifBody,
                                imageUrl = imageUrl,
                                captainPhone = captain.phoneNumber
                            )
                            if (inboxEntry != null) {
                                runCatching {
                                    db.inboxDao().upsertPreserveReadState(inboxEntry)
                                }.onFailure { err ->
                                    Log.w(TAG, "Failed saving FCM notification to Inbox: ${err.message}")
                                }
                            } else {
                                val dataAsAny = data.mapValues { it.value as Any? }
                                if (!InboxManager.shouldBelongToCaptain(
                                        docData = dataAsAny,
                                        currentUid = activeUid,
                                        implicitCaptainPrivate = true,
                                        captainPhone = captain.phoneNumber
                                    )
                                ) {
                                    Log.d(TAG, "Skipping admin notification targeted to a different captain")
                                    return@runBlocking
                                }
                            }
                        }

                        val channelId = firstNonBlank(
                            remoteMessage.notification?.channelId,
                            data[EXTRA_FALLBACK_NOTIF_CHANNEL_ID],
                            data["channelId"],
                            data["android_channel_id"]
                        )
                        val dedupeKey = firstNonBlank(
                            remoteMessage.messageId,
                            data["notificationId"],
                            data["id"],
                            data["dedupeKey"]
                        ).orEmpty()

                        val bitmap = loadImageWithHardTimeout(imageUrl)

                        CaptainNotificationManager.showGeneralNotification(
                            context = applicationContext,
                            title = notifTitle.orEmpty(),
                            body = notifBody,
                            imageBitmap = bitmap,
                            notificationKey = dedupeKey,
                            preferredChannelId = channelId
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error processing FCM message (${e.javaClass.simpleName})")
            }
        }
    }

    companion object {
        private const val TAG = "CaptainFcmService"
        internal const val TYPE_ADMIN_NOTIFICATION = "admin_notification"
        internal const val EXTRA_FALLBACK_NOTIF_TITLE = "el_batal_notif_title"
        internal const val EXTRA_FALLBACK_NOTIF_BODY = "el_batal_notif_body"
        internal const val EXTRA_FALLBACK_NOTIF_IMAGE = "el_batal_notif_image"
        internal const val EXTRA_FALLBACK_NOTIF_CHANNEL_ID = "el_batal_notif_channel_id"

        private val RESERVED_SPECIAL_TYPES = setOf(
            "new_order",
            "order_offer",
            "shift_start",
            "shift_end"
        )

        private val IMAGE_DATA_KEYS = InboxManager.NOTIFICATION_IMAGE_KEYS

        internal const val DEFAULT_IMAGE_LOAD_HARD_TIMEOUT_MS = 8_500L
        internal var imageLoadHardTimeoutMs: Long = DEFAULT_IMAGE_LOAD_HARD_TIMEOUT_MS

        private val imageLoadExecutor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "fcm-notif-image-loader").apply { isDaemon = true }
        }

        internal var imageLoader: (String?) -> Bitmap? = { url ->
            CaptainNotificationManager.downloadNotificationImage(url)
        }

        private fun loadImageWithHardTimeout(imageUrl: String?): Bitmap? {
            if (imageUrl.isNullOrBlank()) return null
            val future = imageLoadExecutor.submit<Bitmap?> {
                runCatching { imageLoader(imageUrl) }.getOrNull()
            }
            return try {
                future.get(imageLoadHardTimeoutMs.coerceAtLeast(100L), TimeUnit.MILLISECONDS)
            } catch (_: TimeoutException) {
                future.cancel(true)
                Log.w(TAG, "Timed out waiting for notification image; falling back to text")
                null
            } catch (t: Throwable) {
                future.cancel(true)
                Log.w(TAG, "Notification image task aborted (${t.javaClass.simpleName})")
                null
            }
        }

        private fun firstNonBlank(vararg values: String?): String? {
            return values.firstOrNull { !it.isNullOrBlank() }?.trim()
        }

        internal fun extractImageUrlFromBundle(extras: Bundle?): String? {
            if (extras == null) return null
            for (key in IMAGE_DATA_KEYS) {
                val value = extras.getString(key)?.trim()
                if (!value.isNullOrBlank()) return value
            }
            return firstNonBlank(
                extras.getString("gcm.n.image"),
                extras.getString("gcm.notification.image"),
                extras.getString(EXTRA_FALLBACK_NOTIF_IMAGE)
            )
        }

        internal fun extractNotificationImageUrl(remoteMessage: RemoteMessage): String? {
            val data = remoteMessage.data
            for (key in IMAGE_DATA_KEYS) {
                val value = data[key]?.trim()
                if (!value.isNullOrBlank()) return value
            }
            return firstNonBlank(
                remoteMessage.notification?.imageUrl?.toString(),
                data[EXTRA_FALLBACK_NOTIF_IMAGE]
            )
        }

        /**
         * Ensures notification+data FCM messages carrying an image URL (either in `data.imageUrl`
         * or `notification.image`) are routed through [onMessageReceived] in foreground,
         * background, and closed states so our [NotificationCompat.BigPictureStyle] loader renders
         * the image reliably even when `data.imageUrl` is used or the image exceeds FCM's 1 MB cap.
         */
        internal fun prepareIntentForImageNotification(intent: Intent): Intent {
            val extras = intent.extras ?: return intent
            val isFcmNotification =
                "1" == extras.getString("gcm.n.e") || "1" == extras.getString("gcm.notification.e")
            if (!isFcmNotification) return intent

            val type = extras.getString("type").orEmpty().trim().lowercase()
            if (type in RESERVED_SPECIAL_TYPES) return intent

            val imageUrl = extractImageUrlFromBundle(extras)
            if (imageUrl.isNullOrBlank()) return intent

            val cloned = Intent(intent)
            val updatedExtras = Bundle(extras)
            firstNonBlank(
                extras.getString("gcm.n.title"),
                extras.getString("gcm.notification.title")
            )?.let { updatedExtras.putString(EXTRA_FALLBACK_NOTIF_TITLE, it) }
            firstNonBlank(
                extras.getString("gcm.n.body"),
                extras.getString("gcm.notification.body")
            )?.let { updatedExtras.putString(EXTRA_FALLBACK_NOTIF_BODY, it) }
            updatedExtras.putString(EXTRA_FALLBACK_NOTIF_IMAGE, imageUrl)
            firstNonBlank(
                extras.getString("gcm.n.android_channel_id"),
                extras.getString("gcm.notification.android_channel_id")
            )?.let { updatedExtras.putString(EXTRA_FALLBACK_NOTIF_CHANNEL_ID, it) }

            // Removing the FCM display trigger routes the message to onMessageReceived in all app states
            // while still preserving FCM duplicate-ID filtering and delivery acknowledgement.
            updatedExtras.remove("gcm.n.e")
            updatedExtras.remove("gcm.notification.e")
            cloned.replaceExtras(updatedExtras)
            return cloned
        }
    }
}
