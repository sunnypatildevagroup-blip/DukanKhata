package com.dukaankhata.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.Ledger
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.PayMethod
import com.dukaankhata.app.domain.SaveResult
import com.dukaankhata.app.domain.ValidationError
import com.dukaankhata.app.export.Labels
import com.dukaankhata.app.export.PdfExporter
import com.dukaankhata.app.export.Share
import com.dukaankhata.app.ui.components.AmountField
import com.dukaankhata.app.ui.components.BigButton
import com.dukaankhata.app.ui.components.ClickableField
import com.dukaankhata.app.ui.components.CustomerPickerDialog
import com.dukaankhata.app.ui.components.DateTimeField
import com.dukaankhata.app.ui.components.DkTopBar
import com.dukaankhata.app.ui.components.MessageDialog
import com.dukaankhata.app.ui.components.SectionCard
import com.dukaankhata.app.ui.components.validationMessage
import com.dukaankhata.app.ui.theme.DK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One screen for both "Give Udhar" and "Receive Payment". */
@Composable
fun EntryFormScreen(vm: MainViewModel, shop: ShopProfileEntity, payment: Boolean, presetCustomerId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var customerId by rememberSaveable { mutableStateOf(presetCustomerId) }
    var amount by rememberSaveable { mutableStateOf("") }
    var ts by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf("") }
    var ref by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var customerError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<SaveResult.Ok?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    val customer = snap.customers.find { it.id == customerId }
    val entries = remember(snap, customerId) { snap.entries.filter { it.customerId == customerId } }
    val outstanding = Ledger.outstanding(entries)
    val maxPay = Ledger.maxPayable(entries, ts)

    fun save() {
        if (saving) return
        val cid = customerId
        if (cid == null || customer == null) { customerError = true; return }
        val paise = Money.parse(amount)
        if (paise == null || paise <= 0L) { amountError = ctx.getString(R.string.err_amount); return }
        if (payment) {
            Ledger.validatePayment(entries, paise, ts)?.let { v ->
                amountError = validationMessage(ctx, v.error, v.maxPaise)
                if (v.error == ValidationError.OVERPAYMENT) problem = amountError
                return
            }
        }
        saving = true
        val onResult: (SaveResult) -> Unit = { res ->
            saving = false
            when (res) {
                is SaveResult.Ok -> saved = res
                is SaveResult.Invalid -> {
                    val msg = validationMessage(ctx, res.error, res.maxPaise)
                    if (res.error == ValidationError.OVERPAYMENT || res.error == ValidationError.AMOUNT) amountError = msg else problem = msg
                }
                SaveResult.Failed -> problem = ctx.getString(R.string.err_generic)
            }
        }
        if (payment) vm.receivePayment(cid, paise, ts, method, note, onResult)
        else vm.giveCredit(cid, paise, ts, note, ref, onResult)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        DkTopBar(stringResource(if (payment) R.string.receive_payment else R.string.give_udhar), onClose)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClickableField(
                stringResource(R.string.customer), customer?.name ?: stringResource(R.string.select_customer),
                { showPicker = true }, error = if (customerError) stringResource(R.string.err_select_customer) else null
            )
            if (customer != null) {
                SectionCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.current_outstanding), color = DK.Muted)
                    Text(Money.format(outstanding), color = if (outstanding > 0) DK.Coral else DK.Green,
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    if (payment) Text(stringResource(R.string.max_payable, Money.format(maxPay)), color = DK.Muted)
                }
            }
            AmountField(amount, { amount = it; amountError = null }, stringResource(R.string.amount_rupees), amountError)
            DateTimeField(stringResource(R.string.date_time), ts, { ts = it })
            if (payment) {
                Text(stringResource(R.string.payment_method), color = DK.Muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PayMethod.values().forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(Labels.method(ctx, m.name)) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.ref_note_optional)) },
                    modifier = Modifier.fillMaxWidth())
            } else {
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.description_optional)) },
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ref, onValueChange = { ref = it }, singleLine = true,
                    label = { Text(stringResource(R.string.bill_ref_optional)) }, modifier = Modifier.fillMaxWidth())
            }
            BigButton(stringResource(R.string.save), onClick = { save() }, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                container = if (payment) DK.Green else DK.Coral)
        }
    }

    if (showPicker) {
        CustomerPickerDialog(
            customers = snap.customers,
            onPick = { customerId = it; customerError = false; showPicker = false },
            onQuickAdd = { name, phone, done -> vm.addCustomer(name, phone, null, 0L, ts, null) { id -> done(id) } },
            onDismiss = { showPicker = false }
        )
    }
    problem?.let { MessageDialog(stringResource(R.string.cannot_save), it) { problem = null } }
    saved?.let { ok ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.saved)) },
            text = { Text(stringResource(if (payment) R.string.saved_payment else R.string.saved_credit, Money.format(ok.newBalance))) },
            confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.done)) } },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            val r = vm.receipt(ok.entryId)
                            if (r != null) {
                                val f = withContext(Dispatchers.IO) { PdfExporter.receipt(ctx, shop, r.customer, r.entry, r.balanceAfter) }
                                Share.file(ctx, f, "application/pdf", ctx.getString(R.string.share_receipt))
                            }
                        } catch (e: Exception) {
                            problem = ctx.getString(R.string.err_generic)
                        }
                    }
                }) { Text(stringResource(R.string.share_receipt)) }
            }
        )
    }
}
