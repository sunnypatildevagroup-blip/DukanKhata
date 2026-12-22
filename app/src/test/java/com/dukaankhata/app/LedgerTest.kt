package com.dukaankhata.app

import com.dukaankhata.app.TestData.entry
import com.dukaankhata.app.domain.EntryType.ADJUSTMENT
import com.dukaankhata.app.domain.EntryType.CREDIT_GIVEN
import com.dukaankhata.app.domain.EntryType.OPENING_BALANCE
import com.dukaankhata.app.domain.EntryType.PAYMENT_RECEIVED
import com.dukaankhata.app.domain.Ledger
import com.dukaankhata.app.domain.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerTest {
    @Test fun balanceWithMultipleCreditAndPayment() {
        val list = listOf(entry(CREDIT_GIVEN, 5000), entry(PAYMENT_RECEIVED, 2000), entry(CREDIT_GIVEN, 1500))
        assertEquals(450000L, Ledger.outstanding(list))
    }

    @Test fun balanceWithOpeningBalance() {
        val list = listOf(entry(OPENING_BALANCE, 1000), entry(CREDIT_GIVEN, 2000), entry(PAYMENT_RECEIVED, 500))
        assertEquals(250000L, Ledger.outstanding(list))
    }

    @Test fun partialPayment() {
        val credit = entry(CREDIT_GIVEN, 1000, ts = 1000)
        assertNull(Ledger.validatePayment(listOf(credit), 40000, 2000))
        assertEquals(60000L, Ledger.outstanding(listOf(credit, entry(PAYMENT_RECEIVED, 400, ts = 2000))))
    }

    @Test fun adjustmentsAreSignedAndVoidedEntriesAreIgnored() {
        val credit = entry(CREDIT_GIVEN, 1000)
        assertEquals(120000L, Ledger.outstanding(listOf(credit, entry(ADJUSTMENT, 200))))
        assertEquals(70000L, Ledger.outstanding(listOf(credit, entry(ADJUSTMENT, -300))))
        assertEquals(100000L, Ledger.outstanding(listOf(credit, entry(PAYMENT_RECEIVED, 400, voided = true))))
    }

    @Test fun zeroAndNegativeAmountsAreRejected() {
        assertEquals(ValidationError.AMOUNT, Ledger.validateCredit(0)?.error)
        assertEquals(ValidationError.AMOUNT, Ledger.validateCredit(-500)?.error)
        assertNull(Ledger.validateCredit(1))
        assertEquals(ValidationError.AMOUNT, Ledger.validatePayment(emptyList(), 0, 1)?.error)
        assertEquals(ValidationError.AMOUNT, Ledger.validatePayment(emptyList(), -1, 1)?.error)
    }

    @Test fun overpaymentIsBlockedAndShowsMaximum() {
        val credit = entry(CREDIT_GIVEN, 1000, ts = 1000)
        val v = Ledger.validatePayment(listOf(credit), 150000, 2000)
        assertEquals(ValidationError.OVERPAYMENT, v?.error)
        assertEquals(100000L, v?.maxPaise)
        assertNull(Ledger.validatePayment(listOf(credit), 100000, 2000))
    }

    @Test fun paymentDatedBeforeTheCreditIsBlocked() {
        val credit = entry(CREDIT_GIVEN, 1000, ts = 5000)
        assertEquals(0L, Ledger.maxPayable(listOf(credit), 1000))
        assertEquals(ValidationError.OVERPAYMENT, Ledger.validatePayment(listOf(credit), 100, 1000)?.error)
    }

    @Test fun adjustmentNeedsReasonAndCannotMakeBalanceNegative() {
        val credit = entry(CREDIT_GIVEN, 1000, ts = 1000)
        assertEquals(ValidationError.REASON_REQUIRED, Ledger.validateAdjustment(listOf(credit), 5000, " ", 2000)?.error)
        assertEquals(ValidationError.AMOUNT, Ledger.validateAdjustment(listOf(credit), 0, "typo", 2000)?.error)
        assertEquals(ValidationError.NEGATIVE_BALANCE, Ledger.validateAdjustment(listOf(credit), -200000, "typo", 2000)?.error)
        assertNull(Ledger.validateAdjustment(listOf(credit), -50000, "typo", 2000))
    }

    @Test fun voidingKeepsHistoryAndNeverAllowsNegativeBalance() {
        val credit = entry(CREDIT_GIVEN, 1000, ts = 1000)
        val pay = entry(PAYMENT_RECEIVED, 1000, ts = 2000)
        val all = listOf(credit, pay)
        assertEquals(ValidationError.NEGATIVE_BALANCE, Ledger.validateVoid(all, credit, "wrong entry")?.error)
        assertNull(Ledger.validateVoid(all, pay, "wrong entry"))
        assertEquals(ValidationError.REASON_REQUIRED, Ledger.validateVoid(all, pay, "")?.error)
        val voided = pay.copy(isVoided = true, voidReason = "wrong entry")
        assertEquals(100000L, Ledger.outstanding(listOf(credit, voided)))
        assertEquals(ValidationError.ALREADY_VOIDED, Ledger.validateVoid(listOf(credit, voided), voided, "again")?.error)
        assertEquals(2, Ledger.withBalances(listOf(credit, voided)).size)
    }

    @Test fun runningBalancesFollowDateOrder() {
        val a = entry(CREDIT_GIVEN, 300, ts = 3000)
        val b = entry(CREDIT_GIVEN, 100, ts = 1000)
        val c = entry(PAYMENT_RECEIVED, 50, ts = 2000)
        val bal = Ledger.withBalances(listOf(a, b, c)).map { it.second }
        assertEquals(listOf(10000L, 5000L, 35000L), bal)
        assertNotNull(Ledger.balanceAt(listOf(a, b, c), 2000))
        assertEquals(5000L, Ledger.balanceAt(listOf(a, b, c), 2000))
        assertEquals(10000L, Ledger.balanceBefore(listOf(a, b, c), 2000))
    }
}
