package com.dukaankhata.app.export

import android.content.Context
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.domain.CustomerSummary
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.PayMethod
import com.dukaankhata.app.domain.entryType

object Labels {
    fun type(ctx: Context, e: LedgerEntryEntity): String = ctx.getString(
        when (e.entryType()) {
            EntryType.OPENING_BALANCE -> R.string.type_opening
            EntryType.CREDIT_GIVEN -> R.string.type_credit
            EntryType.PAYMENT_RECEIVED -> R.string.type_payment
            EntryType.ADJUSTMENT -> R.string.type_adjust
        }
    )

    fun method(ctx: Context, name: String?): String = when (name) {
        PayMethod.CASH.name -> ctx.getString(R.string.pm_cash)
        PayMethod.UPI.name -> ctx.getString(R.string.pm_upi)
        PayMethod.BANK_TRANSFER.name -> ctx.getString(R.string.pm_bank)
        PayMethod.OTHER.name -> ctx.getString(R.string.pm_other)
        else -> ""
    }

    fun receiptNo(e: LedgerEntryEntity) = "DK-" + e.id.take(8).uppercase()

    fun reminderText(ctx: Context, hindi: Boolean, name: String, paise: Long, shop: String): String =
        ctx.getString(if (hindi) R.string.reminder_tpl_hi else R.string.reminder_tpl_en, name, Money.format(paise), shop)

    /** Customers that still owe money, highest first. */
    fun owing(list: List<CustomerSummary>) = list.filter { it.outstanding > 0 }.sortedByDescending { it.outstanding }
}
