package com.dukaankhata.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.CustomerSummary
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Ledger
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.PeriodReport
import com.dukaankhata.app.domain.entryType
import java.io.File
import java.io.FileOutputStream

/** Minimal A4 text layout on top of android.graphics.pdf.PdfDocument (no extra libraries). */
class PdfWriter(private val footer: (Int) -> String) {
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var pageNo = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val width = 595
    val height = 842
    val margin = 40f
    var y = 0f
        private set

    init { newPage() }

    private fun newPage() {
        endPage()
        pageNo++
        val p = doc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNo).create())
        page = p
        canvas = p.canvas
        y = margin
    }

    private fun endPage() {
        val p = page ?: return
        setPaint(9f, false, Color.GRAY)
        paint.textAlign = Paint.Align.CENTER
        canvas!!.drawText(footer(pageNo), width / 2f, height - 20f, paint)
        doc.finishPage(p)
        page = null
    }

    private fun setPaint(size: Float, bold: Boolean, color: Int) {
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.color = color
        paint.textAlign = Paint.Align.LEFT
    }

    private fun ensure(h: Float) { if (y + h > height - margin - 20) newPage() }
    fun gap(h: Float) { y += h }

    private fun fit(s: String, maxW: Float): String {
        if (paint.measureText(s) <= maxW) return s
        val n = paint.breakText(s, true, maxW - paint.measureText("..."), null)
        return s.take(n) + "..."
    }

    fun line(s: String, size: Float = 12f, bold: Boolean = false, color: Int = Color.BLACK, center: Boolean = false) {
        ensure(size + 6)
        setPaint(size, bold, color)
        if (center) paint.textAlign = Paint.Align.CENTER
        val x = if (center) width / 2f else margin
        canvas!!.drawText(fit(s, width - 2 * margin), x, y + size, paint)
        y += size + 6
    }

    fun paragraph(s: String, size: Float = 11f, bold: Boolean = false, color: Int = Color.BLACK) {
        setPaint(size, bold, color)
        var rest = s
        while (rest.isNotEmpty()) {
            val n = paint.breakText(rest, true, width - 2 * margin, null).coerceAtLeast(1)
            ensure(size + 6)
            setPaint(size, bold, color)
            canvas!!.drawText(rest.take(n), margin, y + size, paint)
            y += size + 6
            rest = rest.drop(n)
        }
    }

    fun row(left: String, right: String, size: Float = 12f, bold: Boolean = false, color: Int = Color.BLACK) {
        ensure(size + 6)
        setPaint(size, bold, color)
        val rw = paint.measureText(right)
        canvas!!.drawText(fit(left, width - 2 * margin - rw - 12), margin, y + size, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas!!.drawText(right, width - margin, y + size, paint)
        y += size + 6
    }

    fun cols(cells: List<String>, xs: List<Float>, rights: List<Boolean>, size: Float = 10f, bold: Boolean = false) {
        ensure(size + 6)
        setPaint(size, bold, Color.BLACK)
        for (i in cells.indices) {
            val end = if (i + 1 < xs.size) xs[i + 1] - 6f else width - margin
            val w = end - xs[i]
            val t = fit(cells[i], w)
            if (rights[i]) {
                paint.textAlign = Paint.Align.RIGHT
                canvas!!.drawText(t, xs[i] + w, y + size, paint)
            } else {
                paint.textAlign = Paint.Align.LEFT
                canvas!!.drawText(t, xs[i], y + size, paint)
            }
        }
        y += size + 6
    }

    fun rule() {
        ensure(8f)
        paint.color = Color.LTGRAY
        paint.strokeWidth = 1f
        canvas!!.drawLine(margin, y + 2, width - margin, y + 2, paint)
        y += 8
    }

    fun image(bmp: Bitmap, h: Float) {
        ensure(h + 8)
        val w = h * bmp.width / bmp.height
        canvas!!.drawBitmap(bmp, null, android.graphics.RectF(margin, y, margin + w, y + h), paint)
        y += h + 8
    }

    fun finish(file: File) {
        endPage()
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }
}

object PdfExporter {
    private fun logo(ctx: Context): Bitmap? =
        File(ctx.filesDir, "logo.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    private fun header(ctx: Context, w: PdfWriter, shop: ShopProfileEntity) {
        logo(ctx)?.let { w.image(it, 48f) }
        w.line(shop.shopName, 20f, true)
        shop.address?.takeIf { it.isNotBlank() }?.let { w.line(it, 10f, color = Color.DKGRAY) }
        val contact = listOfNotNull(shop.ownerName?.takeIf { it.isNotBlank() }, shop.phone?.takeIf { it.isNotBlank() }).joinToString("  |  ")
        if (contact.isNotEmpty()) w.line(contact, 10f, color = Color.DKGRAY)
        w.rule()
        w.gap(6f)
    }

    private fun footer(ctx: Context): (Int) -> String = { n -> ctx.getString(R.string.pdf_page, n) }

    fun receipt(ctx: Context, shop: ShopProfileEntity, customer: CustomerEntity, e: LedgerEntryEntity, balanceAfter: Long): File {
        val w = PdfWriter(footer(ctx))
        header(ctx, w, shop)
        val isPayment = e.entryType() == EntryType.PAYMENT_RECEIVED
        w.line(ctx.getString(if (isPayment) R.string.pdf_payment_receipt else R.string.pdf_udhar_receipt), 18f, true)
        w.gap(6f)
        w.row(ctx.getString(R.string.pdf_receipt_no), Labels.receiptNo(e))
        w.row(ctx.getString(R.string.pdf_date), Fmt.dateTime(e.timestamp))
        w.row(ctx.getString(R.string.pdf_customer), customer.name)
        customer.phone?.takeIf { it.isNotBlank() }?.let { w.row(ctx.getString(R.string.pdf_phone), it) }
        w.rule()
        w.row(ctx.getString(R.string.pdf_amount), Money.format(e.amountPaise), 16f, true)
        if (isPayment) Labels.method(ctx, e.paymentMethod).takeIf { it.isNotEmpty() }?.let { w.row(ctx.getString(R.string.pdf_method), it) }
        e.referenceNumber?.let { w.row(ctx.getString(R.string.pdf_reference), it) }
        e.note?.let { w.row(ctx.getString(R.string.pdf_note), it) }
        w.rule()
        w.row(ctx.getString(R.string.pdf_balance_after), Money.format(balanceAfter), 13f, true)
        w.gap(16f)
        shop.receiptFooter?.takeIf { it.isNotBlank() }?.let { w.paragraph(it, 11f) }
        w.gap(10f)
        w.paragraph(ctx.getString(R.string.pdf_disclaimer), 9f, color = Color.GRAY)
        val f = Share.newFile(ctx, "receipt-${Labels.receiptNo(e)}.pdf")
        w.finish(f)
        return f
    }

    fun statement(ctx: Context, shop: ShopProfileEntity, customer: CustomerEntity,
                  all: List<LedgerEntryEntity>, from: Long, to: Long): File {
        val w = PdfWriter(footer(ctx))
        header(ctx, w, shop)
        w.line(ctx.getString(R.string.pdf_statement_title), 18f, true)
        w.row(ctx.getString(R.string.pdf_customer), customer.name)
        customer.phone?.takeIf { it.isNotBlank() }?.let { w.row(ctx.getString(R.string.pdf_phone), it) }
        w.row(ctx.getString(R.string.pdf_period), (if (from > 0) Fmt.date(from) else ctx.getString(R.string.all_time)) + " - " + Fmt.date(minOf(to, System.currentTimeMillis())))
        w.rule()
        val inRange = all.filter { it.timestamp in from..to }
        w.row(ctx.getString(R.string.pdf_opening_balance), Money.format(Ledger.balanceBefore(all, from)))
        w.row(ctx.getString(R.string.pdf_total_credit), Money.format(Ledger.creditTotal(inRange)))
        w.row(ctx.getString(R.string.pdf_total_received), Money.format(Ledger.receivedTotal(inRange)))
        val adj = Ledger.adjustmentTotal(inRange)
        if (adj != 0L) w.row(ctx.getString(R.string.pdf_adjustments), Money.format(adj))
        w.row(ctx.getString(R.string.pdf_closing_balance), Money.format(Ledger.balanceAt(all, to)), 13f, true)
        w.rule()
        val xs = listOf(40f, 125f, 215f, 410f, 485f)
        val rights = listOf(false, false, false, true, true)
        w.cols(listOf(ctx.getString(R.string.pdf_col_date), ctx.getString(R.string.pdf_col_type),
            ctx.getString(R.string.pdf_col_details), ctx.getString(R.string.pdf_col_amount), ctx.getString(R.string.pdf_col_balance)),
            xs, rights, 10f, true)
        w.rule()
        Ledger.withBalances(all).filter { it.first.timestamp in from..to }.forEach { (e, bal) ->
            val sign = if (e.entryType() == EntryType.PAYMENT_RECEIVED) "-" else if (e.entryType() == EntryType.ADJUSTMENT && e.amountPaise < 0) "" else "+"
            val amount = if (e.entryType() == EntryType.ADJUSTMENT) Money.format(e.amountPaise) else sign + Money.format(e.amountPaise)
            val type = Labels.type(ctx, e) + if (e.isVoided) " (" + ctx.getString(R.string.pdf_void) + ")" else ""
            val details = listOfNotNull(e.note, e.referenceNumber, e.voidReason).joinToString(" | ")
            w.cols(listOf(Fmt.date(e.timestamp), type, details, amount, Money.format(bal)), xs, rights)
        }
        w.gap(12f)
        w.paragraph(ctx.getString(R.string.pdf_disclaimer), 9f, color = Color.GRAY)
        val f = Share.newFile(ctx, "statement-${customer.id.take(6)}.pdf")
        w.finish(f)
        return f
    }

    fun report(ctx: Context, shop: ShopProfileEntity, from: Long, to: Long, report: PeriodReport,
               outstandingNow: Long, customerWise: List<CustomerSummary>): File {
        val w = PdfWriter(footer(ctx))
        header(ctx, w, shop)
        w.line(ctx.getString(R.string.pdf_report_title), 18f, true)
        w.row(ctx.getString(R.string.pdf_period), (if (from > 0) Fmt.date(from) else ctx.getString(R.string.all_time)) + " - " + Fmt.date(minOf(to, System.currentTimeMillis())))
        w.rule()
        w.row(ctx.getString(R.string.pdf_given), Money.format(report.given), 13f, true)
        w.row(ctx.getString(R.string.pdf_received), Money.format(report.received), 13f, true)
        w.row(ctx.getString(R.string.pdf_outstanding_now), Money.format(outstandingNow), 13f, true)
        w.gap(8f)
        w.line(ctx.getString(R.string.pdf_daily), 13f, true)
        report.daily.forEach { w.row(Fmt.day(it.date), Money.format(it.given) + "  /  " + Money.format(it.received), 10f) }
        w.gap(8f)
        w.line(ctx.getString(R.string.pdf_monthly), 13f, true)
        report.monthly.forEach { w.row(Fmt.month(it.month), Money.format(it.given) + "  /  " + Money.format(it.received), 10f) }
        w.gap(8f)
        w.line(ctx.getString(R.string.pdf_customerwise), 13f, true)
        customerWise.forEach { w.row(it.customer.name, Money.format(it.outstanding), 10f) }
        w.gap(10f)
        w.paragraph(ctx.getString(R.string.pdf_disclaimer), 9f, color = Color.GRAY)
        val f = Share.newFile(ctx, "report.pdf")
        w.finish(f)
        return f
    }
}
