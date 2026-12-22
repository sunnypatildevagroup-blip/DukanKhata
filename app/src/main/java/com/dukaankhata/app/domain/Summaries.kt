package com.dukaankhata.app.domain

import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CustomerSummary(
    val customer: CustomerEntity,
    val outstanding: Long,
    val lastActivity: Long?,
    val credit: Long,
    val received: Long
)

enum class SortBy { NAME, BALANCE, RECENT }
enum class FilterBy { ALL, PENDING, CLEARED, ARCHIVED }

object Summaries {
    fun build(customers: List<CustomerEntity>, entries: List<LedgerEntryEntity>): List<CustomerSummary> {
        val byCustomer = entries.groupBy { it.customerId }
        return customers.map { c ->
            val list = byCustomer[c.id].orEmpty()
            CustomerSummary(
                customer = c,
                outstanding = Ledger.outstanding(list),
                lastActivity = list.filter { !it.isVoided }.maxOfOrNull { it.timestamp },
                credit = Ledger.creditTotal(list),
                received = Ledger.receivedTotal(list)
            )
        }
    }

    fun filterSort(list: List<CustomerSummary>, query: String, sort: SortBy, filter: FilterBy): List<CustomerSummary> {
        val q = query.trim().lowercase()
        val qDigits = q.filter { it.isDigit() }
        val filtered = list.filter { s ->
            val archivedOk = if (filter == FilterBy.ARCHIVED) s.customer.isArchived else !s.customer.isArchived
            val stateOk = when (filter) {
                FilterBy.PENDING -> s.outstanding > 0
                FilterBy.CLEARED -> s.outstanding <= 0
                else -> true
            }
            val searchOk = q.isEmpty() || s.customer.name.lowercase().contains(q) ||
                (qDigits.isNotEmpty() && (s.customer.phone ?: "").filter { it.isDigit() }.contains(qDigits))
            archivedOk && stateOk && searchOk
        }
        return when (sort) {
            SortBy.NAME -> filtered.sortedBy { it.customer.name.lowercase() }
            SortBy.BALANCE -> filtered.sortedByDescending { it.outstanding }
            SortBy.RECENT -> filtered.sortedByDescending { it.lastActivity ?: it.customer.createdAt }
        }
    }

    /** An active customer that already uses this phone number (digits compared), or null. */
    fun findDuplicatePhone(customers: List<CustomerEntity>, phone: String?, excludeId: String?): CustomerEntity? {
        val digits = phone.orEmpty().filter { it.isDigit() }
        if (digits.length < 5) return null
        return customers.firstOrNull { it.id != excludeId && !it.isArchived && it.phone.orEmpty().filter { c -> c.isDigit() } == digits }
    }
}

data class DashboardStats(
    val totalOutstanding: Long,
    val receivedThisMonth: Long,
    val activeCustomers: Int,
    val pendingCustomers: Int,
    val recent: List<Pair<LedgerEntryEntity, String>>
)

object Dashboard {
    fun compute(
        customers: List<CustomerEntity>,
        entries: List<LedgerEntryEntity>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        recentCount: Int = 8
    ): DashboardStats {
        val summaries = Summaries.build(customers, entries)
        val month = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val received = entries.filter {
            !it.isVoided && it.type == EntryType.PAYMENT_RECEIVED.name && it.timestamp in start..end
        }.sumOf { it.amountPaise }
        val names = customers.associate { it.id to it.name }
        val recent = entries.sortedWith(compareByDescending<LedgerEntryEntity> { it.timestamp }.thenByDescending { it.createdAt })
            .take(recentCount).map { it to (names[it.customerId] ?: "") }
        val active = summaries.filter { !it.customer.isArchived }
        return DashboardStats(
            totalOutstanding = summaries.sumOf { it.outstanding },
            receivedThisMonth = received,
            activeCustomers = active.size,
            pendingCustomers = active.count { it.outstanding > 0 },
            recent = recent
        )
    }
}

data class DayTotal(val date: LocalDate, val given: Long, val received: Long)
data class MonthTotal(val month: YearMonth, val given: Long, val received: Long)
data class PeriodReport(val given: Long, val received: Long, val daily: List<DayTotal>, val monthly: List<MonthTotal>)

object Reports {
    fun dayStart(d: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        d.atStartOfDay(zone).toInstant().toEpochMilli()

    fun dayEnd(d: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    /** Transaction totals inside [from, to] (inclusive). Opening balances and voided entries are not counted. */
    fun period(entries: List<LedgerEntryEntity>, from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): PeriodReport {
        val inRange = entries.filter {
            !it.isVoided && it.timestamp in from..to &&
                (it.type == EntryType.CREDIT_GIVEN.name || it.type == EntryType.PAYMENT_RECEIVED.name)
        }
        fun day(e: LedgerEntryEntity) = Instant.ofEpochMilli(e.timestamp).atZone(zone).toLocalDate()
        val daily = inRange.groupBy { day(it) }.map { (d, l) ->
            DayTotal(d, l.filter { it.type == EntryType.CREDIT_GIVEN.name }.sumOf { it.amountPaise },
                l.filter { it.type == EntryType.PAYMENT_RECEIVED.name }.sumOf { it.amountPaise })
        }.sortedByDescending { it.date }
        val monthly = daily.groupBy { YearMonth.from(it.date) }.map { (m, l) ->
            MonthTotal(m, l.sumOf { it.given }, l.sumOf { it.received })
        }.sortedByDescending { it.month }
        return PeriodReport(daily.sumOf { it.given }, daily.sumOf { it.received }, daily, monthly)
    }
}
