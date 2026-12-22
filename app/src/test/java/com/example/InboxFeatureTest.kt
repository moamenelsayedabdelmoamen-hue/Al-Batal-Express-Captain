package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AuthUserSnapshot
import com.example.data.CaptainAuthBackendPort
import com.example.data.CaptainEntity
import com.example.data.CaptainRepository
import com.example.data.InboxManager
import com.example.data.InboxMessageEntity
import com.example.data.InboxTargetType
import com.example.data.storage.AuthUidProvider
import com.example.data.storage.FirebaseStorageRepository
import com.example.data.storage.NetworkConnectivityChecker
import com.example.data.storage.StorageGateway
import com.example.notifications.CaptainFirebaseMessagingService
import com.example.notifications.CaptainNotificationManager
import com.example.ui.CaptainViewModel
import com.example.ui.components.LocalStorageRepository
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ElBatalTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InboxFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private var appDb: AppDatabase? = null

    private class FakeCaptainAuthBackend(private var activeUid: String) : CaptainAuthBackendPort {
        override fun currentUser(): AuthUserSnapshot? = AuthUserSnapshot(
            uid = activeUid,
            email = "$activeUid@elbatal.com",
            isEmailVerified = true
        )
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): AuthUserSnapshot =
            error("unused")
        override suspend fun sendEmailVerification() {}
        override suspend fun reloadCurrentUser(): AuthUserSnapshot? = currentUser()
        override suspend fun updateDisplayName(displayName: String) {}
        override suspend fun signInWithEmailAndPassword(email: String, password: String): AuthUserSnapshot =
            error("unused")
        override fun signOut() { activeUid = "" }
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun createCaptainDoc(uid: String, data: Map<String, Any>) {}
        override suspend fun getCaptainDoc(uid: String): Map<String, Any?>? = null
        override suspend fun updateCaptainDoc(uid: String, data: Map<String, Any>) {}
        override suspend fun queryCaptainEmailByPhoneVariants(
            variants: List<String>,
            numericVariants: List<Long>,
            normalizedLocal: String
        ): String? = null
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "inbox_feature_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()
    }

    @After
    fun tearDown() {
        appDb?.close()
        appDb = null
        if (dbFile.exists()) dbFile.delete()
        File("${dbFile.absolutePath}-wal").delete()
        File("${dbFile.absolutePath}-shm").delete()
    }

    private fun openDiskDb(): AppDatabase {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        appDb = db
        return db
    }

    private fun createRepo(db: AppDatabase, uid: String): CaptainRepository {
        return CaptainRepository(
            captainDao = db.captainDao(),
            orderDao = db.orderDao(),
            shiftDao = db.shiftDao(),
            context = context,
            authBackendOverride = FakeCaptainAuthBackend(uid),
            inboxDaoOverride = db.inboxDao()
        )
    }

    @Test
    fun specificCaptainNotificationAppearsInInboxOnlyForTargetCaptain() = runTest {
        val db = openDiskDb()
        val alphaUid = "cap_alpha"
        val betaUid = "cap_beta"
        val repoAlpha = createRepo(db, alphaUid)

        // Private admin notification targeted strictly to cap_alpha
        repoAlpha.ingestFirestoreInboxDocs(
            captainUid = alphaUid,
            sourceCollection = "notifications",
            docs = listOf(
                Triple(
                    "notif_private_alpha_1",
                    "notifications/notif_private_alpha_1",
                    mapOf(
                        "title" to "مكافأة أداء أسبوعية",
                        "body" to "تم إضافة حافز التميز لحسابك هذا الأسبوع.",
                        "captainId" to alphaUid,
                        "createdAt" to 1_765_000_000_000L
                    )
                ),
                // Private notification belonging to another captain (cap_beta)
                Triple(
                    "notif_private_beta_1",
                    "notifications/notif_private_beta_1",
                    mapOf(
                        "title" to "تنبيه خاص بكابتن آخر",
                        "body" to "رسالة سرية لا يجب أن تظهر لألفا.",
                        "captainId" to betaUid,
                        "createdAt" to 1_765_000_050_000L
                    )
                )
            ),
            implicitCaptainPrivate = false
        )

        val alphaMessages = db.inboxDao().getInboxMessagesFlow(alphaUid).first()
        assertEquals(1, alphaMessages.size)
        assertEquals("notif_private_alpha_1", alphaMessages[0].sourceMessageId)
        assertEquals("مكافأة أداء أسبوعية", alphaMessages[0].title)
        assertFalse(alphaMessages[0].isRead)

        // Ensure cap_beta cannot read cap_alpha's private message either
        val betaMessages = db.inboxDao().getInboxMessagesFlow(betaUid).first()
        assertEquals(0, betaMessages.size)
        assertNull(
            InboxManager.fromFirestoreDocument(
                docId = "notif_private_alpha_1",
                docPath = "notifications/notif_private_alpha_1",
                sourceCollection = "notifications",
                data = mapOf("title" to "x", "body" to "y", "captainId" to alphaUid),
                currentUid = betaUid
            )
        )
    }

    @Test
    fun broadcastNotificationAppearsForAllCaptainsWithIndependentReadState() = runTest {
        val db = openDiskDb()
        val dao = db.inboxDao()
        val broadcastDoc = Triple(
            "broadcast_ramadan_1",
            "notifications/broadcast_ramadan_1",
            mapOf(
                "title" to "تحديث ساعات الذروة",
                "message" to "تعديل مواعيد الذروة لجميع الكباتن بداية من غد.",
                "targetType" to "all",
                "createdAt" to 1_765_100_000_000L
            )
        )

        val alphaEntity = InboxManager.fromFirestoreDocument(
            docId = broadcastDoc.first,
            docPath = broadcastDoc.second,
            sourceCollection = "broadcast",
            data = broadcastDoc.third,
            currentUid = "cap_alpha"
        )
        val betaEntity = InboxManager.fromFirestoreDocument(
            docId = broadcastDoc.first,
            docPath = broadcastDoc.second,
            sourceCollection = "broadcast",
            data = broadcastDoc.third,
            currentUid = "cap_beta"
        )
        assertNotNull(alphaEntity)
        assertNotNull(betaEntity)
        dao.upsertPreserveReadState(alphaEntity!!)
        dao.upsertPreserveReadState(betaEntity!!)

        assertEquals(1, dao.getUnreadCountFlow("cap_alpha").first())
        assertEquals(1, dao.getUnreadCountFlow("cap_beta").first())

        // Alpha marks read; Beta's unread status MUST stay untouched
        dao.markAsRead(alphaEntity.id, "cap_alpha", 1_765_100_100_000L)
        assertEquals(0, dao.getUnreadCountFlow("cap_alpha").first())
        assertEquals(1, dao.getUnreadCountFlow("cap_beta").first())
        assertTrue(dao.getById(alphaEntity.id)?.isRead == true)
        assertFalse(dao.getById(betaEntity.id)?.isRead == true)
    }

    @Test
    fun openingMessageUpdatesBadgeRemovesNewHighlightKeepsMessageAndPersistsAcrossRestart() {
        val uid = "cap_ui_1"
        val db1 = openDiskDb()
        val dao1 = db1.inboxDao()
        val repo1 = createRepo(db1, uid)

        runBlocking {
            dao1.upsertPreserveReadState(
                InboxMessageEntity(
                    id = InboxManager.buildScopedRecordId(uid, "m1"),
                    sourceMessageId = "m1",
                    ownerCaptainUid = uid,
                    title = "إشعار إداري عاجل",
                    body = "يرجى مراجعة تحديث التعليمات الجديدة قبل بدء الشفت.",
                    targetType = InboxTargetType.CAPTAIN,
                    createdAtMs = 1_765_200_000_000L,
                    isRead = false
                )
            )
            dao1.upsertPreserveReadState(
                InboxMessageEntity(
                    id = InboxManager.buildScopedRecordId(uid, "m2"),
                    sourceMessageId = "m2",
                    ownerCaptainUid = uid,
                    title = "إعلان عام",
                    body = "تحديثات النظام تعمل بنجاح.",
                    targetType = InboxTargetType.ALL,
                    createdAtMs = 1_765_150_000_000L,
                    isRead = false
                )
            )
        }

        composeTestRule.setContent {
            val messages by dao1.getInboxMessagesFlow(uid).collectAsState(initial = emptyList())
            val unread by dao1.getUnreadCountFlow(uid).collectAsState(initial = 0)
            var showInbox by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            ElBatalTheme {
                if (showInbox) {
                    InboxScreen(
                        messages = messages,
                        unreadCount = unread,
                        onMarkAsRead = { msgId ->
                            runBlocking {
                                dao1.markAsRead(msgId, uid, System.currentTimeMillis())
                            }
                        },
                        onNavigateBack = { showInbox = false }
                    )
                } else {
                    ProfileScreen(
                        captain = CaptainEntity(uid = uid, fullName = "كابتن طارق", phoneNumber = "01012345678"),
                        unreadInboxCount = unread,
                        onOpenInbox = { showInbox = true },
                        initialExpandedSections = emptySet(),
                        onLogout = {}
                    )
                }
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("profile_inbox_unread_badge", useUnmergedTree = true).assertExists()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("profile_menu_inbox")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_inbox_unread_badge", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("2")
        composeTestRule.onNodeWithTag("profile_menu_notifications").performScrollTo().assertIsDisplayed()

        // Navigate into InboxScreen by clicking "البريد الوارد" in ProfileScreen
        composeTestRule.onNodeWithTag("profile_menu_inbox").performScrollTo().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_item_m1").assertExists()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("inbox_unread_summary").assertTextContains("2 غير مقروءة")
        composeTestRule.onNodeWithTag("inbox_item_new_badge_m1", useUnmergedTree = true).assertIsDisplayed()

        // Click m1 -> opens full detail dialog AND marks m1 read immediately
        composeTestRule.onNodeWithTag("inbox_item_m1").performClick()
        composeTestRule.onNodeWithTag("inbox_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_detail_body")
            .assertIsDisplayed()
            .assertTextContains("يرجى مراجعة تحديث التعليمات الجديدة قبل بدء الشفت.")
        composeTestRule.onNodeWithTag("inbox_detail_close_button").performClick()

        // Unread count drops to 1; m1 stays in list with read badge instead of new badge
        composeTestRule.onNodeWithTag("inbox_unread_summary").assertTextContains("1 غير مقروءة")
        composeTestRule.onNodeWithTag("inbox_item_m1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_item_new_badge_m1", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("inbox_item_read_badge_m1", useUnmergedTree = true).assertIsDisplayed()

        // Live arrival of a 3rd message via FCM/Firestore while Inbox is open updates UI immediately
        runBlocking {
            val liveFcm = InboxManager.fromFcmPayload(
                currentUid = uid,
                remoteMessageId = "m3_live",
                data = mapOf("title" to "رسالة فورية جديدة", "body" to "وصلت الآن دون إعادة تشغيل التطبيق."),
                notifTitle = "رسالة فورية جديدة",
                notifBody = "وصلت الآن دون إعادة تشغيل التطبيق.",
                imageUrl = null
            )!!
            dao1.upsertPreserveReadState(liveFcm)
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_item_m3_live").assertExists()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("inbox_item_m3_live").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_unread_summary").assertTextContains("2 غير مقروءة")

        // Back button returns to Profile screen where badge reflects 2 unread
        composeTestRule.onNodeWithTag("inbox_back_button").performClick()
        composeTestRule.onNodeWithTag("profile_menu_inbox").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_inbox_unread_badge", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("2")

        // Close and reopen DB (simulate app restart) -> m1 remains read, m2 & m3_live remain unread & intact
        db1.close()
        appDb = null
        val db2 = openDiskDb()
        runBlocking {
            val persisted = db2.inboxDao().getAllForCaptain(uid)
            assertEquals(3, persisted.size)
            assertEquals(2, db2.inboxDao().getUnreadCountFlow(uid).first())
            val m1Reloaded = persisted.first { it.sourceMessageId == "m1" }
            assertTrue("Read state must persist across app restart", m1Reloaded.isRead)

            // Re-ingesting snapshot without isRead flag must NEVER reset m1 back to unread
            db2.inboxDao().upsertPreserveReadState(
                InboxManager.fromFirestoreDocument(
                    docId = "m1",
                    docPath = "notifications/m1",
                    sourceCollection = "notifications",
                    data = mapOf("title" to "إشعار إداري عاجل", "body" to "تحديث", "captainId" to uid),
                    currentUid = uid
                )!!
            )
            assertTrue(db2.inboxDao().getById(m1Reloaded.id)?.isRead == true)

            // Ensure another captain cannot mark uid's message as read via CaptainRepository
            val otherCaptainRepo = createRepo(db2, "cap_intruder")
            val m2Id = InboxManager.buildScopedRecordId(uid, "m2")
            otherCaptainRepo.markInboxMessageAsRead(m2Id)
            assertFalse("Other captain must not modify another captain's read status", db2.inboxDao().getById(m2Id)?.isRead == true)
            assertNotNull(repo1)
        }
    }

    @Test
    fun fcmPayloadRespectsCaptainIsolationAndDeduplicates() {
        val rejectedForBeta = InboxManager.fromFcmPayload(
            currentUid = "cap_beta",
            remoteMessageId = "fcm_priv_1",
            data = mapOf(
                "title" to "رسالة خاصة",
                "body" to "مخصصة لألفا فقط",
                "targetCaptainId" to "cap_alpha"
            ),
            notifTitle = null,
            notifBody = null,
            imageUrl = null
        )
        assertNull("Private FCM message for cap_alpha must never enter cap_beta inbox", rejectedForBeta)

        val acceptedForAlpha = InboxManager.fromFcmPayload(
            currentUid = "cap_alpha",
            remoteMessageId = "fcm_priv_1",
            data = mapOf(
                "title" to "رسالة خاصة",
                "body" to "مخصصة لألفا فقط",
                "targetCaptainId" to "cap_alpha"
            ),
            notifTitle = null,
            notifBody = null,
            imageUrl = null
        )
        assertNotNull(acceptedForAlpha)
        assertEquals("cap_alpha", acceptedForAlpha?.ownerCaptainUid)
        assertEquals("fcm_priv_1", acceptedForAlpha?.sourceMessageId)
    }

    @Test
    fun emptyInboxShowsElegantArabicEmptyState() {
        composeTestRule.setContent {
            ElBatalTheme {
                InboxScreen(
                    messages = emptyList(),
                    unreadCount = 0,
                    onMarkAsRead = {},
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("inbox_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("لا توجد رسائل في البريد الوارد حالياً").assertIsDisplayed()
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

    @Test
    fun notificationImageFieldsExtractionAndSecurityIsolation() = runTest {
        val gsBanner = "gs://el-batal-express-956ae.firebasestorage.app/notifications/promo_eid.png"
        val docWithPicture = InboxManager.fromFirestoreDocument(
            docId = "notif_pic_1",
            docPath = "notifications/notif_pic_1",
            sourceCollection = "notifications",
            data = mapOf(
                "title" to "عرض العيد",
                "body" to "تفاصيل العرض بالصورة",
                "targetType" to "all",
                "picture" to gsBanner
            ),
            currentUid = "cap_alpha"
        )
        assertNotNull(docWithPicture)
        assertEquals(gsBanner, docWithPicture?.imageUrl)

        val docWithStoragePath = InboxManager.fromFirestoreDocument(
            docId = "notif_path_1",
            docPath = "notifications/notif_path_1",
            sourceCollection = "notifications",
            data = mapOf(
                "title" to "تنبيه بالمسار",
                "body" to "مسار مباشر",
                "captainId" to "cap_alpha",
                "imagePath" to "captains/cap_alpha/notifications/bonus.jpg"
            ),
            currentUid = "cap_alpha"
        )
        assertEquals("captains/cap_alpha/notifications/bonus.jpg", docWithStoragePath?.imageUrl)

        val docWithNestedMap = InboxManager.fromFirestoreDocument(
            docId = "notif_nested_1",
            docPath = "notifications/notif_nested_1",
            sourceCollection = "notifications",
            data = mapOf(
                "title" to "مرفق كائن",
                "body" to "صورة داخل كائن",
                "targetType" to "all",
                "image" to mapOf("url" to "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/notifications%2Fhero.jpg?alt=media")
            ),
            currentUid = "cap_alpha"
        )
        assertTrue(docWithNestedMap!!.imageUrl.startsWith("https://firebasestorage.googleapis.com/"))

        // Security checks: captain B cannot access captain A's private notification/inbox image path,
        // order receipts, traversal paths, foreign buckets, or unsafe URL schemes.
        assertFalse(
            InboxManager.isAuthorizedNotificationImageRef(
                "captains/cap_alpha/notifications/bonus.jpg",
                "cap_beta"
            )
        )
        assertFalse(
            InboxManager.isAuthorizedNotificationImageRef(
                "gs://el-batal-express-956ae.firebasestorage.app/captains/cap_alpha/inbox/private.png",
                "cap_beta"
            )
        )
        assertFalse(
            InboxManager.isAuthorizedNotificationImageRef(
                "gs://other-untrusted-project.firebasestorage.app/notifications/promo.png",
                "cap_beta"
            )
        )
        assertFalse(InboxManager.isAuthorizedNotificationImageRef("orders/ord_10/receipts/r.jpg", "cap_beta"))
        assertFalse(InboxManager.isAuthorizedNotificationImageRef("notifications/../captains/cap_alpha/secret.jpg", "cap_beta"))
        assertFalse(InboxManager.isAuthorizedNotificationImageRef("http://insecure.example.com/img.png", "cap_beta"))
        assertFalse(InboxManager.isAuthorizedNotificationImageRef("file:///etc/passwd", "cap_beta"))
        assertFalse(InboxManager.isAuthorizedNotificationImageRef("javascript:alert(1)", "cap_beta"))

        // Even FirebaseStorageRepository enforces per-captain boundary on inbox/notifications folders
        val betaStorageRepo = FirebaseStorageRepository(
            context = context,
            gateway = object : StorageGateway {
                override suspend fun putBytesWithProgress(
                    storagePath: String, bytes: ByteArray, contentType: String,
                    customMetadata: Map<String, String>, requesterUid: String, onProgress: (Int) -> Unit
                ) {}
                override suspend fun getBytes(storagePath: String, maxDownloadBytes: Long, requesterUid: String) = ByteArray(16)
            },
            authUidProvider = AuthUidProvider { "cap_beta" },
            connectivityChecker = NetworkConnectivityChecker { true },
            maxAutoRetries = 1
        )
        assertTrue(betaStorageRepo.downloadStorageImageBytes("captains/cap_alpha/notifications/bonus.jpg").isFailure)
        assertTrue(betaStorageRepo.downloadStorageImageBytes("captains/cap_alpha/inbox/private.png").isFailure)
        assertTrue(betaStorageRepo.downloadStorageImageBytes("notifications/promo_eid.png").isSuccess)
    }

    @Test
    fun inboxWithAttachedImage_preservesAspectRatioOpensFullViewerPersistsAndHidesEmptySpaceWhenNoImage() {
        val uid = "cap_img_ui"
        val landscapePng = createTestPngBytes(width = 400, height = 200, color = Color.RED)
        val uploadCount = AtomicInteger(0)
        val requestedPaths = mutableListOf<String>()

        val fakeGateway = object : StorageGateway {
            override suspend fun putBytesWithProgress(
                storagePath: String, bytes: ByteArray, contentType: String,
                customMetadata: Map<String, String>, requesterUid: String, onProgress: (Int) -> Unit
            ) {
                uploadCount.incrementAndGet()
            }

            override suspend fun getBytes(storagePath: String, maxDownloadBytes: Long, requesterUid: String): ByteArray {
                requestedPaths.add(storagePath)
                return landscapePng
            }
        }
        val storageRepo = FirebaseStorageRepository(
            context = context,
            gateway = fakeGateway,
            authUidProvider = AuthUidProvider { uid },
            connectivityChecker = NetworkConnectivityChecker { true },
            maxAutoRetries = 1
        )

        val db1 = openDiskDb()
        val dao1 = db1.inboxDao()
        val gsImageRef = "gs://el-batal-express-956ae.firebasestorage.app/notifications/promo_landscape.png"

        runBlocking {
            dao1.upsertPreserveReadState(
                InboxManager.fromFirestoreDocument(
                    docId = "msg_with_img",
                    docPath = "notifications/msg_with_img",
                    sourceCollection = "notifications",
                    data = mapOf(
                        "title" to "حافز عطلة نهاية الأسبوع",
                        "body" to "احصل على مكافأة إضافية عند إتمام التحدي.",
                        "targetType" to "all",
                        "big_picture" to gsImageRef,
                        "createdAt" to 1_765_400_000_000L
                    ),
                    currentUid = uid
                )!!
            )
            dao1.upsertPreserveReadState(
                InboxManager.fromFirestoreDocument(
                    docId = "msg_no_img",
                    docPath = "notifications/msg_no_img",
                    sourceCollection = "notifications",
                    data = mapOf(
                        "title" to "رسالة نصية فقط",
                        "body" to "تذكير بمراجعة جدول الشفتات.",
                        "captainId" to uid,
                        "createdAt" to 1_765_390_000_000L
                    ),
                    currentUid = uid
                )!!
            )
        }

        composeTestRule.setContent {
            val messages by dao1.getInboxMessagesFlow(uid).collectAsState(initial = emptyList())
            val unread by dao1.getUnreadCountFlow(uid).collectAsState(initial = 0)
            CompositionLocalProvider(LocalStorageRepository provides storageRepo) {
                ElBatalTheme {
                    InboxScreen(
                        messages = messages,
                        unreadCount = unread,
                        onMarkAsRead = { msgId ->
                            runBlocking { dao1.markAsRead(msgId, uid, System.currentTimeMillis()) }
                        },
                        onNavigateBack = {},
                        currentCaptainUid = uid
                    )
                }
            }
        }

        // Wait for thumbnail image node to render cleanly
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_item_image_msg_with_img", useUnmergedTree = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Verify original aspect ratio (2:1 landscape -> rendered width > height) and zero re-uploads
        val thumbBounds = composeTestRule
            .onNodeWithTag("inbox_item_image_msg_with_img", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val thumbWidth = thumbBounds.right.value - thumbBounds.left.value
        val thumbHeight = thumbBounds.bottom.value - thumbBounds.top.value
        assertTrue("Thumbnail width ($thumbWidth) must exceed height ($thumbHeight) for 2:1 image", thumbWidth > thumbHeight * 1.4f)
        assertEquals(0, uploadCount.get())
        assertTrue(requestedPaths.contains("notifications/promo_landscape.png"))

        // Text-only message must have NO empty image container
        composeTestRule.onNodeWithTag("inbox_item_msg_no_img").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_item_image_msg_no_img", useUnmergedTree = true).assertDoesNotExist()

        // Open detail dialog for text-only message -> body shows, no image slot exists
        composeTestRule.onNodeWithTag("inbox_item_msg_no_img").performClick()
        composeTestRule.onNodeWithTag("inbox_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_detail_body").assertTextContains("تذكير بمراجعة جدول الشفتات.")
        composeTestRule.onNodeWithTag("inbox_detail_image", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("inbox_detail_close_button").performClick()

        // 1) Tapping the thumbnail directly opens full-size image viewer & marks message read
        composeTestRule.onNodeWithTag("inbox_item_image_msg_with_img", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("inbox_image_viewer_dialog").assertIsDisplayed()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_image_viewer_image", useUnmergedTree = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("inbox_image_viewer_close").performClick()
        composeTestRule.onNodeWithTag("inbox_image_viewer_dialog").assertDoesNotExist()

        // 2) Tapping the message text opens detail dialog -> detail image displays -> tapping it opens viewer
        composeTestRule.onNodeWithText("حافز عطلة نهاية الأسبوع", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("inbox_detail_dialog").assertIsDisplayed()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_detail_image", useUnmergedTree = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeTestRule.onNodeWithTag("inbox_detail_image", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("inbox_image_viewer_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_image_viewer_close").performClick()
        composeTestRule.onNodeWithTag("inbox_image_viewer_dialog").assertDoesNotExist()

        composeTestRule.onNodeWithTag("inbox_detail_close_button").performClick()
        composeTestRule.onNodeWithTag("inbox_detail_dialog").assertDoesNotExist()

        // Simulate returning later to old already-read notifications after closing & reopening DB
        db1.close()
        appDb = null
        val db2 = openDiskDb()
        runBlocking {
            val reloaded = db2.inboxDao().getAllForCaptain(uid)
            val oldMsgWithImg = reloaded.first { it.sourceMessageId == "msg_with_img" }
            assertTrue("Old message must stay persisted and marked read", oldMsgWithImg.isRead)
            assertEquals("Original Storage URL must stay intact for old notifications", gsImageRef, oldMsgWithImg.imageUrl)
        }
        assertEquals("Image must never be re-uploaded or duplicated", 0, uploadCount.get())
    }

    @Test
    fun inboxImageLoadFailure_showsErrorAndRetryRecoversCleanly() {
        val uid = "cap_img_retry"
        val pngBytes = createTestPngBytes(width = 300, height = 300, color = Color.BLUE)
        val attempts = AtomicInteger(0)

        val storageRepo = FirebaseStorageRepository(
            context = context,
            gateway = object : StorageGateway {
                override suspend fun putBytesWithProgress(
                    storagePath: String, bytes: ByteArray, contentType: String,
                    customMetadata: Map<String, String>, requesterUid: String, onProgress: (Int) -> Unit
                ) {}

                override suspend fun getBytes(storagePath: String, maxDownloadBytes: Long, requesterUid: String): ByteArray {
                    if (attempts.incrementAndGet() == 1) {
                        throw IOException("Simulated network timeout")
                    }
                    return pngBytes
                }
            },
            authUidProvider = AuthUidProvider { uid },
            connectivityChecker = NetworkConnectivityChecker { true },
            maxAutoRetries = 1
        )

        val db = openDiskDb()
        runBlocking {
            db.inboxDao().upsertPreserveReadState(
                InboxMessageEntity(
                    id = InboxManager.buildScopedRecordId(uid, "m_retry"),
                    sourceMessageId = "m_retry",
                    ownerCaptainUid = uid,
                    title = "إشعار بصورة متعثرة",
                    body = "اختبار فشل التحميل وإعادة المحاولة.",
                    imageUrl = "notifications/flaky_banner.png",
                    targetType = InboxTargetType.ALL,
                    createdAtMs = 1_765_450_000_000L,
                    isRead = false
                )
            )
        }

        composeTestRule.setContent {
            val messages by db.inboxDao().getInboxMessagesFlow(uid).collectAsState(initial = emptyList())
            CompositionLocalProvider(LocalStorageRepository provides storageRepo) {
                ElBatalTheme {
                    InboxScreen(
                        messages = messages,
                        unreadCount = 1,
                        onMarkAsRead = {},
                        onNavigateBack = {},
                        currentCaptainUid = uid
                    )
                }
            }
        }

        // First attempt fails -> error card & retry button render cleanly
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_item_image_m_retry_error", useUnmergedTree = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("inbox_item_image_m_retry_retry", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()

        // Second attempt succeeds -> image displays cleanly
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("inbox_item_image_m_retry", useUnmergedTree = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun loginLifecycle_attachesInboxSessionStreamsMessagesAndLogoutDetachesCleanly() {
        val db = openDiskDb()
        val loginUid = "cap_login_sync"
        val authBackend = object : CaptainAuthBackendPort {
            var loggedInUser: AuthUserSnapshot? = null
            override fun currentUser(): AuthUserSnapshot? = loggedInUser
            override suspend fun createUserWithEmailAndPassword(email: String, password: String): AuthUserSnapshot =
                error("unused")
            override suspend fun sendEmailVerification() {}
            override suspend fun reloadCurrentUser(): AuthUserSnapshot? = loggedInUser
            override suspend fun updateDisplayName(displayName: String) {}
            override suspend fun signInWithEmailAndPassword(email: String, password: String): AuthUserSnapshot {
                return AuthUserSnapshot(
                    uid = loginUid,
                    email = email,
                    isEmailVerified = true,
                    displayName = "كابتن سالم"
                ).also { loggedInUser = it }
            }
            override fun signOut() { loggedInUser = null }
            override suspend fun sendPasswordResetEmail(email: String) {}
            override suspend fun createCaptainDoc(uid: String, data: Map<String, Any>) {}
            override suspend fun getCaptainDoc(uid: String): Map<String, Any?>? {
                return if (uid == loginUid) {
                    mapOf(
                        "uid" to loginUid,
                        "accountType" to "captain",
                        "role" to "captain",
                        "status" to "active",
                        "name" to "كابتن سالم",
                        "phone" to "01022334455",
                        "email" to "salem@elbatal.com"
                    )
                } else null
            }
            override suspend fun updateCaptainDoc(uid: String, data: Map<String, Any>) {}
            override suspend fun queryCaptainEmailByPhoneVariants(
                variants: List<String>,
                numericVariants: List<Long>,
                normalizedLocal: String
            ): String? = "salem@elbatal.com"
        }

        val repo = CaptainRepository(
            captainDao = db.captainDao(),
            orderDao = db.orderDao(),
            shiftDao = db.shiftDao(),
            context = context,
            authBackendOverride = authBackend,
            inboxDaoOverride = db.inboxDao()
        )
        CaptainRepository.setSharedInstanceForTesting(repo)
        val vm = CaptainViewModel(context as Application)
        try {
            assertEquals("", vm.attachedInboxSessionUidState.value)

            var loginSucceeded = false
            var loginError: String? = null
            vm.login(
                phoneOrEmail = "salem@elbatal.com",
                pass = "secret123",
                onSuccess = { loginSucceeded = true },
                onError = { loginError = it }
            )

            val deadline = System.currentTimeMillis() + 5_000L
            while (!loginSucceeded && loginError == null && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            assertNull("Unexpected login error: $loginError", loginError)
            assertTrue("Login should succeed", loginSucceeded)
            assertEquals(
                "Fresh login MUST immediately attach the Inbox session UID without requiring app restart",
                loginUid,
                vm.attachedInboxSessionUidState.value
            )

            val collectorJob = CoroutineScope(Dispatchers.Unconfined).launch {
                vm.inboxMessages.collect { }
            }
            try {
                // Now simulate Firestore snapshot documents arriving for this captain
                runBlocking(Dispatchers.IO) {
                    repo.ingestFirestoreInboxDocs(
                        captainUid = loginUid,
                        sourceCollection = "notifications",
                        docs = listOf(
                            Triple(
                                "admin_welcome_1",
                                "notifications/admin_welcome_1",
                                mapOf(
                                    "title" to "إشعار ترحيب من الإدارة",
                                    "body" to "أهلاً بك في منظومة البطل إكسبريس.",
                                    "userId" to loginUid,
                                    "createdAt" to 1_765_500_000_000L
                                )
                            )
                        )
                    )
                }

                val streamDeadline = System.currentTimeMillis() + 5_000L
                while (vm.inboxMessages.value.isEmpty() && System.currentTimeMillis() < streamDeadline) {
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(20)
                }
                val streamed = vm.inboxMessages.value
                assertEquals(1, streamed.size)
                assertEquals("admin_welcome_1", streamed.first().sourceMessageId)
            } finally {
                collectorJob.cancel()
            }

            var loggedOut = false
            vm.logout { loggedOut = true }
            val logoutDeadline = System.currentTimeMillis() + 5_000L
            while (!loggedOut && System.currentTimeMillis() < logoutDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            assertTrue(loggedOut)
            assertEquals("", vm.attachedInboxSessionUidState.value)
        } finally {
            CaptainRepository.resetSharedInstanceForTesting()
        }
    }

    @Test
    fun adminSchemaVariants_uidAliasesArrayPhoneAndBroadcastsDeliverAccuratelyWithRoleIsolation() = runTest {
        val db = openDiskDb()
        val alphaUid = "cap_alpha"
        val alphaPhone = "01055566677"
        val repoAlpha = createRepo(db, alphaUid)

        repoAlpha.ingestFirestoreInboxDocs(
            captainUid = alphaUid,
            sourceCollection = "notifications",
            captainPhone = alphaPhone,
            docs = listOf(
                Triple(
                    "alias_user_id",
                    "notifications/alias_user_id",
                    mapOf("title" to "بواسطة userId", "body" to "نص 1", "userId" to alphaUid, "createdAt" to 100L)
                ),
                Triple(
                    "alias_recipient_id",
                    "notifications/alias_recipient_id",
                    mapOf("title" to "بواسطة recipientId", "body" to "نص 2", "recipientId" to alphaUid, "createdAt" to 200L)
                ),
                Triple(
                    "alias_captain_ids_list",
                    "notifications/alias_captain_ids_list",
                    mapOf("title" to "قائمة كباتن", "body" to "نص 3", "captainIds" to listOf("cap_other", alphaUid), "createdAt" to 300L)
                ),
                Triple(
                    "alias_phone_e164",
                    "notifications/alias_phone_e164",
                    mapOf("title" to "بواسطة الهاتف", "body" to "نص 4", "captainPhone" to "+201055566677", "createdAt" to 400L)
                ),
                Triple(
                    "alias_nested_target",
                    "notifications/alias_nested_target",
                    mapOf("title" to "هدف متداخل", "body" to "نص 5", "target" to mapOf("captainId" to alphaUid), "createdAt" to 500L)
                ),
                Triple(
                    "broadcast_all_captains",
                    "notifications/broadcast_all_captains",
                    mapOf("title" to "تعميم لكل الكباتن", "body" to "نص 6", "targetType" to "all_captains", "createdAt" to 600L)
                ),
                Triple(
                    "broadcast_bool_flag",
                    "notifications/broadcast_bool_flag",
                    mapOf("title" to "تعميم بالعلم", "body" to "نص 7", "isBroadcast" to true, "createdAt" to 700L)
                ),
                // Must be strictly excluded:
                Triple(
                    "merchant_role_excluded",
                    "notifications/merchant_role_excluded",
                    mapOf("title" to "إشعار للتجار", "body" to "مرفوض", "targetRole" to "merchant", "isBroadcast" to true, "createdAt" to 800L)
                ),
                Triple(
                    "other_captain_list_excluded",
                    "notifications/other_captain_list_excluded",
                    mapOf("title" to "لكابتن آخر فقط", "body" to "مرفوض", "captainIds" to listOf("cap_beta"), "createdAt" to 900L)
                )
            )
        )

        // Dedicated `broadcasts` collection without explicit targetType field
        repoAlpha.ingestFirestoreInboxDocs(
            captainUid = alphaUid,
            sourceCollection = "broadcasts",
            captainPhone = alphaPhone,
            docs = listOf(
                Triple(
                    "dedicated_broadcast_1",
                    "broadcasts/dedicated_broadcast_1",
                    mapOf("title" to "إعلان من broadcasts", "body" to "تفاصيل التعميم", "createdAt" to 950L)
                )
            )
        )

        val alphaMessages = db.inboxDao().getInboxMessagesFlow(alphaUid).first()
        val ids = alphaMessages.map { it.sourceMessageId }.toSet()
        assertEquals(
            setOf(
                "alias_user_id",
                "alias_recipient_id",
                "alias_captain_ids_list",
                "alias_phone_e164",
                "alias_nested_target",
                "broadcast_all_captains",
                "broadcast_bool_flag",
                "dedicated_broadcast_1"
            ),
            ids
        )
        assertFalse(ids.contains("merchant_role_excluded"))
        assertFalse(ids.contains("other_captain_list_excluded"))
    }

    @Test
    fun backgroundTextOnlyFcmIntent_persistsToInboxAndNotificationTapNavigatesAndRefreshes() {
        val db = AppDatabase.getDatabase(context)
        val uid = "cap_bg_fcm_inbox"
        try {
            runBlocking<Unit>(Dispatchers.IO) {
                db.clearAllTables()
                db.captainDao().insertOrUpdate(
                    CaptainEntity(
                        id = 1,
                        uid = uid,
                        fullName = "كابتن خلفية",
                        phoneNumber = "01077788899",
                        email = "bg@elbatal.com",
                        isLoggedIn = true,
                        isOnline = true,
                        status = "active"
                    )
                )
            }

            // Simulate background text-only FCM intent delivered to FirebaseMessagingService.handleIntent()
            val bgIntent = Intent("com.google.android.c2dm.intent.RECEIVE").apply {
                putExtra("gcm.n.e", "1")
                putExtra("google.message_id", "bg_text_msg_1")
                putExtra("gcm.notification.title", "رسالة إدارية في الخلفية")
                putExtra("gcm.notification.body", "تم تفعيل العرض الجديد الآن.")
                putExtra("targetType", "all")
            }
            val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()
            service.handleIntent(bgIntent)

            val saved = runBlocking(Dispatchers.IO) { db.inboxDao().getAllForCaptain(uid) }
            assertEquals(1, saved.size)
            assertEquals("bg_text_msg_1", saved.first().sourceMessageId)
            assertEquals("رسالة إدارية في الخلفية", saved.first().title)

            // Tapping an Inbox notification routes ViewModel to Profile -> Inbox
            val vm = CaptainViewModel(context as Application)
            vm.handleNotificationIntent(
                Intent().apply {
                    putExtra(CaptainNotificationManager.EXTRA_NAVIGATE_TARGET, CaptainNotificationManager.TARGET_INBOX)
                    putExtra("notificationId", "bg_text_msg_1")
                }
            )
            assertEquals(4, vm.pendingNavigateTab.value)
            assertTrue(vm.pendingOpenInbox.value)

            // Verify InboxScreen refresh button is interactive and clickable
            val refreshClicks = AtomicInteger(0)
            composeTestRule.setContent {
                ElBatalTheme {
                    InboxScreen(
                        messages = saved,
                        unreadCount = 1,
                        onMarkAsRead = {},
                        onNavigateBack = {},
                        currentCaptainUid = uid,
                        isSyncing = false,
                        onRefresh = { refreshClicks.incrementAndGet() }
                    )
                }
            }
            composeTestRule.onNodeWithTag("inbox_refresh_button")
                .assertIsDisplayed()
                .performClick()
            assertEquals(1, refreshClicks.get())
        } finally {
            runBlocking<Unit>(Dispatchers.IO) {
                db.clearAllTables()
            }
        }
    }

    @Test
    fun canonicalCaptainInbox_individualBroadcastImageAndOrderingBySentAt() = runTest {
        val db = openDiskDb()
        val uid = "cap_canonical_1"
        val cloudDocs = listOf(
            Triple(
                "notif_older",
                "captains/$uid/inbox/notif_older",
                mapOf<String, Any?>(
                    "notificationId" to "notif_older",
                    "title" to "إشعار فردي قديم",
                    "body" to "تمت مراجعة مستنداتك بنجاح.",
                    "imageUrl" to "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/stale.png?alt=media",
                    "hasImage" to false,
                    "audience" to "specific_captain",
                    "sentBy" to "admin",
                    "sentAt" to 1_766_000_100_000L,
                    "isRead" to false,
                    "readAt" to null
                )
            ),
            Triple(
                "notif_newer_broadcast",
                "captains/$uid/inbox/notif_newer_broadcast",
                mapOf<String, Any?>(
                    "notificationId" to "notif_newer_broadcast",
                    "title" to "تعميم إداري جديد بالصورة",
                    "body" to "جدول الحوافز الجديد لجميع الكباتن المعتمدين.",
                    "imageUrl" to "https://firebasestorage.googleapis.com/v0/b/el-batal-express-956ae.firebasestorage.app/o/bonus.png?alt=media",
                    "hasImage" to true,
                    "audience" to "all_approved_captains",
                    "sentBy" to "admin",
                    "sentAt" to 1_766_000_900_000L,
                    "isRead" to false,
                    "readAt" to null
                )
            )
        )

        val cloudPort = object : com.example.data.CaptainInboxCloudPort {
            override suspend fun fetchCaptainInboxDocuments(
                captainUid: String,
                forceServer: Boolean
            ): List<Triple<String, String, Map<String, Any?>>> {
                assertEquals(uid, captainUid)
                return cloudDocs
            }

            override suspend fun markInboxDocumentRead(docPath: String, fields: Map<String, Any>) {}
        }

        val repo = CaptainRepository(
            captainDao = db.captainDao(),
            orderDao = db.orderDao(),
            shiftDao = db.shiftDao(),
            context = context,
            authBackendOverride = FakeCaptainAuthBackend(uid),
            inboxDaoOverride = db.inboxDao(),
            inboxCloudPortOverride = cloudPort
        )

        val syncRes = repo.syncInboxFromFirestore(uid, forceServer = true)
        assertTrue(syncRes.isSuccess)
        assertEquals(2, syncRes.getOrNull())

        val messages = db.inboxDao().getInboxMessagesFlow(uid).first()
        assertEquals(2, messages.size)
        // Newest-first by sentAt
        assertEquals("notif_newer_broadcast", messages[0].sourceMessageId)
        assertEquals(InboxTargetType.ALL, messages[0].targetType)
        assertEquals("إدارة البطل إكسبريس", messages[0].senderName)
        assertTrue("When hasImage=true, imageUrl must be retained", messages[0].imageUrl.isNotBlank())

        assertEquals("notif_older", messages[1].sourceMessageId)
        assertEquals(InboxTargetType.CAPTAIN, messages[1].targetType)
        assertEquals("When hasImage=false, imageUrl must be suppressed", "", messages[1].imageUrl)
    }

    @Test
    fun markInboxMessageAsRead_updatesStrictlyIsReadAndReadAtOnlyAndHandlesFailureWithRetryUI() {
        val db = openDiskDb()
        val uid = "cap_read_rules_1"
        val recordedUpdates = mutableListOf<Pair<String, Map<String, Any>>>()
        var shouldFailCloudUpdate = true

        val cloudPort = object : com.example.data.CaptainInboxCloudPort {
            override suspend fun fetchCaptainInboxDocuments(
                captainUid: String,
                forceServer: Boolean
            ): List<Triple<String, String, Map<String, Any?>>> = emptyList()

            override suspend fun markInboxDocumentRead(docPath: String, fields: Map<String, Any>) {
                recordedUpdates.add(docPath to fields)
                if (shouldFailCloudUpdate) {
                    throw IOException("Network unavailable or PERMISSION_DENIED")
                }
            }
        }

        val repo = CaptainRepository(
            captainDao = db.captainDao(),
            orderDao = db.orderDao(),
            shiftDao = db.shiftDao(),
            context = context,
            authBackendOverride = FakeCaptainAuthBackend(uid),
            inboxDaoOverride = db.inboxDao(),
            inboxCloudPortOverride = cloudPort
        )

        val scopedId = InboxManager.buildScopedRecordId(uid, "notif_rule_check_1")
        runBlocking {
            db.inboxDao().upsertPreserveReadState(
                InboxMessageEntity(
                    id = scopedId,
                    sourceMessageId = "notif_rule_check_1",
                    ownerCaptainUid = uid,
                    title = "اختبار قواعد تحديث القراءة",
                    body = "يجب تحديث isRead و readAt فقط دون الحقل read.",
                    sourceCollection = "captains_inbox",
                    sourceDocPath = "captains/$uid/inbox/notif_rule_check_1",
                    targetType = InboxTargetType.CAPTAIN,
                    createdAtMs = 1_766_100_000_000L,
                    isRead = false
                )
            )
        }

        // 1st attempt: cloud update fails -> app does not crash, returns Result.failure, local Room still marks read
        val firstAttempt = runBlocking { repo.markInboxMessageAsRead(scopedId) }
        assertTrue("First cloud attempt should report failure gracefully without crashing", firstAttempt.isFailure)
        assertEquals(1, recordedUpdates.size)
        val (firstDocPath, firstFields) = recordedUpdates.first()
        assertEquals("captains/$uid/inbox/notif_rule_check_1", firstDocPath)
        assertEquals("Strictly ONLY isRead and readAt keys are allowed by Firestore rules", setOf("isRead", "readAt"), firstFields.keys)
        assertFalse("Field 'read' must NEVER be sent in Firestore update", firstFields.containsKey("read"))
        assertEquals(true, firstFields["isRead"])
        assertNotNull(firstFields["readAt"])
        assertEquals(
            "FieldValue.serverTimestamp() must be used for readAt",
            com.google.firebase.firestore.FieldValue.serverTimestamp()::class.java,
            firstFields["readAt"]!!::class.java
        )

        // Verify local unread counter updated immediately to 0
        val unreadAfterOpen = runBlocking { db.inboxDao().getUnreadCountFlow(uid).first() }
        assertEquals(0, unreadAfterOpen)

        // Verify UI renders error banner + retry button and retrying succeeds when network returns
        var uiError by mutableStateOf<String?>("تعذر تحديث حالة قراءة الإشعار على الخادم بسبب الاتصال أو الصلاحيات. يمكنك إعادة المحاولة.")
        composeTestRule.setContent {
            val messages by db.inboxDao().getInboxMessagesFlow(uid).collectAsState(initial = emptyList())
            val unread by db.inboxDao().getUnreadCountFlow(uid).collectAsState(initial = 0)
            ElBatalTheme {
                InboxScreen(
                    messages = messages,
                    unreadCount = unread,
                    onMarkAsRead = {},
                    onNavigateBack = {},
                    currentCaptainUid = uid,
                    errorMessage = uiError,
                    onRetryError = {
                        shouldFailCloudUpdate = false
                        val retryRes = runBlocking { repo.markInboxMessageAsRead(scopedId) }
                        if (retryRes.isSuccess) {
                            uiError = null
                        }
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("inbox_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_error_retry_button").assertIsDisplayed().performClick()

        assertEquals(2, recordedUpdates.size)
        assertNull("Error state should clear after successful retry", uiError)
        composeTestRule.onNodeWithTag("inbox_error_banner").assertDoesNotExist()
    }

    @Test
    fun offlineDisconnectAndReconnect_preservesLocalMessagesAndLoadsNewOnesAfterReconnect() = runTest {
        val db = openDiskDb()
        val uid = "cap_offline_reconnect"
        var isConnected = false

        val cloudPort = object : com.example.data.CaptainInboxCloudPort {
            override suspend fun fetchCaptainInboxDocuments(
                captainUid: String,
                forceServer: Boolean
            ): List<Triple<String, String, Map<String, Any?>>> {
                if (!isConnected) {
                    throw IOException("Offline: no internet connection")
                }
                return listOf(
                    Triple(
                        "notif_arrived_while_offline",
                        "captains/$uid/inbox/notif_arrived_while_offline",
                        mapOf<String, Any?>(
                            "notificationId" to "notif_arrived_while_offline",
                            "title" to "إشعار وصل أثناء انقطاع الإنترنت",
                            "body" to "ظهر فور عودة الاتصال والمزامنة مع Firestore.",
                            "hasImage" to false,
                            "audience" to "specific_captain",
                            "sentBy" to "admin",
                            "sentAt" to 1_766_200_000_000L,
                            "isRead" to false
                        )
                    )
                )
            }

            override suspend fun markInboxDocumentRead(docPath: String, fields: Map<String, Any>) {}
        }

        val repo = CaptainRepository(
            captainDao = db.captainDao(),
            orderDao = db.orderDao(),
            shiftDao = db.shiftDao(),
            context = context,
            authBackendOverride = FakeCaptainAuthBackend(uid),
            inboxDaoOverride = db.inboxDao(),
            inboxCloudPortOverride = cloudPort
        )

        // While offline, sync returns failure without crashing
        val offlineRes = repo.syncInboxFromFirestore(uid, forceServer = true)
        assertTrue(offlineRes.isFailure)
        assertEquals(0, db.inboxDao().getAllForCaptain(uid).size)

        // Internet reconnects -> sync succeeds and delivers the notification sent while offline
        isConnected = true
        val onlineRes = repo.syncInboxFromFirestore(uid, forceServer = true)
        assertTrue(onlineRes.isSuccess)
        val afterReconnect = db.inboxDao().getAllForCaptain(uid)
        assertEquals(1, afterReconnect.size)
        assertEquals("notif_arrived_while_offline", afterReconnect.first().sourceMessageId)
        assertEquals(1, db.inboxDao().getUnreadCountFlow(uid).first())
    }

    @Test
    fun adminNotificationFcm_isSeparatedFromOrdersNeverDuplicatesInboxAndPreservesOperationalTypes() {
        val db = AppDatabase.getDatabase(context)
        val uid = "cap_fcm_separation"
        try {
            runBlocking<Unit>(Dispatchers.IO) {
                db.clearAllTables()
                db.captainDao().insertOrUpdate(
                    CaptainEntity(
                        id = 1,
                        uid = uid,
                        fullName = "كابتن فصل الإشعارات",
                        phoneNumber = "01099988877",
                        email = "fcmsep@elbatal.com",
                        isLoggedIn = true,
                        isOnline = true,
                        status = "active"
                    )
                )
                // Add an active 24h shift for every day of week so new_order / order_offer are allowed
                val allDaysShifts = (1..7).map { day ->
                    com.example.data.ShiftEntity(
                        id = "${uid}_day_$day",
                        captainUid = uid,
                        dayOfWeek = day,
                        dayNameArabic = "يوم $day",
                        startTime = "00:00",
                        endTime = "23:59",
                        isDayOff = false
                    )
                }
                db.shiftDao().atomicReplaceCaptainShifts(uid, allDaysShifts)

                // 1. Seed the admin notification in Room as synced from Firestore captains/{uid}/inbox/{notificationId}
                val firestoreEntity = InboxManager.fromFirestoreDocument(
                    docId = "admin_notif_100",
                    docPath = "captains/$uid/inbox/admin_notif_100",
                    sourceCollection = "captains_inbox",
                    data = mapOf(
                        "notificationId" to "admin_notif_100",
                        "title" to "تنبيه إداري رسمي",
                        "body" to "هذا الإشعار محفوظ في Firestore ولا يجوز تكراره عبر FCM.",
                        "hasImage" to false,
                        "audience" to "specific_captain",
                        "sentBy" to "admin",
                        "sentAt" to 1_766_300_000_000L,
                        "isRead" to false
                    ),
                    currentUid = uid,
                    implicitCaptainPrivate = true
                )!!
                db.inboxDao().upsertPreserveReadState(firestoreEntity)
            }

            val service = Robolectric.buildService(CaptainFirebaseMessagingService::class.java).create().get()

            // 2. Deliver `type = admin_notification` via BOTH background handleIntent AND foreground onMessageReceived
            val bgAdminIntent = Intent("com.google.android.c2dm.intent.RECEIVE").apply {
                putExtra("gcm.n.e", "1")
                putExtra("type", "admin_notification")
                putExtra("notificationId", "admin_notif_100")
                putExtra("google.message_id", "fcm_msg_different_id_999")
                putExtra("gcm.notification.title", "تنبيه إداري رسمي")
                putExtra("gcm.notification.body", "هذا الإشعار محفوظ في Firestore ولا يجوز تكراره عبر FCM.")
            }
            service.handleIntent(bgAdminIntent)

            val remoteAdminMsg = com.google.firebase.messaging.RemoteMessage.Builder("admin_sender")
                .setMessageId("fcm_msg_different_id_999")
                .addData("type", "admin_notification")
                .addData("notificationId", "admin_notif_100")
                .addData("title", "تنبيه إداري رسمي")
                .addData("body", "هذا الإشعار محفوظ في Firestore ولا يجوز تكراره عبر FCM.")
                .build()
            service.onMessageReceived(remoteAdminMsg)

            // Verify:
            // - Strictly 0 orders created in orderDao (NEVER treated as a delivery order)
            // - Strictly 1 entry in inboxDao (NO duplicate created even when FCM messageId differs from notificationId)
            val ordersAfterAdminNotif = runBlocking(Dispatchers.IO) { db.orderDao().getAllOrdersFlow().first() }
            assertEquals("admin_notification MUST NEVER create a delivery order", 0, ordersAfterAdminNotif.size)

            val inboxAfterAdminNotif = runBlocking(Dispatchers.IO) { db.inboxDao().getAllForCaptain(uid) }
            assertEquals("admin_notification MUST NEVER duplicate the Firestore inbox item", 1, inboxAfterAdminNotif.size)
            assertEquals("admin_notif_100", inboxAfterAdminNotif.first().sourceMessageId)
            assertEquals("captains_inbox", inboxAfterAdminNotif.first().sourceCollection)

            // 3. Verify `new_order`, `order_offer`, `shift_start`, `shift_end` continue to work as expected
            val newOrderMsg = com.google.firebase.messaging.RemoteMessage.Builder("orders_sender")
                .setMessageId("fcm_order_1")
                .addData("type", "new_order")
                .addData("orderId", "ORD_777")
                .addData("storeName", "مطعم البطل")
                .addData("pickupAddress", "فرع مدينة نصر")
                .addData("deliveryAddress", "شارع عباس العقاد")
                .addData("deliveryFee", "35.0")
                .build()
            service.onMessageReceived(newOrderMsg)

            val ordersAfterNewOrder = runBlocking(Dispatchers.IO) { db.orderDao().getAllOrdersFlow().first() }
            assertEquals("new_order must continue to insert pending order normally", 1, ordersAfterNewOrder.size)
            assertEquals("ORD_777", ordersAfterNewOrder.first().firestoreDocId)

            val shiftStartMsg = com.google.firebase.messaging.RemoteMessage.Builder("shift_sender")
                .setMessageId("fcm_shift_start_1")
                .addData("type", "shift_start")
                .addData("dayNameArabic", "الأحد")
                .addData("startFormatted", "09:00 ص")
                .addData("endFormatted", "05:00 م")
                .build()
            service.onMessageReceived(shiftStartMsg)

            val shiftEndMsg = com.google.firebase.messaging.RemoteMessage.Builder("shift_sender")
                .setMessageId("fcm_shift_end_1")
                .addData("type", "shift_end")
                .addData("dayNameArabic", "الأحد")
                .addData("endFormatted", "05:00 م")
                .build()
            service.onMessageReceived(shiftEndMsg)

            // Operational notifications must never pollute Inbox
            val inboxAfterOperational = runBlocking(Dispatchers.IO) { db.inboxDao().getAllForCaptain(uid) }
            assertEquals(1, inboxAfterOperational.size)
        } finally {
            CaptainNotificationManager.stopIncomingOrderBell(context)
            runBlocking<Unit>(Dispatchers.IO) {
                db.clearAllTables()
            }
        }
    }
}
