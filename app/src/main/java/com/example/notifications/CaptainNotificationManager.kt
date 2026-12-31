package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.android.gms.tasks.Tasks
import com.google.firebase.storage.FirebaseStorage
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.concurrent.TimeUnit

object CaptainNotificationManager {
    private const val TAG = "CaptainNotifManager"
    private const val PREFS_NAME = "elbatal_notifications_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val PREFIX_NOTIFIED = "notified_"

    const val CHANNEL_NEW_ORDERS_ID = "el_batal_new_orders_channel"
    const val CHANNEL_NEW_ORDERS_NAME = "الطلبات الجديدة"
    const val CHANNEL_NEW_ORDERS_BELL_ID = "el_batal_new_orders_bell_v2"
    const val CHANNEL_NEW_ORDERS_BELL_NAME = "جرس الطلبات الجديدة الواردة"
    const val CHANNEL_SHIFT_ALERTS_ID = "el_batal_shift_alerts_channel"
    const val CHANNEL_SHIFT_ALERTS_NAME = "تنبيهات الشفتات ومواعيد العمل"
    const val CHANNEL_ADMIN_INBOX_ID = "el_batal_admin_inbox_channel"
    const val CHANNEL_ADMIN_INBOX_NAME = "إشعارات الإدارة والبريد الوارد"

    const val EXTRA_NAVIGATE_TARGET = "navigate_target"
    const val EXTRA_ACCEPT_ORDER_ID = "extra_accept_order_id"
    const val EXTRA_ORDER_KEY = "extra_order_key"
    const val TARGET_DASHBOARD = "dashboard"
    const val TARGET_SHIFTS = "shifts"
    const val TARGET_INBOX = "inbox"

    fun computeOrderNotificationId(orderKey: String): Int {
        val clean = orderKey.trim().ifBlank { "default_order" }
        return 40_000 + (kotlin.math.abs(clean.hashCode()) % 10_000)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    internal fun shouldAttachFullScreenIntent(
        apiLevel: Int,
        specialAccessGranted: Boolean
    ): Boolean = apiLevel < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || specialAccessGranted

    /**
     * Full-screen notifications are restricted on Android 14+.
     * Keep the normal high-priority notification usable when special access is absent.
     */
    private fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        val granted = runCatching { manager.canUseFullScreenIntent() }.getOrDefault(false)
        return shouldAttachFullScreenIntent(Build.VERSION.SDK_INT, granted)
    }

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return@runCatching

            val soundUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val bellSoundUri = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            }.getOrNull() ?: soundUri
            val bellAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val ordersChannel = NotificationChannel(
                CHANNEL_NEW_ORDERS_ID,
                CHANNEL_NEW_ORDERS_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيه فوري عند ظهور طلب توصيل جديد للكابتن"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 180, 350)
                enableLights(true)
                setShowBadge(true)
                if (soundUri != null) setSound(soundUri, audioAttrs)
            }

            val ordersBellChannel = NotificationChannel(
                CHANNEL_NEW_ORDERS_BELL_ID,
                CHANNEL_NEW_ORDERS_BELL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "جرس متواصل وعدّاد 60 ثانية للطلبات الجديدة عند التواجد خارج التطبيق"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 350, 600, 650)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                runCatching { setBypassDnd(true) }
                if (bellSoundUri != null) setSound(bellSoundUri, bellAudioAttrs)
            }

            val shiftsChannel = NotificationChannel(
                CHANNEL_SHIFT_ALERTS_ID,
                CHANNEL_SHIFT_ALERTS_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات بداية ونهاية شفت العمل الرسمي للكابتن"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                enableLights(true)
                setShowBadge(true)
                if (soundUri != null) setSound(soundUri, audioAttrs)
            }

            val adminInboxChannel = NotificationChannel(
                CHANNEL_ADMIN_INBOX_ID,
                CHANNEL_ADMIN_INBOX_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات ورسائل الإدارة الموجهة للبريد الوارد للكابتن"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                enableLights(true)
                setShowBadge(true)
                if (soundUri != null) setSound(soundUri, audioAttrs)
            }

            manager.createNotificationChannel(ordersChannel)
            manager.createNotificationChannel(ordersBellChannel)
            manager.createNotificationChannel(shiftsChannel)
            manager.createNotificationChannel(adminInboxChannel)
        }.onFailure { e ->
            Log.w(TAG, "Non-fatal error creating notification channels: ${e.message}")
        }
    }

    private fun markIfNotNotified(
        context: Context,
        uniqueKey: String,
        dedupeWindowMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (uniqueKey.isBlank()) return true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fullKey = "$PREFIX_NOTIFIED$uniqueKey"
        val prevTimestamp = prefs.getLong(fullKey, 0L)
        if (prevTimestamp > 0L && (nowMs - prevTimestamp) < dedupeWindowMs) {
            return false
        }

        val editor = prefs.edit()
        val staleCutoff = nowMs - (7L * 24L * 3600_000L)
        for ((k, v) in prefs.all) {
            if (k.startsWith(PREFIX_NOTIFIED) && v is Long && v < staleCutoff) {
                editor.remove(k)
            }
        }
        editor.putLong(fullKey, nowMs)
        editor.apply()
        return true
    }

    @SuppressLint("MissingPermission")
    fun showNewOrderNotification(
        context: Context,
        orderKey: String,
        storeName: String,
        pickupAddress: String = "",
        deliveryAddress: String = "",
        deliveryFee: Double = 25.0,
        orderCode: String = "",
        storeLocationUrl: String = "",
        bypassDedupe: Boolean = false,
        orderId: Long = 0L,
        offerExpiresAtMs: Long = 0L,
        distanceKm: Double = 3.0,
        startContinuousBell: Boolean = true
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Skipping new-order notification: POST_NOTIFICATIONS permission not granted")
            return false
        }

        val cleanKey = orderKey.trim().ifBlank { "${storeName}_${deliveryFee.toInt()}" }
        if (!bypassDedupe && !markIfNotNotified(context, "order_$cleanKey", 6L * 3600_000L)) {
            return false
        }

        val nowMs = System.currentTimeMillis()
        val effectiveExpiresAt = if (offerExpiresAtMs > nowMs) offerExpiresAtMs else nowMs + 60_000L
        val remainingSeconds = (((effectiveExpiresAt - nowMs) + 999L) / 1000L).toInt().coerceIn(1, 60)
        val requestCode = computeOrderNotificationId(cleanKey)

        val fullScreenIntent = IncomingOrderActivity.createIntent(
            context = context,
            orderKey = cleanKey,
            orderId = orderId,
            storeName = storeName,
            pickupAddress = pickupAddress,
            deliveryAddress = deliveryAddress,
            deliveryFee = deliveryFee,
            orderCode = orderCode,
            storeLocationUrl = storeLocationUrl,
            offerExpiresAtMs = effectiveExpiresAt
        )
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            requestCode + 10_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_DASHBOARD)
            putExtra(EXTRA_ACCEPT_ORDER_ID, orderId)
            putExtra(EXTRA_ORDER_KEY, cleanKey)
        }
        val acceptPendingIntent = PendingIntent.getActivity(
            context,
            requestCode + 20_000,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeStore = storeName.ifBlank { "التاجر" }
        val feeText = "${deliveryFee.toInt()} ج.م"
        val cleanOrderCode = orderCode.trim().trimStart('#').trim()
        val summaryLine = if (cleanOrderCode.isNotBlank()) {
            "كود الطلب: $cleanOrderCode • من $safeStore • أرباح التوصيل $feeText"
        } else {
            "من $safeStore • أرباح التوصيل $feeText"
        }
        val details = buildString {
            append(summaryLine)
            if (pickupAddress.isNotBlank()) {
                append("\nالاستلام: ").append(pickupAddress)
            }
            if (deliveryAddress.isNotBlank()) {
                append("\nالتسليم: ").append(deliveryAddress)
            }
            append("\n⏱️ مهلة القبول: $remainingSeconds ثانية قبل تحويل الطلب لأقرب كابتن للتاجر")
        }

        val notificationBuilder = NotificationCompat.Builder(context, CHANNEL_NEW_ORDERS_BELL_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("طلب توصيل جديد متاح الآن! 🔔")
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            // Delivery offers are not phone calls; do not mislabel them as CATEGORY_CALL.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setWhen(effectiveExpiresAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter((effectiveExpiresAt - nowMs).coerceAtLeast(1000L))
            .setContentIntent(fullScreenPendingIntent)
            .addAction(0, "قبول الطلب الآن ($remainingSeconds ث)", acceptPendingIntent)

        if (canUseFullScreenIntent(context)) {
            notificationBuilder.setFullScreenIntent(fullScreenPendingIntent, true)
        } else {
            Log.i(TAG, "Full-screen order alert unavailable; keeping tap-to-open order notification.")
        }

        val notification = notificationBuilder.build().apply {
            flags = flags or Notification.FLAG_INSISTENT or Notification.FLAG_ONGOING_EVENT
        }

        val posted = try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting order notification: ${e.message}")
            false
        }

        if (posted && startContinuousBell) {
            IncomingOrderBellService.start(
                context = context,
                notificationId = requestCode,
                orderKey = cleanKey,
                orderId = orderId,
                storeName = safeStore,
                pickupAddress = pickupAddress,
                deliveryAddress = deliveryAddress,
                deliveryFee = deliveryFee,
                orderCode = cleanOrderCode,
                storeLocationUrl = storeLocationUrl.trim(),
                offerExpiresAtMs = effectiveExpiresAt,
                distanceKm = distanceKm
            )
        }

        return posted
    }

    fun stopIncomingOrderBell(context: Context, orderKey: String = "") {
        val activeKey = IncomingOrderBellService.activeRingingOrderKey
        if (IncomingOrderBellService.isBellActive || orderKey.isNotBlank() || activeKey.isNotBlank()) {
            IncomingOrderBellService.stop(context, orderKey)
        }
        if (orderKey.isNotBlank()) {
            val notifId = computeOrderNotificationId(orderKey)
            runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
        } else if (activeKey.isNotBlank()) {
            runCatching { NotificationManagerCompat.from(context).cancel(computeOrderNotificationId(activeKey)) }
        }
    }

    @SuppressLint("MissingPermission")
    fun showOfferExpiredTransferredNotification(
        context: Context,
        orderKey: String,
        storeName: String,
        orderCode: String = ""
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val cleanOrderCode = orderCode.trim().trimStart('#').trim()
        val label = if (cleanOrderCode.isNotBlank()) "طلب ($cleanOrderCode)" else "الطلب من $storeName"
        val body = "انتهت مهلة الـ 60 ثانية لـ $label دون قبول، وتم تحويله تلقائياً إلى أقرب كابتن للتاجر."
        val notifId = 50_000 + (kotlin.math.abs(orderKey.ifBlank { storeName }.hashCode()) % 1000)

        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_ORDERS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("تم تحويل الطلب لكابتن آخر")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun showActiveOrderCancelledNotification(
        context: Context,
        orderKey: String,
        storeName: String,
        orderCode: String = "",
        reason: String = ""
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val body = buildActiveOrderCancelledMessage(storeName, orderCode, reason)
        val notifId = 51_000 + (kotlin.math.abs(orderKey.ifBlank { storeName }.hashCode()) % 1000)

        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_ORDERS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("تم إلغاء الطلب")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun buildActiveOrderCancelledMessage(storeName: String, orderCode: String, reason: String): String {
        val cleanOrderCode = orderCode.trim().trimStart('#').trim()
        val label = if (cleanOrderCode.isNotBlank()) "الطلب ($cleanOrderCode)" else "الطلب من $storeName"
        val reasonPart = reason.trim().takeIf { it.isNotBlank() }?.let { " السبب: $it" }.orEmpty()
        return "تم إلغاء $label ولم يعد عليك توصيله.$reasonPart"
    }

    @SuppressLint("MissingPermission")
    fun showShiftReadyWindowNotification(
        context: Context,
        dayNameArabic: String,
        startFormatted: String,
        endFormatted: String,
        dedupeKey: String
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false
        if (!markIfNotNotified(context, "shift_ready_$dedupeKey", 20L * 3600_000L)) return false
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_DASHBOARD)
        }
        val notifId = 58_000 + (kotlin.math.abs(dedupeKey.hashCode()) % 5_000)
        val pendingIntent = PendingIntent.getActivity(
            context, notifId, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "شفتك سيبدأ خلال 30 دقيقة ($dayNameArabic) من $startFormatted إلى $endFormatted. افتح التطبيق واضغط «جاهز» لتأكيد حضورك."
        val notification = NotificationCompat.Builder(context, CHANNEL_SHIFT_ALERTS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("شفتك سيبدأ خلال 30 دقيقة")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting shift-ready notification: ${e.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun showShiftStartNotification(
        context: Context,
        dayNameArabic: String,
        startFormatted: String,
        endFormatted: String,
        dedupeKey: String,
        bypassDedupe: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Skipping shift-start notification: POST_NOTIFICATIONS permission not granted")
            return false
        }

        if (!bypassDedupe && !markIfNotNotified(context, "shift_start_$dedupeKey", 20L * 3600_000L)) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_SHIFTS)
        }
        val notifId = 51_000 + (kotlin.math.abs(dedupeKey.hashCode()) % 5_000)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeDay = dayNameArabic.ifBlank { "اليوم" }
        val body = "بدأ شفت عملك ($safeDay) من $startFormatted إلى $endFormatted. يمكنك الآن استقبال الطلبات."

        val notification = NotificationCompat.Builder(context, CHANNEL_SHIFT_ALERTS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("بدأ شفت عملك الآن")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting shift-start notification: ${e.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun showShiftStartOpenAppForGpsNotification(
        context: Context,
        dayNameArabic: String,
        startFormatted: String,
        endFormatted: String,
        dedupeKey: String,
        bypassDedupe: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Skipping shift-start GPS prompt notification: POST_NOTIFICATIONS permission not granted")
            return false
        }

        if (!bypassDedupe && !markIfNotNotified(context, "shift_gps_open_$dedupeKey", 20L * 3600_000L)) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_DASHBOARD)
        }
        val notifId = 54_000 + (kotlin.math.abs(dedupeKey.hashCode()) % 2_000)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeDay = dayNameArabic.ifBlank { "اليوم" }
        val body = "بدأ شفت عملك ($safeDay) من $startFormatted إلى $endFormatted. اضغط لفتح التطبيق وتفعيل تتبع الموقع GPS واستقبال الطلبات."

        val notification = NotificationCompat.Builder(context, CHANNEL_SHIFT_ALERTS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("افتح التطبيق لتفعيل GPS للشفت")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting shift-start GPS prompt notification: ${e.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun showShiftEndNotification(
        context: Context,
        dayNameArabic: String,
        endFormatted: String,
        dedupeKey: String,
        bypassDedupe: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Skipping shift-end notification: POST_NOTIFICATIONS permission not granted")
            return false
        }

        if (!bypassDedupe && !markIfNotNotified(context, "shift_end_$dedupeKey", 20L * 3600_000L)) {
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_SHIFTS)
        }
        val notifId = 56_000 + (kotlin.math.abs(dedupeKey.hashCode()) % 5_000)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeDay = dayNameArabic.ifBlank { "اليوم" }
        val body = "انتهى شفت عملك ($safeDay) الساعة $endFormatted. تم إيقاف إسناد الطلبات الجديدة تلقائياً."

        val notification = NotificationCompat.Builder(context, CHANNEL_SHIFT_ALERTS_ID)
            .setSmallIcon(resolveNotificationIcon())
            .setContentTitle("انتهى شفت عملك اليوم")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting shift-end notification: ${e.message}")
            false
        }
    }

    fun saveFcmToken(context: Context, token: String) {
        if (token.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getSavedFcmToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun clearNotificationState(context: Context) {
        stopIncomingOrderBell(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        try {
            NotificationManagerCompat.from(context).cancelAll()
        } catch (_: Exception) {}
    }

    private const val IMAGE_CONNECT_TIMEOUT_MS = 4_000
    private const val IMAGE_READ_TIMEOUT_MS = 5_000
    private const val IMAGE_TOTAL_TIMEOUT_MS = 8_000L
    private const val STORAGE_URL_TIMEOUT_SECONDS = 6L
    private const val MAX_IMAGE_DOWNLOAD_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    private const val MAX_NOTIFICATION_IMAGE_DIMENSION_PX = 720
    private const val MAX_IMAGE_REDIRECTS = 3

    internal var allowLoopbackHttpForTesting: Boolean = false
    internal var imageTotalTimeoutMs: Long = IMAGE_TOTAL_TIMEOUT_MS

    internal var firebaseStorageBytesLoader: (String) -> ByteArray? = { storageRefOrPath ->
        runCatching {
            val storage = FirebaseStorage.getInstance()
            val ref = if (storageRefOrPath.startsWith("gs://", ignoreCase = true)) {
                storage.getReferenceFromUrl(storageRefOrPath)
            } else {
                storage.reference.child(storageRefOrPath.trimStart('/'))
            }
            Tasks.await(
                ref.getBytes(MAX_IMAGE_DOWNLOAD_BYTES.toLong()),
                STORAGE_URL_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )
        }.onFailure { e ->
            Log.w(TAG, "Failed to load Firebase Storage notification image (${e.javaClass.simpleName})")
        }.getOrNull()
    }

    private fun isBlockedPrivateOrLoopbackHost(host: String): Boolean {
        val lower = host.lowercase().trim('[', ']')
        if (lower == "localhost" || lower.endsWith(".localhost") || lower == "0.0.0.0" || lower == "::1") {
            return true
        }
        // Only check numeric IP literals without triggering blocking DNS lookups
        val isIpLiteral = lower.all { it in '0'..'9' || it == '.' } || lower.contains(':')
        if (!isIpLiteral) return false
        return runCatching {
            val addr = InetAddress.getByName(lower)
            addr.isAnyLocalAddress ||
                addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress
        }.getOrDefault(true)
    }

    fun isSafeNotificationImageHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            if (host.isBlank()) return false
            when (scheme) {
                "https" -> !isBlockedPrivateOrLoopbackHost(host)
                "http" -> allowLoopbackHttpForTesting && (host == "127.0.0.1" || host == "localhost")
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun isFirebaseStorageReferencePath(trimmed: String): Boolean {
        if (trimmed.startsWith("gs://", ignoreCase = true)) return true
        val hasScheme = trimmed.contains("://") ||
            trimmed.startsWith("content:", ignoreCase = true) ||
            trimmed.startsWith("file:", ignoreCase = true) ||
            trimmed.startsWith("javascript:", ignoreCase = true)
        return !hasScheme && !trimmed.contains("..") && trimmed.contains("/")
    }

    fun downloadNotificationImage(rawImageRef: String?): Bitmap? {
        val trimmed = rawImageRef?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        if (isFirebaseStorageReferencePath(trimmed)) {
            val bytes = runCatching { firebaseStorageBytesLoader(trimmed) }.getOrNull() ?: return null
            if (bytes.size > MAX_IMAGE_DOWNLOAD_BYTES) return null
            return decodeSampledNotificationBitmap(bytes)
        }

        if (!isSafeNotificationImageHttpUrl(trimmed)) return null
        val deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(imageTotalTimeoutMs.coerceAtLeast(100L))
        return try {
            var currentUrl = trimmed
            var redirects = 0
            while (redirects <= MAX_IMAGE_REDIRECTS) {
                val remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime())
                if (remainingMs <= 0L) {
                    Log.w(TAG, "Notification image download exceeded total timeout budget")
                    return null
                }
                if (!isSafeNotificationImageHttpUrl(currentUrl)) return null
                val connection = (URL(currentUrl).openConnection() as? HttpURLConnection) ?: return null
                try {
                    connection.connectTimeout = minOf(IMAGE_CONNECT_TIMEOUT_MS.toLong(), remainingMs).toInt().coerceAtLeast(1)
                    connection.readTimeout = minOf(IMAGE_READ_TIMEOUT_MS.toLong(), remainingMs).toInt().coerceAtLeast(1)
                    connection.instanceFollowRedirects = false
                    connection.doInput = true
                    connection.requestMethod = "GET"
                    connection.connect()

                    val code = connection.responseCode
                    if (code in 300..399) {
                        val location = connection.getHeaderField("Location")?.trim().orEmpty()
                        if (location.isBlank()) return null
                        currentUrl = URI(currentUrl).resolve(location).toString()
                        redirects++
                        continue
                    }

                    if (code !in 200..299) {
                        Log.w(TAG, "Notification image download failed with HTTP $code")
                        return null
                    }

                    val contentLength = connection.contentLengthLong
                    if (contentLength > MAX_IMAGE_DOWNLOAD_BYTES) {
                        Log.w(TAG, "Notification image exceeds max size limit")
                        return null
                    }

                    val bytes = connection.inputStream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var totalRead = 0
                        while (true) {
                            if (System.nanoTime() >= deadlineNanos) {
                                Log.w(TAG, "Notification image stream exceeded total timeout budget")
                                return null
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_IMAGE_DOWNLOAD_BYTES) {
                                Log.w(TAG, "Notification image stream exceeded max size limit")
                                return null
                            }
                            output.write(buffer, 0, read)
                        }
                        output.toByteArray()
                    }
                    return decodeSampledNotificationBitmap(bytes)
                } finally {
                    connection.disconnect()
                }
            }
            null
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to download notification image (${t.javaClass.simpleName})")
            null
        }
    }

    private fun hasValidImageHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        // PNG: 89 50 4E 47
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
        // JPEG: FF D8 FF
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
        // GIF: 47 49 46 38
        if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return true
        // BMP: 42 4D
        if (b0 == 0x42 && b1 == 0x4D) return true
        // WebP: RIFF....WEBP
        if (bytes.size >= 12 &&
            b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            (bytes[8].toInt() and 0xFF) == 0x57 &&
            (bytes[9].toInt() and 0xFF) == 0x45 &&
            (bytes[10].toInt() and 0xFF) == 0x42 &&
            (bytes[11].toInt() and 0xFF) == 0x50
        ) return true
        // HEIF / AVIF: ....ftyp
        if (bytes.size >= 12 &&
            (bytes[4].toInt() and 0xFF) == 0x66 &&
            (bytes[5].toInt() and 0xFF) == 0x74 &&
            (bytes[6].toInt() and 0xFF) == 0x79 &&
            (bytes[7].toInt() and 0xFF) == 0x70
        ) return true
        return false
    }

    internal fun decodeSampledNotificationBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty() || !hasValidImageHeader(bytes)) return null
        return try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)
            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            var sampleSize = 1
            while ((srcWidth / sampleSize) > MAX_NOTIFICATION_IMAGE_DIMENSION_PX * 2 ||
                (srcHeight / sampleSize) > MAX_NOTIFICATION_IMAGE_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions) ?: return null
            val maxDim = maxOf(decoded.width, decoded.height)
            if (maxDim <= MAX_NOTIFICATION_IMAGE_DIMENSION_PX) {
                return decoded
            }
            val scale = MAX_NOTIFICATION_IMAGE_DIMENSION_PX.toFloat() / maxDim.toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to decode notification image bitmap (${t.javaClass.simpleName})")
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun showGeneralNotification(
        context: Context,
        title: String,
        body: String,
        imageBitmap: Bitmap? = null,
        notificationKey: String = "",
        preferredChannelId: String? = null,
        bypassDedupe: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Skipping general notification: POST_NOTIFICATIONS permission not granted")
            return false
        }

        val cleanKey = notificationKey.trim()
        if (!bypassDedupe && cleanKey.isNotBlank() &&
            !markIfNotNotified(context, "general_$cleanKey", 3600_000L)
        ) {
            return false
        }

        val safeTitle = title.trim().ifBlank { context.getString(R.string.app_name) }
        val safeBody = body.trim()
        val resolvedChannelId = when (preferredChannelId?.trim()) {
            CHANNEL_ADMIN_INBOX_ID -> CHANNEL_ADMIN_INBOX_ID
            CHANNEL_SHIFT_ALERTS_ID -> CHANNEL_SHIFT_ALERTS_ID
            CHANNEL_NEW_ORDERS_ID -> CHANNEL_NEW_ORDERS_ID
            else -> CHANNEL_NEW_ORDERS_ID
        }

        val notifSeed = cleanKey.ifBlank { "${safeTitle}_${safeBody}_${System.currentTimeMillis()}" }
        val notifId = 60_000 + (kotlin.math.abs(notifSeed.hashCode()) % 10_000)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TARGET, TARGET_INBOX)
            if (cleanKey.isNotBlank()) {
                putExtra("notificationId", cleanKey)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun buildNotification(bitmap: Bitmap?): Notification {
            val builder = NotificationCompat.Builder(context, resolvedChannelId)
                .setSmallIcon(resolveNotificationIcon())
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            if (bitmap != null) {
                builder.setLargeIcon(bitmap)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(bitmap)
                        .bigLargeIcon(null as Bitmap?)
                        .setBigContentTitle(safeTitle)
                        .setSummaryText(safeBody)
                )
            } else {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            }
            return builder.build()
        }

        return try {
            NotificationManagerCompat.from(context).notify(notifId, buildNotification(imageBitmap))
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting general notification: ${e.message}")
            false
        } catch (e: RuntimeException) {
            // Fallback to text-only notification if posting with large bitmap fails (e.g. Binder limit)
            if (imageBitmap != null) {
                Log.w(TAG, "Retrying general notification without image after error: ${e.message}")
                try {
                    NotificationManagerCompat.from(context).notify(notifId, buildNotification(null))
                    true
                } catch (_: Throwable) {
                    false
                }
            } else {
                false
            }
        }
    }

    private fun resolveNotificationIcon(): Int {
        return try {
            R.drawable.ic_notification_captain
        } catch (_: Exception) {
            android.R.drawable.ic_dialog_info
        }
    }
}
