package com.example

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.database.entity.LeadEntity
import com.example.data.model.*
import com.example.ui.screens.LeadsScreen
import com.example.ui.theme.WALeadSaverTheme
import com.example.util.CustomerNumbers
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.example.data.database.AppDatabase
import com.example.data.repository.LeadRepository
import com.example.data.datastore.SettingsDataStore
import org.junit.Rule
import org.junit.Test

class CustomerDeskTest {
    @get:Rule val ui = createComposeRule()

    @Test fun concurrentRepositoryWrites() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val db = androidx.room.Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        try {
            val settings = SettingsDataStore(ctx)
            val repos = List(2) { LeadRepository(ctx, db, settings).apply {
                licenseManager.testLicenseOverride = com.example.data.auth.LicenseStatus.Active
            } }
            runBlocking {
                val results = List(12) { i ->
                    async(Dispatchers.IO) {
                        repos[i % 2].createLead(if (i % 2 == 0) "+967771582643" else "٠٠٩٦٧٧٧١٥٨٢٦٤٣")
                    }
                }.awaitAll()
                org.junit.Assert.assertEquals(1, results.count { it.isSuccess })
                org.junit.Assert.assertEquals(11, results.count { it.exceptionOrNull()?.message == "رقم الهاتف مسجل بالفعل" })
                org.junit.Assert.assertEquals(1, db.leadDao().getAllLeads().first().size)
            }
        } finally { db.close() }
    }

    @Test fun searchFilterAndCancelExport() {
        val sample = LeadEntity(id = 1L, phoneNumber = "771582643", normalizedNumber = "+967771582643", displayName = "عميل اختبار")
        ui.setContent {
            var query by remember { mutableStateOf("") }
            var date by remember { mutableStateOf(DateFilter.ALL) }
            val rows = listOf(sample).filter { query.isEmpty() || CustomerNumbers.matches(it, CustomerNumbers.queryDigits(query).orEmpty()) }
            WALeadSaverTheme {
                LeadsScreen(rows, 1, query, null, null, date, SortOrder.NEWEST,
                    { query = it }, {}, {}, { date = it }, {}, {}, {}, {}, { _, _ -> }, { _, _, _, _, _, _ -> })
            }
        }
        val input = ui.onNodeWithTag("leads_search_input")
        input.performTextReplacement("٨٨٢")
        ui.onNodeWithTag("customer_export").assertIsNotEnabled()
        input.performTextReplacement("٠٠٩٦٧ ٧٧١")
        ui.onNodeWithTag("customer_export").assertIsEnabled().performClick()
        ui.onNodeWithText("تصدير نتائج البحث").assertIsDisplayed()
        ui.onNodeWithText("إلغاء").performClick()
        ui.onNodeWithText("تصدير نتائج البحث").assertDoesNotExist()
        ui.onNodeWithTag("leads_sort_btn").performClick()
        ui.onNodeWithText("اليوم").performClick()
        ui.onNodeWithText("✓ اليوم").assertExists()
    }
}
