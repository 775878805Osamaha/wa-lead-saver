package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.util.CustomerNumbers
import com.example.data.database.AppDatabase
import com.example.data.database.dao.HistoryDao
import com.example.data.database.dao.LeadDao
import com.example.data.database.entity.HistoryEntity
import com.example.data.database.entity.LeadEntity
import com.example.data.model.CaptureDecision
import com.example.data.model.CaptureEvaluation
import com.example.data.model.CaptureStats
import com.example.data.model.ExcludeCategory
import com.example.data.model.LeadSource
import com.example.data.model.LeadStatus
import com.example.data.datastore.AppSettings
import com.example.data.datastore.SettingsDataStore
import com.example.util.ContactNamingHelper
import com.example.util.ContactsHelper
import com.example.util.PhoneNumberHelper
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

sealed class ProcessResult {
    data class Queued(val number: String) : ProcessResult()
    data class AutoSaved(val number: String) : ProcessResult()
    data class DuplicateInContacts(val number: String) : ProcessResult()
    data class AlreadySaved(val number: String) : ProcessResult()
    data class AlreadyInQueue(val number: String) : ProcessResult()
    data class AccountStopped(val number: String, val message: String = "الحساب متوقف من الإدارة.") : ProcessResult()
    data class LicenseBlocked(val number: String, val message: String) : ProcessResult()
    data object InvalidNumber : ProcessResult()
}

sealed class SaveLeadResult {
    data object Success : SaveLeadResult()
    data object Duplicate : SaveLeadResult()
    data object Failed : SaveLeadResult()
    data object MissingPermission : SaveLeadResult()
    data class AccountStopped(val message: String = "الحساب متوقف من الإدارة.") : SaveLeadResult()
    data class LicenseBlocked(val message: String) : SaveLeadResult()
}

// All repositories in the application process (including the notification
// listener) share this lock across the lookup and the external Contacts write.
internal val customerWrites = Mutex()

class LeadRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val leadDao: LeadDao = database.leadDao()
    private val historyDao: HistoryDao = database.historyDao()
    val licenseManager = com.example.data.auth.LicenseManager(context)

    val queuedLeads: Flow<List<LeadEntity>> = leadDao.getQueuedLeads()
    val allLeads: Flow<List<LeadEntity>> = leadDao.getAllLeads()
    val totalLeadsCount: Flow<Int> = leadDao.getTotalLeadsCount()
    val totalSavedCount: Flow<Int> = leadDao.getTotalSavedCount()
    val queueCount: Flow<Int> = leadDao.getQueueCount()
    val recentHistory: Flow<List<HistoryEntity>> = historyDao.observeRecentHistory()
    val settings: Flow<AppSettings> = settingsDataStore.settingsFlow

    private val benchmarkResultFlow = kotlinx.coroutines.flow.MutableStateFlow<com.example.util.BenchmarkEvaluationResult?>(null)

    fun runBenchmarkEvaluation(): com.example.util.BenchmarkEvaluationResult {
        val result = com.example.util.CaptureAccuracyEvaluator.runBenchmark()
        benchmarkResultFlow.value = result
        return result
    }

    val captureStats: Flow<CaptureStats> = combine(
        historyDao.observeCaptureCounts(),
        leadDao.observeCaptureCounts(),
        benchmarkResultFlow
    ) { historyCounts, leadCounts, benchmark ->
        val saved = leadCounts.saved
        val needsReview = leadCounts.needsReview
        val duplicates = historyCounts.duplicates
        val groupExcluded = historyCounts.groupExcluded
        val invalidOrExcluded = historyCounts.invalidOrExcluded
        val candidates = leadCounts.total + duplicates
        val totalAnalyzed = candidates + groupExcluded + invalidOrExcluded
        val totalReceived = historyCounts.total.coerceAtLeast(totalAnalyzed)

        // Saving a phone number or automatic "CONFIRMED" tags is not
        // independent ground-truth. Accuracy needs a labeled benchmark.
        val accuracy: Int?
        val evaluatedCount: Int
        val passedCount: Int
        val methodNote: String

        if (benchmark != null && benchmark.totalCases > 0) {
            accuracy = benchmark.accuracyPercentage.coerceIn(0, 100)
            evaluatedCount = benchmark.totalCases
            passedCount = benchmark.passedCases
            methodNote = "نتيجة اختبار على ${benchmark.totalCases} حالة مصنفة مسبقاً؛ لا تمثل نسبة نجاح جميع الإشعارات الحقيقية"
        } else {
            accuracy = null
            evaluatedCount = 0
            passedCount = 0
            methodNote = "لا تتوفر نتيجة اختبار مصنف؛ لا يمكن حساب الدقة من عدد العملاء المحفوظين"
        }

        CaptureStats(
            totalReceived = totalReceived,
            totalAnalyzed = totalAnalyzed,
            candidatesCount = candidates,
            savedCount = saved,
            duplicatesCount = duplicates,
            groupExcludedCount = groupExcluded,
            invalidOrExcludedCount = invalidOrExcluded,
            needsReviewCount = needsReview,
            accuracyPercentage = accuracy,
            evaluatedCasesCount = evaluatedCount,
            passedCasesCount = passedCount,
            evaluationMethodNote = methodNote
        )
    }

    suspend fun checkLicense(): com.example.data.auth.LicenseStatus {
        return licenseManager.checkLicense()
    }

    fun isAccountStopped(): Boolean {
        return !licenseManager.isSaveAllowedSync()
    }

    suspend fun processCaptureEvaluation(evaluation: CaptureEvaluation): ProcessResult {
        return when (evaluation) {
            is CaptureEvaluation.Excluded -> {
                recordHistory(
                    phoneNumber = evaluation.candidatePreview.ifBlank { "N/A" },
                    contactName = "N/A",
                    source = evaluation.source,
                    status = when (evaluation.category) {
                        ExcludeCategory.GROUP_NOTIFICATION -> "Group Excluded"
                        ExcludeCategory.INSUFFICIENT_DATA -> "Phone number unavailable"
                        ExcludeCategory.SYSTEM_NOTIFICATION -> "System Excluded"
                        else -> "Excluded"
                    },
                    details = evaluation.reason
                )
                ProcessResult.InvalidNumber
            }
            is CaptureEvaluation.Confirmed -> {
                processIncomingPhoneCandidateWithDecision(
                    rawCandidate = evaluation.rawNumber,
                    source = evaluation.source,
                    decision = CaptureDecision.CONFIRMED,
                    reason = evaluation.reason
                )
            }
            is CaptureEvaluation.NeedsReview -> {
                processIncomingPhoneCandidateWithDecision(
                    rawCandidate = evaluation.rawNumber,
                    source = evaluation.source,
                    decision = CaptureDecision.NEEDS_REVIEW,
                    reason = evaluation.reason
                )
            }
        }
    }

    suspend fun processIncomingPhoneCandidate(rawCandidate: String, source: String): ProcessResult {
        return processIncomingPhoneCandidateWithDecision(
            rawCandidate = rawCandidate,
            source = source,
            decision = CaptureDecision.CONFIRMED,
            reason = "محادثة فردية مباشرة مع رقم هاتف جديد"
        )
    }

    suspend fun processIncomingPhoneCandidateWithDecision(
        rawCandidate: String,
        source: String,
        decision: CaptureDecision = CaptureDecision.CONFIRMED,
        reason: String = ""
    ): ProcessResult = customerWrites.withLock {
        processIncomingPhoneCandidateWithDecisionLocked(rawCandidate, source, decision, reason)
    }

    private suspend fun processIncomingPhoneCandidateWithDecisionLocked(
        rawCandidate: String,
        source: String,
        decision: CaptureDecision = CaptureDecision.CONFIRMED,
        reason: String = ""
    ): ProcessResult {
        val currentSettings = settings.first()
        val normalized = PhoneNumberHelper.normalize(rawCandidate, currentSettings.countryCode)
        val contactName = ContactNamingHelper.generateContactName(normalized)

        val license = licenseManager.checkLicense()
        if (!license.isSaveAllowed) {
            val errMsg = when (license) {
                is com.example.data.auth.LicenseStatus.PendingActivation -> license.message
                is com.example.data.auth.LicenseStatus.Stopped -> license.message
                is com.example.data.auth.LicenseStatus.Expired -> license.message
                is com.example.data.auth.LicenseStatus.DeviceLimitExceeded -> license.message
                is com.example.data.auth.LicenseStatus.NotAuthenticated -> license.message
                else -> "عملية الحفظ غير مصرح بها."
            }
            recordHistory(
                phoneNumber = normalized.ifBlank { rawCandidate },
                contactName = contactName,
                source = source,
                status = license.displayStatusText,
                details = errMsg
            )
            return ProcessResult.LicenseBlocked(normalized.ifBlank { rawCandidate }, errMsg)
        }

        if (!PhoneNumberHelper.isValidPhoneNumber(normalized)) {
            val displayNum = rawCandidate.ifBlank { "N/A" }
            recordHistory(
                phoneNumber = displayNum,
                contactName = "",
                source = source,
                status = "Invalid Number",
                details = reason.ifBlank { "Could not extract valid phone number pattern" }
            )
            return ProcessResult.InvalidNumber
        }

        // Check if already in system contacts
        if (ContactsHelper.contactExists(context, normalized)) {
            recordHistory(
                phoneNumber = normalized,
                contactName = contactName,
                source = source,
                status = "Duplicate",
                details = "Number already exists in Contacts"
            )
            return ProcessResult.DuplicateInContacts(normalized)
        }

        // Check if existing lead in local DB
        val existingLead = leadDao.findLeadByNormalizedNumber(normalized)
        if (existingLead != null) {
            return if (!existingLead.isSaved) {
                ProcessResult.AlreadyInQueue(normalized)
            } else {
                recordHistory(
                    phoneNumber = normalized,
                    contactName = existingLead.contactName.ifBlank { contactName },
                    source = source,
                    status = "Duplicate",
                    details = "Lead was already saved previously"
                )
                ProcessResult.AlreadySaved(normalized)
            }
        }

        val leadSource = LeadSource.fromString(source).name
        val now = System.currentTimeMillis()
        val reviewNote = reason.ifBlank {
            if (decision == CaptureDecision.NEEDS_REVIEW) "يحتاج إلى مراجعة وتأكيد" else "محادثة فردية مؤكدة"
        }
        val tagDecision = decision.name

        // 3-Tier Policy Rule:
        // NEVER auto-save if decision is NEEDS_REVIEW! Only CONFIRMED leads can be auto-saved if autoSaveLeads is enabled!
        return if (decision == CaptureDecision.CONFIRMED && currentSettings.autoSaveLeads) {
            val result = ContactsHelper.saveContact(context, contactName, normalized)
            if (result.isSuccess && result.getOrNull() == true) {
                leadDao.insertLead(
                    LeadEntity(
                        phoneNumber = rawCandidate,
                        normalizedNumber = normalized,
                        displayName = contactName,
                        contactName = contactName,
                        source = leadSource,
                        createdAt = now,
                        updatedAt = now,
                        detectedAt = now,
                        isSaved = true,
                        status = LeadStatus.NEW.name,
                        tags = tagDecision,
                        notes = reviewNote
                    )
                )
                recordHistory(
                    phoneNumber = normalized,
                    contactName = contactName,
                    source = source,
                    status = "Saved",
                    details = "Auto-saved directly to contacts"
                )
                ProcessResult.AutoSaved(normalized)
            } else {
                leadDao.insertLead(
                    LeadEntity(
                        phoneNumber = rawCandidate,
                        normalizedNumber = normalized,
                        displayName = contactName,
                        contactName = contactName,
                        source = leadSource,
                        createdAt = now,
                        updatedAt = now,
                        detectedAt = now,
                        isSaved = false,
                        status = LeadStatus.NEW.name,
                        tags = tagDecision,
                        notes = reviewNote
                    )
                )
                val err = result.exceptionOrNull()?.message ?: "Auto-save failed, added to queue"
                recordHistory(
                    phoneNumber = normalized,
                    contactName = contactName,
                    source = source,
                    status = "Queued",
                    details = err
                )
                ProcessResult.Queued(normalized)
            }
        } else {
            // Added to queue for manual review or confirmation
            leadDao.insertLead(
                LeadEntity(
                    phoneNumber = rawCandidate,
                    normalizedNumber = normalized,
                    displayName = contactName,
                    contactName = contactName,
                    source = leadSource,
                    createdAt = now,
                    updatedAt = now,
                    detectedAt = now,
                    isSaved = false,
                    status = LeadStatus.NEW.name,
                    tags = tagDecision,
                    notes = reviewNote
                )
            )
            val historyStatus = if (decision == CaptureDecision.NEEDS_REVIEW) "Needs Review" else "Queued"
            recordHistory(
                phoneNumber = normalized,
                contactName = contactName,
                source = source,
                status = historyStatus,
                details = reviewNote
            )
            ProcessResult.Queued(normalized)
        }
    }

    suspend fun recordGroupExcluded(source: String, groupTitle: String) {
        recordHistory(
            phoneNumber = groupTitle.ifBlank { "مجموعة واتساب" },
            contactName = "N/A",
            source = source,
            status = "Group Excluded",
            details = "إشعار مجموعة مستبعد لحماية جهات الاتصال"
        )
    }

    suspend fun recordInsufficientData(source: String, reason: String = "إشعار فردي بدون رقم هاتف متاح") {
        recordHistory(
            phoneNumber = "N/A",
            contactName = "N/A",
            source = source,
            status = "Phone number unavailable",
            details = reason
        )
    }

    suspend fun recordNotificationWithoutNumber(source: String, snippet: String) {
        recordInsufficientData(source, "بيانات غير كافية لاستخراج رقم هاتف")
    }

    suspend fun updateLeadClassification(id: Long, decision: CaptureDecision, note: String) {
        val now = System.currentTimeMillis()
        leadDao.updateLeadTags(id, decision.name, now)
        if (note.isNotBlank()) {
            leadDao.updateLeadNotes(id, note, now)
        }
    }

    suspend fun dismissQueuedLead(id: Long, reason: String = "تم استبعاد الرقم يدوياً") {
        val lead = leadDao.getLeadById(id)
        if (lead != null) {
            leadDao.deleteLeadById(id)
            recordHistory(
                phoneNumber = lead.phoneNumber,
                contactName = lead.effectiveName,
                source = lead.source,
                status = "Removed",
                details = reason
            )
        }
    }

    suspend fun saveLead(lead: LeadEntity): SaveLeadResult = customerWrites.withLock {
        saveLeadLocked(lead)
    }

    private suspend fun saveLeadLocked(lead: LeadEntity): SaveLeadResult = withContext(Dispatchers.IO) {
        val license = licenseManager.checkLicense()
        if (!license.isSaveAllowed) {
            val errMsg = when (license) {
                is com.example.data.auth.LicenseStatus.PendingActivation -> license.message
                is com.example.data.auth.LicenseStatus.Stopped -> license.message
                is com.example.data.auth.LicenseStatus.Expired -> license.message
                is com.example.data.auth.LicenseStatus.DeviceLimitExceeded -> license.message
                is com.example.data.auth.LicenseStatus.NotAuthenticated -> license.message
                else -> "عملية الحفظ غير مصرح بها."
            }
            return@withContext SaveLeadResult.LicenseBlocked(errMsg)
        }

        if (!ContactsHelper.hasWritePermission(context)) {
            return@withContext SaveLeadResult.MissingPermission
        }

        val contactName = ContactNamingHelper.generateContactName(lead.normalizedNumber)
        val existingInDb = if (lead.id > 0) leadDao.getLeadById(lead.id) else null
        if (lead.isSaved || existingInDb?.isSaved == true || ContactsHelper.contactExists(context, lead.normalizedNumber)) {
            leadDao.markAsSavedWithName(lead.id, contactName)
            recordHistory(
                phoneNumber = lead.normalizedNumber,
                contactName = contactName,
                source = lead.source,
                status = "Duplicate",
                details = "Found existing contact during manual save"
            )
            return@withContext SaveLeadResult.Duplicate
        }

        // skipDuplicateCheck = true because contactExists was already confirmed false right above
        val result = ContactsHelper.saveContact(context, contactName, lead.normalizedNumber, skipDuplicateCheck = true)
        return@withContext if (result.isSuccess && result.getOrNull() == true) {
            leadDao.markAsSavedWithName(lead.id, contactName)
            recordHistory(
                phoneNumber = lead.normalizedNumber,
                contactName = contactName,
                source = lead.source,
                status = "Saved",
                details = "Saved to Android/Samsung Contacts"
            )
            SaveLeadResult.Success
        } else {
            val errorMsg = result.exceptionOrNull()?.message ?: "Unknown contact save error"
            recordHistory(
                phoneNumber = lead.normalizedNumber,
                contactName = contactName,
                source = lead.source,
                status = "Failed",
                details = errorMsg
            )
            SaveLeadResult.Failed
        }
    }

    suspend fun saveAllQueued(onProgress: ((current: Int, total: Int) -> Unit)? = null): BatchSaveResult = customerWrites.withLock {
        saveAllQueuedLocked(onProgress)
    }

    private suspend fun saveAllQueuedLocked(onProgress: ((current: Int, total: Int) -> Unit)? = null): BatchSaveResult = withContext(Dispatchers.IO) {
        val license = licenseManager.checkLicense()
        if (!license.isSaveAllowed) {
            val errMsg = when (license) {
                is com.example.data.auth.LicenseStatus.PendingActivation -> license.message
                is com.example.data.auth.LicenseStatus.Stopped -> license.message
                is com.example.data.auth.LicenseStatus.Expired -> license.message
                is com.example.data.auth.LicenseStatus.DeviceLimitExceeded -> license.message
                is com.example.data.auth.LicenseStatus.NotAuthenticated -> license.message
                else -> "عملية الحفظ غير مصرح بها."
            }
            return@withContext BatchSaveResult(0, 0, false, isStopped = true, blockedMessage = errMsg)
        }

        if (!ContactsHelper.hasWritePermission(context)) {
            return@withContext BatchSaveResult(0, 0, true)
        }

        val queued = CustomerNumbers.bulkCandidates(leadDao.getQueuedLeadsSnapshot())
        if (queued.isEmpty()) {
            return@withContext BatchSaveResult(0, 0, false)
        }

        val total = queued.size
        var currentProgress = 0
        onProgress?.invoke(0, total)

        val existingNumbers = ContactsHelper.findExistingNumbers(context, queued.map { it.normalizedNumber })
        val leadsToSave = mutableListOf<Triple<LeadEntity, String, String>>() // (lead, contactName, normalized)
        val duplicates = mutableListOf<Pair<LeadEntity, String>>() // (lead, contactName)

        for (lead in queued) {
            val contactName = ContactNamingHelper.generateContactName(lead.normalizedNumber)
            if (existingNumbers.contains(lead.normalizedNumber) || ContactsHelper.contactExists(context, lead.normalizedNumber)) {
                duplicates.add(lead to contactName)
            } else {
                leadsToSave.add(Triple(lead, contactName, lead.normalizedNumber))
            }
        }

        var savedCount = 0
        val duplicateCount = duplicates.size
        val historyRecords = mutableListOf<HistoryEntity>()
        val leadsToUpdate = mutableListOf<LeadEntity>()
        val now = System.currentTimeMillis()

        // Batch duplicate records
        for ((lead, contactName) in duplicates) {
            leadsToUpdate.add(
                lead.copy(
                    isSaved = true,
                    status = "SAVED",
                    contactName = contactName,
                    displayName = contactName,
                    updatedAt = now
                )
            )
            historyRecords.add(
                HistoryEntity(
                    phoneNumber = lead.normalizedNumber,
                    contactName = contactName,
                    source = lead.source,
                    status = "Duplicate",
                    details = "Found existing contact during bulk save"
                )
            )
            currentProgress++
            onProgress?.invoke(currentProgress, total)
        }

        // Batch save new contacts to ContactsProvider
        if (leadsToSave.isNotEmpty()) {
            val contactsList = leadsToSave.map { it.second to it.third }
            val batchResult = ContactsHelper.saveContactsBatch(context, contactsList)
            if (batchResult.isSuccess && batchResult.getOrDefault(0) > 0) {
                val successfulCount = batchResult.getOrDefault(0)
                for (i in 0 until minOf(successfulCount, leadsToSave.size)) {
                    val (lead, contactName, _) = leadsToSave[i]
                    leadsToUpdate.add(
                        lead.copy(
                            isSaved = true,
                            status = "SAVED",
                            contactName = contactName,
                            displayName = contactName,
                            updatedAt = now
                        )
                    )
                    historyRecords.add(
                        HistoryEntity(
                            phoneNumber = lead.normalizedNumber,
                            contactName = contactName,
                            source = lead.source,
                            status = "Saved",
                            details = "Bulk saved to Contacts"
                        )
                    )
                    savedCount++
                    currentProgress++
                    onProgress?.invoke(currentProgress, total)
                }
                for (i in successfulCount until leadsToSave.size) {
                    val (lead, contactName, _) = leadsToSave[i]
                    historyRecords.add(
                        HistoryEntity(
                            phoneNumber = lead.normalizedNumber,
                            contactName = contactName,
                            source = lead.source,
                            status = "Failed",
                            details = "Bulk save failed for this contact"
                        )
                    )
                    currentProgress++
                    onProgress?.invoke(currentProgress, total)
                }
            } else {
                // Fallback: Individual save with skipDuplicateCheck
                for ((lead, contactName, normalized) in leadsToSave) {
                    val res = ContactsHelper.saveContact(context, contactName, normalized, skipDuplicateCheck = true)
                    if (res.isSuccess && res.getOrNull() == true) {
                        leadsToUpdate.add(
                            lead.copy(
                                isSaved = true,
                                status = "SAVED",
                                contactName = contactName,
                                displayName = contactName,
                                updatedAt = now
                            )
                        )
                        historyRecords.add(
                            HistoryEntity(
                                phoneNumber = lead.normalizedNumber,
                                contactName = contactName,
                                source = lead.source,
                                status = "Saved",
                                details = "Bulk saved to Contacts"
                            )
                        )
                        savedCount++
                    } else {
                        val err = res.exceptionOrNull()?.message ?: "Bulk save failed"
                        historyRecords.add(
                            HistoryEntity(
                                phoneNumber = lead.normalizedNumber,
                                contactName = contactName,
                                source = lead.source,
                                status = "Failed",
                                details = err
                            )
                        )
                    }
                    currentProgress++
                    onProgress?.invoke(currentProgress, total)
                }
            }
        }

        // Apply all database updates in a single atomic Room transaction
        database.withTransaction {
            if (leadsToUpdate.isNotEmpty()) {
                leadDao.updateLeads(leadsToUpdate)
            }
            if (historyRecords.isNotEmpty()) {
                historyDao.insertHistoryList(historyRecords)
            }
        }

        onProgress?.invoke(total, total)
        return@withContext BatchSaveResult(savedCount, duplicateCount, false)
    }

    suspend fun removeLead(lead: LeadEntity) {
        leadDao.deleteLeadById(lead.id)
        recordHistory(
            phoneNumber = lead.phoneNumber,
            contactName = lead.contactName,
            source = lead.source,
            status = "Removed",
            details = "Removed from Queue by user"
        )
    }

    suspend fun clearQueue() {
        leadDao.clearQueue()
        recordHistory(
            phoneNumber = "Queue",
            contactName = "N/A",
            source = "User Action",
            status = "Removed",
            details = "Cleared all queued leads"
        )
    }

    suspend fun updateLeadContactName(id: Long, newName: String) {
        val current = leadDao.getQueuedLeadsSnapshot().find { it.id == id } ?: return
        if (newName.isNotBlank()) {
            leadDao.updateLead(current.copy(contactName = newName.trim()))
        }
    }

    suspend fun getFilteredHistoryCount(filter: com.example.data.model.AuditFilter): Int =
        historyDao.getFilteredCount(filter.name)

    suspend fun getHistoryPage(
        filter: com.example.data.model.AuditFilter,
        beforeTimestamp: Long?,
        beforeId: Long?,
        pageSize: Int = 80
    ): List<HistoryEntity> =
        historyDao.getHistoryPage(filter.name, beforeTimestamp, beforeId, pageSize)

    suspend fun getFullHistoryForExport(): List<HistoryEntity> {
        return historyDao.getAllHistoryList()
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    suspend fun setAutoSave(enabled: Boolean) {
        settingsDataStore.setAutoSaveLeads(enabled)
    }

    suspend fun setMonitorWhatsApp(enabled: Boolean) {
        settingsDataStore.setMonitorWhatsApp(enabled)
    }

    suspend fun setMonitorWhatsAppBusiness(enabled: Boolean) {
        settingsDataStore.setMonitorWhatsAppBusiness(enabled)
    }

    suspend fun setIgnoreGroupMessages(enabled: Boolean) {
        settingsDataStore.setIgnoreGroupMessages(enabled)
    }

    suspend fun setCountryCode(countryCode: String) {
        settingsDataStore.setCountryCode(countryCode)
    }

    suspend fun createLead(
        phoneNumber: String,
        displayName: String = "",
        source: LeadSource = LeadSource.MANUAL,
        status: LeadStatus = LeadStatus.NEW,
        notes: String = "",
        tags: String = ""
    ): Result<LeadEntity> = customerWrites.withLock {
        createLeadLocked(phoneNumber, displayName, source, status, notes, tags)
    }

    private suspend fun createLeadLocked(
        phoneNumber: String,
        displayName: String = "",
        source: LeadSource = LeadSource.MANUAL,
        status: LeadStatus = LeadStatus.NEW,
        notes: String = "",
        tags: String = ""
    ): Result<LeadEntity> {
        val license = licenseManager.checkLicense()
        if (!license.isSaveAllowed) {
            val errMsg = when (license) {
                is com.example.data.auth.LicenseStatus.PendingActivation -> license.message
                is com.example.data.auth.LicenseStatus.Stopped -> license.message
                is com.example.data.auth.LicenseStatus.Expired -> license.message
                is com.example.data.auth.LicenseStatus.DeviceLimitExceeded -> license.message
                is com.example.data.auth.LicenseStatus.NotAuthenticated -> license.message
                else -> "عملية الحفظ غير مصرح بها."
            }
            return Result.failure(IllegalStateException(errMsg))
        }

        val currentSettings = settings.first()
        val normalized = CustomerNumbers.manual(phoneNumber, currentSettings.countryCode)
            ?: return Result.failure(IllegalArgumentException("رقم الهاتف غير صالح"))
        if (!PhoneNumberHelper.isValidPhoneNumber(normalized)) {
            return Result.failure(IllegalArgumentException("رقم الهاتف غير صالح"))
        }

        val existing = leadDao.findLeadByNormalizedNumber(normalized)
        if (existing != null) {
            return Result.failure(IllegalStateException("رقم الهاتف مسجل بالفعل"))
        }

        val effectiveName = displayName.trim().ifBlank { ContactNamingHelper.generateContactName(normalized) }
        val now = System.currentTimeMillis()
        val newLead = LeadEntity(
            phoneNumber = phoneNumber.trim(),
            normalizedNumber = normalized,
            displayName = effectiveName,
            contactName = effectiveName,
            source = source.name,
            status = status.name,
            notes = notes.trim(),
            tags = tags.trim(),
            createdAt = now,
            updatedAt = now,
            lastContactAt = null,
            detectedAt = now,
            isSaved = false
        )
        val id = leadDao.insertLead(newLead)
        recordHistory(
            phoneNumber = normalized,
            contactName = effectiveName,
            source = source.name,
            status = status.name,
            details = "Lead created manually/via CRM"
        )
        return Result.success(newLead.copy(id = id))
    }

    suspend fun updateLead(lead: LeadEntity): Result<Unit> = customerWrites.withLock {
        updateLeadLocked(lead)
    }

    private suspend fun updateLeadLocked(lead: LeadEntity): Result<Unit> {
        val currentSettings = settings.first()
        val normalized = if (lead.phoneNumber.isNotBlank()) {
            CustomerNumbers.manual(lead.phoneNumber, currentSettings.countryCode)
                ?: return Result.failure(IllegalArgumentException("رقم الهاتف غير صالح"))
        } else return Result.failure(IllegalArgumentException("رقم الهاتف مطلوب"))

        val duplicate = leadDao.findDuplicateExcludingId(normalized, lead.phoneNumber, lead.id)
        if (duplicate != null) {
            return Result.failure(IllegalStateException("رقم الهاتف مسجل بالفعل لعميل آخر"))
        }

        val now = System.currentTimeMillis()
        val effectiveName = lead.displayName.ifBlank { lead.contactName }
        val updated = lead.copy(
            phoneNumber = lead.phoneNumber.trim(),
            normalizedNumber = normalized,
            displayName = effectiveName.trim(),
            contactName = effectiveName.trim(),
            notes = lead.notes.trim(),
            tags = lead.tags.trim(),
            updatedAt = now
        )
        leadDao.updateLead(updated)
        return Result.success(Unit)
    }

    suspend fun updateLeadStatus(id: Long, newStatus: LeadStatus): Result<Unit> {
        val now = System.currentTimeMillis()
        leadDao.updateLeadStatus(id, newStatus.name, now)
        return Result.success(Unit)
    }

    suspend fun updateLeadDisplayName(id: Long, name: String): Result<Unit> {
        val cleaned = name.trim()
        require(id > 0L && cleaned.isNotEmpty() && cleaned.length <= 120) {
            "Customer name is invalid"
        }
        val affected = leadDao.updateLeadDisplayName(
            id = id, name = cleaned, updatedAt = System.currentTimeMillis()
        )
        return if (affected == 1) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Customer not found"))
        }
    }

    suspend fun updateLeadNotes(id: Long, notes: String): Result<Unit> {
        val now = System.currentTimeMillis()
        leadDao.updateLeadNotes(id, notes.trim(), now)
        return Result.success(Unit)
    }

    suspend fun updateLeadTags(id: Long, tags: String): Result<Unit> {
        val now = System.currentTimeMillis()
        leadDao.updateLeadTags(id, tags.trim(), now)
        return Result.success(Unit)
    }

    suspend fun recordContactInteraction(id: Long) {
        val now = System.currentTimeMillis()
        leadDao.updateLastContactAt(id, now, now)
    }

    suspend fun deleteLead(id: Long) {
        val current = leadDao.getLeadById(id)
        leadDao.deleteLeadById(id)
        if (current != null) {
            recordHistory(
                phoneNumber = current.phoneNumber,
                contactName = current.effectiveName,
                source = current.source,
                status = "Deleted",
                details = "Lead deleted from CRM"
            )
        }
    }

    suspend fun getLeadById(id: Long): LeadEntity? {
        return leadDao.getLeadById(id)
    }

    private suspend fun recordHistory(
        phoneNumber: String,
        contactName: String,
        source: String,
        status: String,
        details: String
    ) {
        historyDao.insertHistory(
            HistoryEntity(
                phoneNumber = phoneNumber,
                contactName = contactName,
                source = source,
                status = status,
                details = details
            )
        )
    }
}
