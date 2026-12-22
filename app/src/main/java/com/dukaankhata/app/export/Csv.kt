package com.dukaankhata.app.export

import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.domain.CustomerSummary
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.PeriodReport
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Csv {
    // Text that starts with = + - @ could run as a formula in a spreadsheet, so it is prefixed with a quote.
    private fun esc(s: String?): String {
        var v = s ?: ""
        if (v.isNotEmpty() && v[0] in "=+-@") v = "'$v"
        return if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private fun time(ms: Long) = fmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    fun transactions(customers: List<CustomerEntity>, entries: List<LedgerEntryEntity>): String {
        val byId = customers.associateBy { it.id }
        val sb = StringBuilder("Date,Customer,Phone,Type,Amount (INR),Method,Reference,Note,Status,Void reason\n")
        entries.sortedBy { it.timestamp }.forEach {
            val c = byId[it.customerId]
            sb.append(time(it.timestamp)).append(',').append(esc(c?.name)).append(',').append(esc(c?.phone)).append(',')
                .append(it.type).append(',').append(Money.plain(it.amountPaise)).append(',').append(esc(it.paymentMethod))
                .append(',').append(esc(it.referenceNumber)).append(',').append(esc(it.note)).append(',')
                .append(if (it.isVoided) "VOID" else "OK").append(',').append(esc(it.voidReason)).append('\n')
        }
        return sb.toString()
    }

    fun report(from: Long, to: Long, report: PeriodReport, outstandingNow: Long, customerWise: List<CustomerSummary>): String {
        val sb = StringBuilder()
        sb.append("Period,").append(if (from > 0) time(from) else "All time").append(" to ").append(time(minOf(to, System.currentTimeMillis()))).append('\n')
        sb.append("Udhar given in period (INR),").append(Money.plain(report.given)).append('\n')
        sb.append("Payments received in period (INR),").append(Money.plain(report.received)).append('\n')
        sb.append("Outstanding now - all customers (INR),").append(Money.plain(outstandingNow)).append("\n\n")
        sb.append("Day,Udhar given,Payments received\n")
        report.daily.forEach { sb.append(it.date).append(',').append(Money.plain(it.given)).append(',').append(Money.plain(it.received)).append('\n') }
        sb.append("\nMonth,Udhar given,Payments received\n")
        report.monthly.forEach { sb.append(it.month).append(',').append(Money.plain(it.given)).append(',').append(Money.plain(it.received)).append('\n') }
        sb.append("\nCustomer,Phone,Outstanding now (INR)\n")
        customerWise.forEach { sb.append(esc(it.customer.name)).append(',').append(esc(it.customer.phone)).append(',').append(Money.plain(it.outstanding)).append('\n') }
        return sb.toString()
    }
}
