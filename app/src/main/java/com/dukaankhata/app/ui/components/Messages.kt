package com.dukaankhata.app.ui.components

import android.content.Context
import com.dukaankhata.app.R
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.ValidationError

fun validationMessage(ctx: Context, error: ValidationError, maxPaise: Long): String = when (error) {
    ValidationError.AMOUNT -> ctx.getString(R.string.err_amount)
    ValidationError.OVERPAYMENT -> ctx.getString(R.string.err_overpay, Money.format(maxPaise))
    ValidationError.NEGATIVE_BALANCE -> ctx.getString(R.string.err_negative)
    ValidationError.REASON_REQUIRED -> ctx.getString(R.string.err_reason)
    ValidationError.CUSTOMER_REQUIRED -> ctx.getString(R.string.err_select_customer)
    ValidationError.ARCHIVED -> ctx.getString(R.string.err_archived)
    ValidationError.NOT_FOUND -> ctx.getString(R.string.err_generic)
    ValidationError.ALREADY_VOIDED -> ctx.getString(R.string.err_already_void)
}
