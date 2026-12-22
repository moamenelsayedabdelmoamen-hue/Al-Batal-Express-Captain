package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.CaptainEntity
import com.example.data.ShiftEntity
import com.example.data.ShiftManager
import com.example.notifications.CaptainFirebaseMessagingService
import com.example.notifications.CaptainNotificationManager
import com.google.firebase.messaging.RemoteMessage
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminNotificationBigPictureTest {

    private lateinit var appContext: Application
    private lateinit var notificationManager: NotificationManager
    private lateinit var defaultImageLoader: (String?) -> Bitmap?
    private lateinit var defaultStorageBytesLoader: (String) -> ByteArray?
    private var defaultHardTimeoutMs: Long = CaptainFirebaseMessagingService.DEFAULT_IMAGE_LOAD_HARD_TIMEOUT_MS
    private var defaultTotalTimeoutMs: Long = 8_000L
    private var localServer: HttpServer? = null

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        defaultImageLoader = CaptainFirebaseMessagingService.imageLoader
        defaultStorageBytesLoader = CaptainNotificationManager.firebaseStorageBytesLoader
        defaultHardTimeoutMs = CaptainFirebaseMessagingService.imageLoadHardTimeoutMs
        defaultTotalTimeoutMs = CaptainNotificationManager.imageTotalTimeoutMs
        CaptainNotificationManager.allowLoopbackHttpForTesting = false
        CaptainNotificationManager.clearNotificationState(appContext)
        notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
        Shadows.shadowOf(appContext).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        CaptainFirebaseMessagingService.imageLoader = defaultImageLoader
        CaptainFirebaseMessagingService.imageLoadHardTimeoutMs = defaultHardTimeoutMs
        CaptainNotificationManager.firebaseStorageBytesLoader = defaultStorageBytesLoader
        CaptainNotificationManager.imageTotalTimeoutMs = defaultTotalTimeoutMs
        CaptainNotificationManager.allowLoopbackHttpForTesting = false
        localServer?.stop(0)
        localServer = null
        CaptainNotificationManager.clearNotificationState(appContext)
        notificationManager.cancelAll()
    }

    private fun seedLoggedInCaptain(
        uid: String = "cap_test_notif",
        isOnline: Boolean = true,
        status: String = "active"
    ) {
        val db = AppDatabase.getDatabase(appContext)
        runBlocking {
            db.captainDao().insertOrUpdate(
                CaptainEntity(
                    id = 1,
                    uid = uid,
                    fullName = "كابتن اختبار",
                    phoneNumber = "01011112222",
                    email = "cap@test.com",
                    isLoggedIn = true,
                    isOnline = isOnline,
                    status = status
                )
            )
        }
    }

    private fun createTestPngBytes(width: Int, height: Int, color: Int = Color.RED): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun startLocalImageServer(
        pngBytes: ByteArray? = null,
        statusCode: Int = 200,
        bodyBytes: ByteArray? = null,
        delayMs: Long = 0L
    ): String {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/banner.png") { exchange ->
            if (delayMs > 0L) {
                try {
                    Thread.sleep(delayMs)
                } catch (_: InterruptedException) {
                    return@createContext
                }
            }
            val responseBytes = bodyBytes ?: pngBytes ?: ByteArray(0)
            if (statusCode in 200..299 && pngBytes != null) {
                exchange.responseHeaders.add("Content-Type", "image/png")
            }
            exchange.sendResponseHeaders(statusCode, responseBytes.size.toLong())
            exchange.responseBody.use { it.write(responseBytes) }
        }
        server.start()
        localServer = server
        return "http://127.0.0.1:${server.address.port}/banner.png"
    }

    @Test
    fun `1_notificationWithImage_usesBigPictureStyleAndPreservesTitleBodyIconAndChannel`() {
        val bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.YELLOW)
        }

        val posted = CaptainNotificationManager.showGeneralNotification(
            context = appContext,
            title = "عرض خاص للكباتن",
            body = "مكافأة إضافية عند إتمام 10 طلبات اليوم",
            imageBitmap = bitmap,
            notificationKey = "admin_msg_big_pic_1"
        )

        assertTrue(posted)
        val notifications = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)

        val notif = notifications.first()
        assertEquals(CaptainNotificationManager.CHANNEL_NEW_ORDERS_ID, notif.channelId)
        assertEquals("عرض خاص للكباتن", notif.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("مكافأة إضافية عند إتمام 10 طلبات اليوم", notif.extras.getString(Notification.EXTRA_TEXT))
        assertEquals("عرض خاص للكباتن", notif.extras.getString(Notification.EXTRA_TITLE_BIG))
        assertEquals("مكافأة إضافية عند إتمام 10 طلبات اليوم", notif.extras.getString(Notification.EXTRA_SUMMARY_TEXT))
        val template = notif.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        assertTrue("Expected BigPictureStyle template, got: $template", template.contains("BigPictureStyle"))
        val hasPicture = notif.extras.containsKey(Notification.EXTRA_PICTURE) ||
            notif.extras.containsKey(Notification.EXTRA_PICTURE_ICON)
        assertTrue("Expected BigPictureStyle bitmap/icon extra to be set", hasPicture)
    }

    @Test
    fun `2_notificationWithoutImage_postsNormalBigTextNotificationWithoutCallingLoader`() {
        seedLoggedInCaptain()
        val loaderCalls = AtomicInteger(0)
        CaptainFirebaseMessagingService.imageLoader = {
            loaderCalls.incrementAndGet()
            null
        }
        val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()

        val textOnlyBundle = Bundle().apply {
            putString("google.message_id", "fcm_text_only_1")
            putString("title", "تنبيه إداري")
            putString("body", "يرجى تحديث بيانات المركبة من الملف الشخصي")
        }
        service.onMessageReceived(RemoteMessage(textOnlyBundle))

        assertEquals(0, loaderCalls.get())
        val notifications = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
        val notif = notifications.first()
        assertEquals("تنبيه إداري", notif.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("يرجى تحديث بيانات المركبة من الملف الشخصي", notif.extras.getString(Notification.EXTRA_TEXT))
        assertTrue(notif.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().contains("BigTextStyle"))
        assertFalse(notif.extras.containsKey(Notification.EXTRA_PICTURE))
    }

    @Test
    fun `3_imageDownloadFailure_fallsBackToTextNotificationWithoutCrashing`() {
        seedLoggedInCaptain()
        val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()
        CaptainFirebaseMessagingService.imageLoader = { throw RuntimeException("Simulated network failure") }

        val bundle = Bundle().apply {
            putString("google.message_id", "fcm_failed_img_1")
            putString("title", "إشعار هام")
            putString("body", "النص يظهر حتى لو فشل تحميل الصورة")
            putString("imageUrl", "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/missing.jpg?alt=media")
        }
        service.onMessageReceived(RemoteMessage(bundle))

        val notifications = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
        val notif = notifications.first()
        assertEquals("إشعار هام", notif.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("النص يظهر حتى لو فشل تحميل الصورة", notif.extras.getString(Notification.EXTRA_TEXT))
        assertTrue(notif.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().contains("BigTextStyle"))
    }

    @Test
    fun `4_slowInternet_respectsHardTimeoutAndStillShowsTextNotificationQuickly`() {
        seedLoggedInCaptain()
        val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()

        // 4a. Slow blocking image loader must not stall onMessageReceived past hard timeout
        CaptainFirebaseMessagingService.imageLoadHardTimeoutMs = 250L
        CaptainFirebaseMessagingService.imageLoader = {
            Thread.sleep(2_500L)
            Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        }

        val startMs = System.currentTimeMillis()
        val slowBundle = Bundle().apply {
            putString("google.message_id", "fcm_slow_net_1")
            putString("title", "تنبيه مع شبكة بطيئة")
            putString("body", "يجب أن يصل الإشعار النصي دون انتظار طويل")
            putString("imageUrl", "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/slow.jpg?alt=media")
        }
        service.onMessageReceived(RemoteMessage(slowBundle))
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Expected fast timeout fallback (< 1500ms), took ${elapsedMs}ms", elapsedMs < 1_500L)
        val notifications = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
        assertEquals("تنبيه مع شبكة بطيئة", notifications.first().extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notifications.first().extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().contains("BigTextStyle"))

        // 4b. Slow HTTP server exceeding downloadNotificationImage total timeout returns null cleanly
        CaptainNotificationManager.allowLoopbackHttpForTesting = true
        CaptainNotificationManager.imageTotalTimeoutMs = 250L
        val slowUrl = startLocalImageServer(
            pngBytes = createTestPngBytes(200, 200, Color.MAGENTA),
            delayMs = 1_500L
        )
        val httpStart = System.currentTimeMillis()
        val result = CaptainNotificationManager.downloadNotificationImage(slowUrl)
        val httpElapsed = System.currentTimeMillis() - httpStart
        assertNull(result)
        assertTrue("Expected HTTP download timeout (< 1500ms), took ${httpElapsed}ms", httpElapsed < 1_500L)
    }

    @Test
    fun `5_duplicateNotification_isDeduplicatedAndHandleIntentPreventsDoubleSystemTrayPosting`() {
        seedLoggedInCaptain()
        val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()
        CaptainFirebaseMessagingService.imageLoader = {
            Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        }

        // 5a. Background/closed notification+data payload with imageUrl has gcm.n.e stripped so DisplayNotification does not double-post
        val bgIntent = Intent("com.google.android.c2dm.intent.RECEIVE").apply {
            putExtra("gcm.n.e", "1")
            putExtra("gcm.n.title", "تعميم هام")
            putExtra("gcm.n.body", "شاهد تفاصيل المكافأة الجديدة")
            putExtra("imageUrl", "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/notifications%2Fpromo.jpg?alt=media")
            putExtra("google.message_id", "msg_dedupe_001")
        }
        val prepared = CaptainFirebaseMessagingService.prepareIntentForImageNotification(bgIntent)
        val preparedExtras = prepared.extras!!
        assertNull(preparedExtras.getString("gcm.n.e"))
        assertEquals("تعميم هام", preparedExtras.getString(CaptainFirebaseMessagingService.EXTRA_FALLBACK_NOTIF_TITLE))
        assertEquals("شاهد تفاصيل المكافأة الجديدة", preparedExtras.getString(CaptainFirebaseMessagingService.EXTRA_FALLBACK_NOTIF_BODY))

        // Deliver the prepared RemoteMessage TWICE with the same message_id -> only ONE notification posted
        service.onMessageReceived(RemoteMessage(Bundle(preparedExtras)))
        service.onMessageReceived(RemoteMessage(Bundle(preparedExtras)))

        val notifications = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals("Duplicate delivery with same message_id must only post once", 1, notifications.size)
        assertTrue(notifications.first().extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().contains("BigPictureStyle"))
    }

    @Test
    fun `6_orderAndShiftFcmNotifications_continueWorkingUnaffected`() {
        seedLoggedInCaptain(uid = "cap_orders_shifts", isOnline = true, status = "active")
        val db = AppDatabase.getDatabase(appContext)
        val todayDow = Calendar.getInstance(ShiftManager.CAIRO_TIME_ZONE).get(Calendar.DAY_OF_WEEK)
        runBlocking {
            db.shiftDao().atomicReplaceCaptainShifts(
                "cap_orders_shifts",
                listOf(
                    ShiftEntity(
                        id = "cap_orders_shifts_today",
                        captainUid = "cap_orders_shifts",
                        dayOfWeek = todayDow,
                        dayNameArabic = "اليوم",
                        startTime = "00:00",
                        endTime = "23:59",
                        isDayOff = false
                    )
                )
            )
        }

        // Verify handleIntent leaves new_order, shift_start, shift_end, and text-only notification intents untouched
        for (specialType in listOf("new_order", "order_offer", "shift_start", "shift_end")) {
            val specialIntent = Intent("com.google.android.c2dm.intent.RECEIVE").apply {
                putExtra("gcm.n.e", "1")
                putExtra("type", specialType)
                putExtra("imageUrl", "https://firebasestorage.googleapis.com/v0/b/bucket/o/img.png?alt=media")
            }
            assertSame(specialIntent, CaptainFirebaseMessagingService.prepareIntentForImageNotification(specialIntent))
        }

        val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()

        // Shift start push works identically
        service.onMessageReceived(
            RemoteMessage(
                Bundle().apply {
                    putString("type", "shift_start")
                    putString("dayNameArabic", "الأحد")
                    putString("startFormatted", "10:00 ص")
                    putString("endFormatted", "6:00 م")
                    putString("dedupeKey", "shift_start_test_1")
                }
            )
        )

        // Shift end push works identically
        service.onMessageReceived(
            RemoteMessage(
                Bundle().apply {
                    putString("type", "shift_end")
                    putString("dayNameArabic", "الأحد")
                    putString("endFormatted", "6:00 م")
                    putString("dedupeKey", "shift_end_test_1")
                }
            )
        )

        // New order push works identically
        service.onMessageReceived(
            RemoteMessage(
                Bundle().apply {
                    putString("type", "new_order")
                    putString("orderId", "ord_fcm_keep_1")
                    putString("storeName", "مطعم البطل")
                    putString("pickupAddress", "وسط البلد")
                    putString("deliveryAddress", "المعادي")
                    putString("deliveryFee", "40")
                    putString("orderCode", "BT-900")
                }
            )
        )

        val titles = Shadows.shadowOf(notificationManager).allNotifications
            .map { it.extras.getString(Notification.EXTRA_TITLE).orEmpty() }
        assertTrue("Expected shift start notification", titles.any { it.contains("بدأ شفت عملك") })
        assertTrue("Expected shift end notification", titles.any { it.contains("انتهى شفت عملك") })
        assertTrue("Expected new order notification", titles.any { it.contains("طلب توصيل جديد") })
    }

    @Test
    fun `7_security_urlValidationBlocksCleartextPrivateAndLoopbackInProductionAndDownloadsValidImages`() {
        // Production default (allowLoopbackHttpForTesting = false): ONLY public HTTPS allowed
        assertTrue(
            CaptainNotificationManager.isSafeNotificationImageHttpUrl(
                "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/notifications%2Fpromo.jpg?alt=media"
            )
        )
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("http://127.0.0.1:8080/a.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("http://localhost/a.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("https://127.0.0.1/a.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("https://10.0.0.5/a.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("https://192.168.1.1/a.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("http://example.com/insecure.png"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("file:///etc/passwd"))
        assertFalse(CaptainNotificationManager.isSafeNotificationImageHttpUrl("javascript:alert(1)"))

        // Authenticated Firebase Storage bytes loader works for gs:// and relative paths without downloadUrl
        val largePng = createTestPngBytes(1440, 720, Color.BLUE)
        CaptainNotificationManager.firebaseStorageBytesLoader = { largePng }
        val fromGs = CaptainNotificationManager.downloadNotificationImage("gs://el-batal-express-956ae.firebasestorage.app/notifications/banner.png")
        val fromRelative = CaptainNotificationManager.downloadNotificationImage("notifications/banner.png")
        assertNotNull(fromGs)
        assertNotNull(fromRelative)
        assertTrue(fromGs!!.width <= 720 && fromGs.height <= 720)

        // Enable local HTTP loopback ONLY for testing actual HTTP download, downsampling, 404, and corrupt bytes
        CaptainNotificationManager.allowLoopbackHttpForTesting = true
        val okUrl = startLocalImageServer(pngBytes = largePng, statusCode = 200)
        val downloaded = CaptainNotificationManager.downloadNotificationImage(okUrl)
        assertNotNull(downloaded)
        assertTrue(downloaded!!.width <= 720 && downloaded.height <= 720)

        localServer?.stop(0)
        val errorUrl = startLocalImageServer(statusCode = 404, bodyBytes = "Not Found".toByteArray())
        assertNull(CaptainNotificationManager.downloadNotificationImage(errorUrl))

        localServer?.stop(0)
        val corruptUrl = startLocalImageServer(statusCode = 200, bodyBytes = "<html>not-an-image</html>".toByteArray())
        assertNull(CaptainNotificationManager.downloadNotificationImage(corruptUrl))
    }
}
