package com.example.util

import com.example.data.database.entity.LeadEntity
import com.example.data.model.CaptureEvaluation
import org.junit.Assert.*
import org.junit.Test

class NativeCustomerTest {
    private val number = "+967771582643"
    private val lead = LeadEntity(phoneNumber = "771582643", normalizedNumber = number)
    private fun evaluate(title: String, body: String = "", group: Boolean = false) =
        CaptureReviewEngine.evaluateNotification(group, true, title, body, "", "", "", "WhatsApp", "+967")

    @Test fun sameIdentity() {
        listOf("٧٧١ ٥٨٢ ٦٤٣", "۷۷۱۵۸۲۶۴۳", "00967-771582643", number, "0771582643").forEach {
            assertEquals(number, CustomerNumbers.manual(it, "+967"))
        }
        listOf("order 771582643", "12+3456789", "123-456", "++967771582643").forEach {
            assertNull(CustomerNumbers.manual(it, "+967"))
        }
    }

    @Test fun internationalSearch() {
        assertTrue(CustomerNumbers.matches(lead, CustomerNumbers.queryDigits("٠٠٩٦٧ ٧٧١")!!))
        assertFalse(CustomerNumbers.matches(lead, "882"))
        assertNull(CustomerNumbers.queryDigits("طلب 55"))
    }

    @Test fun reviewCannotBeBulkSaved() {
        assertEquals(1, CustomerNumbers.bulkCandidates(listOf(lead, lead.copy(id = 2))).size)
        assertTrue(CustomerNumbers.bulkCandidates(listOf(lead, lead.copy(tags = "NEEDS_REVIEW"))).isEmpty())
    }

    @Test fun directOnly() {
        assertTrue(evaluate(number).single() is CaptureEvaluation.Confirmed)
        assertTrue(evaluate("اسم $number").single() is CaptureEvaluation.NeedsReview)
        assertTrue(evaluate("اسم", number).single() is CaptureEvaluation.NeedsReview)
        assertTrue(evaluate(number, group = true).none { it is CaptureEvaluation.Confirmed })
    }

    @Test fun partialBatchDoesNotMarkTheWrongCustomers() {
        val rows = (1..51).map { "sample" to "fixture-$it" }
        var calls = 0
        val saved = ContactsHelper.confirmedContactNumbers(rows + rows.last()) {
            if (++calls == 1) throw java.io.IOException("unknown outcome")
        }
        assertEquals(2, calls)
        assertEquals(setOf("fixture-51"), saved)
    }

    @Test fun csvMinimizesData() {
        val writer = java.io.StringWriter()
        CsvExportHelper.writeCustomers(writer, listOf(lead.copy(displayName = "=1+2", notes = "private-note", tags = "private-tag")))
        val text = writer.toString()
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains("\"'=1+2\""))
        assertTrue(text.contains("\"'$number\""))
        assertFalse(text.contains("private-"))
        assertEquals("\"'\u200f=2\"", CsvExportHelper.csvCell("\u200f=2"))
        assertEquals("\"a,\"\"b\"", CsvExportHelper.csvCell("a,\"b"))
    }
}
