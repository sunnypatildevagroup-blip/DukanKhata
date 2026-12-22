package com.dukaankhata.app

import com.dukaankhata.app.TestData.customer
import com.dukaankhata.app.TestData.entry
import com.dukaankhata.app.domain.Dashboard
import com.dukaankhata.app.domain.EntryType.CREDIT_GIVEN
import com.dukaankhata.app.domain.EntryType.OPENING_BALANCE
import com.dukaankhata.app.domain.EntryType.PAYMENT_RECEIVED
import com.dukaankhata.app.domain.FilterBy
import com.dukaankhata.app.domain.Reports
import com.dukaankhata.app.domain.SortBy
import com.dukaankhata.app.domain.Summaries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SummariesAndReportsTest {
    private val utc = ZoneId.of("UTC")
    private fun ms(d: String, h: Int = 12) = LocalDate.parse(d).atTime(h, 0).atZone(utc).toInstant().toEpochMilli()

    @Test fun reportUsesOnlyTransactionsInsideTheDateRange() {
        val list = listOf(
            entry(OPENING_BALANCE, 900, ts = ms("2026-12-01")),
            entry(CREDIT_GIVEN, 500, ts = ms("2026-12-10")),
            entry(PAYMENT_RECEIVED, 200, ts = ms("2026-12-10", 15)),
            entry(CREDIT_GIVEN, 700, ts = ms("2026-12-11")),
            entry(CREDIT_GIVEN, 300, ts = ms("2026-12-11", 13), voided = true),
            entry(PAYMENT_RECEIVED, 100, ts = ms("2026-11-30"))
        )
        val r = Reports.period(list, Reports.dayStart(LocalDate.parse("2026-12-10"), utc), Reports.dayEnd(LocalDate.parse("2026-12-11"), utc), utc)
        assertEquals(120000L, r.given)
        assertEquals(20000L, r.received)
        assertEquals(2, r.daily.size)
        assertEquals(LocalDate.parse("2026-12-11"), r.daily.first().date)
        assertEquals(1, r.monthly.size)
        assertEquals(120000L, r.monthly.first().given)
    }

    @Test fun periodTotalsAreNotTheSameAsOutstanding() {
        val list = listOf(entry(OPENING_BALANCE, 900, ts = ms("2026-11-01")), entry(CREDIT_GIVEN, 100, ts = ms("2026-12-10")))
        val r = Reports.period(list, ms("2026-12-01", 0), ms("2026-12-31", 23), utc)
        assertEquals(10000L, r.given)
        assertEquals(100000L, com.dukaankhata.app.domain.Ledger.outstanding(list))
    }

    @Test fun archivedCustomersAreHiddenFromCountsButTheirDuesStayInTheTotal() {
        val customers = listOf(customer("c1", "Asha"), customer("c2", "Ravi", archived = true))
        val entries = listOf(
            entry(CREDIT_GIVEN, 1000, ts = ms("2026-12-10"), customer = "c1"),
            entry(CREDIT_GIVEN, 500, ts = ms("2026-12-10"), customer = "c2"),
            entry(PAYMENT_RECEIVED, 250, ts = ms("2026-12-12"), customer = "c1")
        )
        val d = Dashboard.compute(customers, entries, ms("2026-12-15"), utc)
        assertEquals(1, d.activeCustomers)
        assertEquals(1, d.pendingCustomers)
        assertEquals(125000L, d.totalOutstanding)
        assertEquals(25000L, d.receivedThisMonth)
        assertEquals(3, d.recent.size)
        val s = Summaries.build(customers, entries)
        assertEquals(1, Summaries.filterSort(s, "", SortBy.NAME, FilterBy.ALL).size)
        assertEquals("Ravi", Summaries.filterSort(s, "", SortBy.NAME, FilterBy.ARCHIVED).single().customer.name)
    }

    @Test fun searchSortAndFilters() {
        val customers = listOf(customer("c1", "Asha", "98765 43210"), customer("c2", "Ravi", "9123456789"), customer("c3", "Bina"))
        val entries = listOf(
            entry(CREDIT_GIVEN, 100, ts = 1000, customer = "c1"),
            entry(CREDIT_GIVEN, 900, ts = 2000, customer = "c2"),
            entry(CREDIT_GIVEN, 50, ts = 3000, customer = "c3"),
            entry(PAYMENT_RECEIVED, 50, ts = 4000, customer = "c3")
        )
        val s = Summaries.build(customers, entries)
        assertEquals("Asha", Summaries.filterSort(s, "98765", SortBy.NAME, FilterBy.ALL).single().customer.name)
        assertEquals("Bina", Summaries.filterSort(s, "bin", SortBy.NAME, FilterBy.ALL).single().customer.name)
        assertEquals(listOf("Ravi", "Asha", "Bina"), Summaries.filterSort(s, "", SortBy.BALANCE, FilterBy.ALL).map { it.customer.name })
        assertEquals(listOf("Bina", "Ravi", "Asha"), Summaries.filterSort(s, "", SortBy.RECENT, FilterBy.ALL).map { it.customer.name })
        assertEquals(2, Summaries.filterSort(s, "", SortBy.NAME, FilterBy.PENDING).size)
        assertEquals("Bina", Summaries.filterSort(s, "", SortBy.NAME, FilterBy.CLEARED).single().customer.name)
    }

    @Test fun duplicatePhoneIsDetectedButEditingTheSameCustomerIsFine() {
        val customers = listOf(customer("c1", "Asha", "98765 43210"), customer("c2", "Old", "9000000000", archived = true))
        assertEquals("Asha", Summaries.findDuplicatePhone(customers, "9876543210", null)?.name)
        assertNull(Summaries.findDuplicatePhone(customers, "9876543210", "c1"))
        assertNull(Summaries.findDuplicatePhone(customers, "9000000000", null))
        assertNull(Summaries.findDuplicatePhone(customers, "", null))
        assertNotNull(customers)
    }
}
