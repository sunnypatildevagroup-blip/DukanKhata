package com.dukaankhata.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Ledger
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.RangeChoice
import com.dukaankhata.app.domain.RangeResolver
import com.dukaankhata.app.domain.SaveResult
import com.dukaankhata.app.domain.entryType
import com.dukaankhata.app.export.Labels
import com.dukaankhata.app.export.PdfExporter
import com.dukaankhata.app.export.Share
import com.dukaankhata.app.ui.components.AmountField
import com.dukaankhata.app.ui.components.BigButton
import com.dukaankhata.app.ui.components.ConfirmDialog
import com.dukaankhata.app.ui.components.DateTimeField
import com.dukaankhata.app.ui.components.DkTopBar
import com.dukaankhata.app.ui.components.EmptyState
import com.dukaankhata.app.ui.components.MessageDialog
import com.dukaankhata.app.ui.components.RangeSelector
import com.dukaankhata.app.ui.components.SectionCard
import com.dukaankhata.app.ui.components.StatCard
import com.dukaankhata.app.ui.components.TxnRow
import com.dukaankhata.app.ui.components.validationMessage
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun CustomerDetailScreen(
    vm: MainViewModel, shop: ShopProfileEntity, id: String,
    onBack: () -> Unit, onGive: () -> Unit, onReceive: () -> Unit, onEdit: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val customer = remember(snap, id) { snap.customers.find { it.id == id } }
    val entries = remember(snap, id) { snap.entries.filter { it.customerId == id } }

    var menu by remember { mutableStateOf(false) }
    var newestFirst by rememberSaveable { mutableStateOf(true) }
    var rangeChoice by rememberSaveable { mutableStateOf(RangeChoice.ALL) }
    var rangeFrom by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var rangeTo by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var showStatement by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showAdjust by remember { mutableStateOf(false) }
    var archiveAsk by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LedgerEntryEntity?>(null) }
    var voidTarget by remember { mutableStateOf<LedgerEntryEntity?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    if (customer == null) {
        Column(Modifier.fillMaxSize()) {
            DkTopBar("", onBack)
            if (snap.loaded) EmptyState(stringResource(R.string.err_generic), "")
        }
        return
    }

    val outstanding = Ledger.outstanding(entries)
    val withBalances = remember(entries) { Ledger.withBalances(entries) }
    val (from, to) = RangeResolver.resolve(rangeChoice, rangeFrom, rangeTo, System.currentTimeMillis())
    val shown = withBalances.filter { it.first.timestamp in from..to }.let { if (newestFirst) it.reversed() else it }
    val archived = customer.isArchived

    Column(Modifier.fillMaxSize()) {
        DkTopBar(customer.name, onBack, actions = {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.edit_customer)) }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(
                    text = { Text(stringResource(if (archived) R.string.unarchive else R.string.archive)) },
                    onClick = { menu = false; if (archived) vm.setArchived(id, false) else archiveAsk = true }
                )
            }
        })
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard(Modifier.fillMaxWidth()) {
                    if (!customer.phone.isNullOrBlank()) Text(customer.phone, color = DK.Muted)
                    if (!customer.addressOrNote.isNullOrBlank()) Text(customer.addressOrNote, color = DK.Muted)
                    if (archived) Text(stringResource(R.string.archived_banner), color = DK.Coral, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.outstanding), color = DK.Muted)
                    Text(Money.format(outstanding), style = MaterialTheme.typography.displaySmall.tabular(), fontWeight = FontWeight.Bold,
                        color = if (outstanding > 0) DK.Coral else DK.Green)
                    if (outstanding <= 0) Text(stringResource(R.string.cleared), color = DK.Green)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.total_credit), Money.format(Ledger.creditTotal(entries)), Modifier.weight(1f), DK.Coral)
                    StatCard(stringResource(R.string.total_payments), Money.format(Ledger.receivedTotal(entries)), Modifier.weight(1f), DK.Green)
                }
            }
            val adj = Ledger.adjustmentTotal(entries)
            if (adj != 0L) item { StatCard(stringResource(R.string.adjustments), Money.format(adj), Modifier.fillMaxWidth()) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigButton(stringResource(R.string.give_udhar), onGive, Modifier.weight(1f), enabled = !archived, container = DK.Coral)
                    BigButton(stringResource(R.string.receive_payment), onReceive, Modifier.weight(1f), enabled = !archived)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showStatement = true }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.statement), maxLines = 1) }
                    OutlinedButton(onClick = { showReminder = true }, modifier = Modifier.weight(1f), enabled = outstanding > 0) {
                        Text(stringResource(R.string.reminder), maxLines = 1)
                    }
                    OutlinedButton(onClick = { showAdjust = true }, modifier = Modifier.weight(1f), enabled = !archived) {
                        Text(stringResource(R.string.adjust), maxLines = 1)
                    }
                }
            }
            item { Text(stringResource(R.string.history), style = MaterialTheme.typography.titleMedium) }
            item {
                RangeSelector(listOf(RangeChoice.ALL, RangeChoice.THIS_MONTH, RangeChoice.LAST_30, RangeChoice.CUSTOM),
                    rangeChoice, { rangeChoice = it }, rangeFrom, rangeTo, { rangeFrom = it }, { rangeTo = it })
            }
            item {
                FilterChip(selected = newestFirst, onClick = { newestFirst = !newestFirst },
                    label = { Text(stringResource(if (newestFirst) R.string.newest_first else R.string.oldest_first)) })
            }
            if (shown.isEmpty()) {
                item { EmptyState(stringResource(R.string.no_transactions_yet), stringResource(R.string.empty_history_body)) }
            } else {
                items(shown, key = { it.first.id }) { (e, bal) ->
                    TxnRow(e.referenceNumber?.takeIf { it.isNotBlank() }?.let { "#$it" } ?: "", e, balance = bal, onClick = { selected = e })
                    HorizontalDivider(color = DK.Divider)
                }
            }
        }
    }

    selected?.let { e ->
        EntryDetailDialog(
            e = e, canVoid = !e.isVoided && !archived,
            onShareReceipt = {
                scope.launch {
                    try {
                        val r = vm.receipt(e.id)
                        if (r != null) {
                            val f = withContext(Dispatchers.IO) { PdfExporter.receipt(ctx, shop, r.customer, r.entry, r.balanceAfter) }
                            Share.file(ctx, f, "application/pdf", ctx.getString(R.string.share_receipt))
                        }
                    } catch (ex: Exception) { problem = ctx.getString(R.string.err_generic) }
                }
            },
            onVoid = { voidTarget = e; selected = null },
            onDismiss = { selected = null }
        )
    }
    voidTarget?.let { t ->
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { voidTarget = null },
            title = { Text(stringResource(R.string.void_entry)) },
            text = {
                Column {
                    Text(stringResource(R.string.void_explain), color = DK.Muted)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = reason, onValueChange = { reason = it; err = null }, label = { Text(stringResource(R.string.void_reason)) },
                        isError = err != null, supportingText = { if (err != null) Text(err!!) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (reason.isBlank()) { err = ctx.getString(R.string.err_reason); return@TextButton }
                    vm.voidEntry(t.id, reason) { res ->
                        when (res) {
                            is SaveResult.Ok -> voidTarget = null
                            is SaveResult.Invalid -> err = validationMessage(ctx, res.error, res.maxPaise)
                            SaveResult.Failed -> err = ctx.getString(R.string.err_generic)
                        }
                    }
                }) { Text(stringResource(R.string.void_entry)) }
            },
            dismissButton = { TextButton(onClick = { voidTarget = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showStatement) {
        StatementDialog(onDismiss = { showStatement = false }) { f, t ->
            showStatement = false
            scope.launch {
                try {
                    val file = withContext(Dispatchers.IO) { PdfExporter.statement(ctx, shop, customer, entries, f, t) }
                    Share.file(ctx, file, "application/pdf", ctx.getString(R.string.share_statement))
                } catch (ex: Exception) { problem = ctx.getString(R.string.err_generic) }
            }
        }
    }
    if (showReminder) ReminderDialog(customer, outstanding, shop.shopName) { showReminder = false }
    if (showAdjust) {
        AdjustDialog(onDismiss = { showAdjust = false }) { signed, reason, ts, onError ->
            vm.adjust(id, signed, reason, ts) { res ->
                when (res) {
                    is SaveResult.Ok -> showAdjust = false
                    is SaveResult.Invalid -> onError(validationMessage(ctx, res.error, res.maxPaise))
                    SaveResult.Failed -> onError(ctx.getString(R.string.err_generic))
                }
            }
        }
    }
    if (archiveAsk) {
        ConfirmDialog(
            title = stringResource(R.string.archive),
            text = if (outstanding > 0) stringResource(R.string.archive_owes, Money.format(outstanding)) else stringResource(R.string.archive_msg),
            confirmLabel = stringResource(R.string.archive),
            onConfirm = { archiveAsk = false; vm.setArchived(id, true); onBack() },
            onDismiss = { archiveAsk = false }
        )
    }
    problem?.let { MessageDialog(stringResource(R.string.cannot_save), it) { problem = null } }
}

@Composable
private fun EntryDetailDialog(e: LedgerEntryEntity, canVoid: Boolean, onShareReceipt: () -> Unit, onVoid: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val shareable = !e.isVoided && (e.entryType() == EntryType.CREDIT_GIVEN || e.entryType() == EntryType.PAYMENT_RECEIVED)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Labels.type(ctx, e)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(Money.format(e.amountPaise), style = MaterialTheme.typography.titleLarge.tabular())
                Text(Fmt.dateTime(e.timestamp), color = DK.Muted)
                Text(stringResource(R.string.pdf_receipt_no) + ": " + Labels.receiptNo(e), color = DK.Muted)
                Labels.method(ctx, e.paymentMethod).takeIf { it.isNotEmpty() }?.let { Text(stringResource(R.string.payment_method) + ": " + it) }
                e.referenceNumber?.let { Text(stringResource(R.string.bill_ref_optional).substringBefore(" (") + ": " + it) }
                e.note?.let { Text(it) }
                if (e.isVoided) Text(stringResource(R.string.voided) + ": " + (e.voidReason ?: ""), color = DK.Coral)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        dismissButton = {
            Row {
                if (shareable) TextButton(onClick = onShareReceipt) { Text(stringResource(R.string.share_receipt)) }
                if (canVoid) TextButton(onClick = onVoid) { Text(stringResource(R.string.void_entry), color = DK.Coral) }
            }
        }
    )
}

@Composable
private fun StatementDialog(onDismiss: () -> Unit, onShare: (Long, Long) -> Unit) {
    var choice by remember { mutableStateOf(RangeChoice.ALL) }
    var cf by remember { mutableStateOf(System.currentTimeMillis()) }
    var ct by remember { mutableStateOf(System.currentTimeMillis()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_statement)) },
        text = { RangeSelector(listOf(RangeChoice.ALL, RangeChoice.THIS_MONTH, RangeChoice.CUSTOM), choice, { choice = it }, cf, ct, { cf = it }, { ct = it }) },
        confirmButton = {
            TextButton(onClick = {
                val (f, t) = RangeResolver.resolve(choice, cf, ct, System.currentTimeMillis())
                onShare(f, t)
            }) { Text(stringResource(R.string.share_pdf)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun ReminderDialog(customer: CustomerEntity, outstanding: Long, shopName: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var hindi by remember { mutableStateOf(Locale.getDefault().language == "hi") }
    var text by remember(hindi) { mutableStateOf(Labels.reminderText(ctx, hindi, customer.name, outstanding, shopName)) }
    val title = stringResource(R.string.reminder)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.reminder_help), color = DK.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !hindi, onClick = { hindi = false }, label = { Text("English") })
                    FilterChip(selected = hindi, onClick = { hindi = true }, label = { Text("Hindi") })
                }
                OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 4, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { Share.text(ctx, text, title) }) { Text(stringResource(R.string.share_other)) }
                TextButton(onClick = { Share.whatsApp(ctx, customer.phone, text, title) }) { Text(stringResource(R.string.share_whatsapp)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun AdjustDialog(onDismiss: () -> Unit, onSave: (Long, String, Long, (String) -> Unit) -> Unit) {
    val ctx = LocalContext.current
    var increase by remember { mutableStateOf(true) }
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var ts by remember { mutableStateOf(System.currentTimeMillis()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.adjust)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.adjust_help), color = DK.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = increase, onClick = { increase = true }, label = { Text(stringResource(R.string.adjust_increase)) })
                    FilterChip(selected = !increase, onClick = { increase = false }, label = { Text(stringResource(R.string.adjust_decrease)) })
                }
                AmountField(amount, { amount = it; error = null }, stringResource(R.string.amount_rupees), null)
                OutlinedTextField(value = reason, onValueChange = { reason = it; error = null },
                    label = { Text(stringResource(R.string.adjust_reason)) }, modifier = Modifier.fillMaxWidth())
                DateTimeField(stringResource(R.string.date_time), ts, { ts = it })
                if (error != null) Text(error!!, color = DK.Coral)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = Money.parse(amount)
                if (p == null || p <= 0L) { error = ctx.getString(R.string.err_amount); return@TextButton }
                onSave(if (increase) p else -p, reason, ts) { error = it }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
