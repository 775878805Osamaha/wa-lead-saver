package com.example

import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.WRITE_CONTACTS
import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.LicenseStatus
import com.example.data.auth.SessionManager
import com.example.data.database.AppDatabase
import com.example.data.datastore.SettingsDataStore
import com.example.data.repository.LeadRepository
import com.example.data.repository.ProcessResult
import com.example.data.repository.SaveLeadResult
import com.example.util.CaptureReviewEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LocalCustomerAccessTest {
    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsDataStore
    private lateinit var local: LeadRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = SettingsDataStore(app)
        local = LeadRepository.forLocalDevice(app, db, settings)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun manualEntryWorksWithoutSignInAndStillRequiresPermissionForContacts() = runTest {
        shadowOf(app).denyPermissions(READ_CONTACTS, WRITE_CONTACTS)
        val lead = local.createLead("+1 202 555 0147", "عميل اختبار").getOrThrow()
        assertEquals("عميل اختبار", db.leadDao().getLeadById(lead.id)?.displayName)
        assertTrue(local.createLead("+12025550147").isFailure)
        assertEquals(SaveLeadResult.MissingPermission, local.saveLead(lead))
        assertTrue(local.saveAllQueued().missingPermission)
        assertEquals(lead.id, db.leadDao().getQueuedLeadsSnapshot().single().id)

        shadowOf(app).grantPermissions(READ_CONTACTS, WRITE_CONTACTS)
        assertEquals(SaveLeadResult.Success, local.saveLead(lead))
        assertTrue(db.leadDao().getLeadById(lead.id)!!.isSaved)
        assertNull(SessionManager(app).getCachedSession())
    }

    @Test
    fun notificationQueuesOnceAndCanBeSavedInBulkWithoutSignIn() = runTest {
        shadowOf(app).grantPermissions(READ_CONTACTS, WRITE_CONTACTS)
        settings.setAutoSaveLeads(false)
        val number = "+12025550148"
        val capture = CaptureReviewEngine.evaluateNotification(
            isGroup = false, ignoreGroupMessages = true, title = number, text = "",
            subText = "", bigText = "", conversationTitle = "",
            source = "WhatsApp Business", defaultCountryCode = "+967"
        ).single()
        assertEquals(ProcessResult.Queued(number), local.processCaptureEvaluation(capture))
        assertEquals(ProcessResult.AlreadyInQueue(number), local.processCaptureEvaluation(capture))
        assertEquals(1, local.saveAllQueued().savedCount)
        assertTrue(db.leadDao().findLeadByNormalizedNumber(number)!!.isSaved)
    }

    @Test
    fun autoSaveRequiresContactPermissionAndAConfirmedNumber() = runTest {
        settings.setAutoSaveLeads(true)
        shadowOf(app).denyPermissions(READ_CONTACTS, WRITE_CONTACTS)
        val denied = "+12025550152"
        assertEquals(ProcessResult.Queued(denied), local.processIncomingPhoneCandidate(denied, "WhatsApp"))
        shadowOf(app).grantPermissions(READ_CONTACTS, WRITE_CONTACTS)
        val review = "+12025550153"
        val candidate = local.processIncomingPhoneCandidateWithDecision(
            review, "WhatsApp", com.example.data.model.CaptureDecision.NEEDS_REVIEW
        )
        assertEquals(ProcessResult.Queued(review), candidate)
        val confirmed = "+12025550154"
        assertEquals(ProcessResult.AutoSaved(confirmed), local.processIncomingPhoneCandidate(confirmed, "WhatsApp"))
        assertTrue(db.leadDao().findLeadByNormalizedNumber(confirmed)!!.isSaved)
        assertFalse(db.leadDao().findLeadByNormalizedNumber(review)!!.isSaved)
        assertFalse(db.leadDao().findLeadByNormalizedNumber(denied)!!.isSaved)
    }

    @Test
    fun localUseDoesNotAuthorizeAccountOperations() = runTest {
        val lead = local.createLead("+12025550149").getOrThrow()
        val account = LeadRepository(app, db, settings)
        assertTrue(account.checkLicense() is LicenseStatus.NotAuthenticated)
        assertTrue(account.createLead("+12025550150").isFailure)
        val incoming = account.processIncomingPhoneCandidate("+12025550151", "WhatsApp")
        assertTrue(incoming is ProcessResult.LicenseBlocked)
        assertTrue(account.saveLead(lead) is SaveLeadResult.LicenseBlocked)
        assertTrue(account.saveAllQueued().isStopped)
        assertFalse(db.leadDao().getLeadById(lead.id)!!.isSaved)
        assertEquals(1, db.leadDao().getQueuedLeadsSnapshot().size)
    }
}
