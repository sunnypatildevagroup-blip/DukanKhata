package com.dukaankhata.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.Dashboard
import com.dukaankhata.app.domain.FilterBy
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.SortBy
import com.dukaankhata.app.domain.Summaries
import com.dukaankhata.app.ui.components.BigButton
import com.dukaankhata.app.ui.components.ClickableField
import com.dukaankhata.app.ui.components.ConfirmDialog
import com.dukaankhata.app.ui.components.DateTimeField
import com.dukaankhata.app.ui.components.DkTopBar
import com.dukaankhata.app.ui.components.EmptyState
import com.dukaankhata.app.ui.components.SectionCard
import com.dukaankhata.app.ui.components.StatCard
import com.dukaankhata.app.ui.components.TxnRow
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.tabular

@Composable
fun HomeScreen(
    vm: MainViewModel, shop: ShopProfileEntity,
    onGive: () -> Unit, onReceive: () -> Unit, onAddCustomer: () -> Unit,
    onViewAll: () -> Unit, onOpenCustomer: (String) -> Unit
) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val stats = remember(snap) { Dashboard.compute(snap.customers, snap.entries, System.currentTimeMillis()) }
    Column(Modifier.fillMaxSize()) {
        DkTopBar(shop.shopName)
        if (!snap.loaded) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(stringResource(R.string.greeting, shop.ownerName?.takeIf { it.isNotBlank() } ?: shop.shopName),
                    style = MaterialTheme.typography.titleLarge)
            }
            item {
                SectionCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.total_outstanding), color = DK.Muted)
                    Spacer(Modifier.height(4.dp))
                    Text(Money.format(stats.totalOutstanding), style = MaterialTheme.typography.displaySmall.tabular(),
                        fontWeight = FontWeight.Bold, color = if (stats.totalOutstanding > 0) DK.Coral else DK.Green)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.received_this_month), Money.format(stats.receivedThisMonth), Modifier.weight(1f), DK.Green)
                    StatCard(stringResource(R.string.pending_customers), stats.pendingCustomers.toString(), Modifier.weight(1f), DK.Coral)
                }
            }
            item { StatCard(stringResource(R.string.total_customers), stats.activeCustomers.toString(), Modifier.fillMaxWidth()) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigButton(stringResource(R.string.give_udhar), onGive, Modifier.weight(1f), container = DK.Coral)
                    BigButton(stringResource(R.string.receive_payment), onReceive, Modifier.weight(1f))
                }
            }
            item {
                OutlinedButton(onClick = onAddCustomer, modifier = Modifier.fillMaxWidth().padding(top = 0.dp)) {
                    Text(stringResource(R.string.add_customer))
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleMedium)
                    if (stats.recent.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = onViewAll) { Text(stringResource(R.string.view_all)) }
                    }
                }
            }
            if (stats.recent.isEmpty()) {
                item {
                    SectionCard(Modifier.fillMaxWidth()) {
                        EmptyState(stringResource(R.string.empty_home_title), stringResource(R.string.empty_home_body))
                    }
                }
            } else {
                items(stats.recent, key = { it.first.id }) { (e, name) ->
                    TxnRow(name, e, onClick = { onOpenCustomer(e.customerId) })
                    HorizontalDivider(color = DK.Divider)
                }
            }
        }
    }
}

@Composable
fun TransactionsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenCustomer: (String) -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val names = remember(snap) { snap.customers.associate { it.id to it.name } }
    val sorted = remember(snap) {
        snap.entries.sortedWith(compareByDescending<com.dukaankhata.app.data.local.LedgerEntryEntity> { it.timestamp }.thenByDescending { it.createdAt })
    }
    Column(Modifier.fillMaxSize()) {
        DkTopBar(stringResource(R.string.all_transactions), onBack)
        if (sorted.isEmpty()) {
            EmptyState(stringResource(R.string.empty_home_title), stringResource(R.string.empty_home_body))
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                items(sorted, key = { it.id }) { e ->
                    TxnRow(names[e.customerId].orEmpty(), e, onClick = { onOpenCustomer(e.customerId) })
                    HorizontalDivider(color = DK.Divider)
                }
            }
        }
    }
}

@Composable
fun CustomersScreen(vm: MainViewModel, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SortBy.NAME) }
    var filter by rememberSaveable { mutableStateOf(FilterBy.ALL) }
    val shown = remember(summaries, query, sort, filter) { Summaries.filterSort(summaries, query, sort, filter) }

    Column(Modifier.fillMaxSize()) {
        DkTopBar(stringResource(R.string.nav_customers), actions = {
            IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_customer)) }
        })
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(SortBy.NAME to R.string.sort_name, SortBy.BALANCE to R.string.sort_balance, SortBy.RECENT to R.string.sort_recent).forEach { (s, label) ->
                FilterChip(selected = sort == s, onClick = { sort = s }, label = { Text(stringResource(label)) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FilterBy.ALL to R.string.filter_all, FilterBy.PENDING to R.string.filter_pending,
                FilterBy.CLEARED to R.string.filter_cleared, FilterBy.ARCHIVED to R.string.filter_archived).forEach { (f, label) ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(stringResource(label)) })
            }
        }
        if (!snap.loaded) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
        } else if (shown.isEmpty()) {
            if (summaries.isEmpty()) {
                EmptyState(stringResource(R.string.empty_customers_title), stringResource(R.string.empty_customers_body),
                    stringResource(R.string.add_customer), onAdd)
            } else {
                EmptyState(stringResource(R.string.no_customer_found), "")
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.customer.id }) { s ->
                    SectionCard(Modifier.fillMaxWidth().clickable { onOpen(s.customer.id) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.customer.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                if (!s.customer.phone.isNullOrBlank()) Text(s.customer.phone, color = DK.Muted, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (s.lastActivity != null) stringResource(R.string.last_txn, Fmt.date(s.lastActivity)) else stringResource(R.string.no_transactions_yet),
                                    color = DK.Muted, style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.outstanding), color = DK.Muted, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (s.outstanding > 0) Money.format(s.outstanding) else stringResource(R.string.cleared),
                                    color = if (s.outstanding > 0) DK.Coral else DK.Green, fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium.tabular()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerFormScreen(vm: MainViewModel, editId: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val existing = remember(snap, editId) { snap.customers.find { it.id == editId } }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var opening by rememberSaveable { mutableStateOf("") }
    var openingDate by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var openingNote by rememberSaveable { mutableStateOf("") }
    var loadedFor by rememberSaveable { mutableStateOf<String?>(null) }
    var nameError by remember { mutableStateOf(false) }
    var openingError by remember { mutableStateOf(false) }
    var duplicate by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val isEdit = editId != null

    LaunchedEffect(existing?.id) {
        if (existing != null && loadedFor != existing.id) {
            name = existing.name; phone = existing.phone.orEmpty(); note = existing.addressOrNote.orEmpty(); loadedFor = existing.id
        }
    }

    fun persist() {
        saving = true
        val openingPaise = Money.parse(opening) ?: 0L
        if (isEdit) {
            vm.updateCustomer(editId!!, name, phone, note) { saving = false; onSaved(editId) }
        } else {
            vm.addCustomer(name, phone, note, openingPaise, openingDate, openingNote) { id -> saving = false; onSaved(id) }
        }
    }

    fun submit() {
        if (saving) return
        if (name.isBlank()) { nameError = true; return }
        if (!isEdit && opening.isNotBlank() && (Money.parse(opening) ?: 0L) <= 0L) { openingError = true; return }
        val dup = Summaries.findDuplicatePhone(snap.customers, phone, editId)
        if (dup != null) { duplicate = dup.name; return }
        persist()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        DkTopBar(stringResource(if (isEdit) R.string.edit_customer else R.string.add_customer), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it; nameError = false }, singleLine = true,
                label = { Text(stringResource(R.string.customer_name)) }, isError = nameError,
                supportingText = { if (nameError) Text(stringResource(R.string.err_required)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, singleLine = true,
                label = { Text(stringResource(R.string.phone_optional)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = note, onValueChange = { note = it },
                label = { Text(stringResource(R.string.address_note_optional)) }, modifier = Modifier.fillMaxWidth())
            if (!isEdit) {
                Text(stringResource(R.string.opening_balance_section), style = MaterialTheme.typography.titleSmall)
                com.dukaankhata.app.ui.components.AmountField(opening, { opening = it; openingError = false },
                    stringResource(R.string.opening_balance_optional), if (openingError) stringResource(R.string.err_amount) else null)
                DateTimeField(stringResource(R.string.opening_date), openingDate, { openingDate = it })
                OutlinedTextField(value = openingNote, onValueChange = { openingNote = it },
                    label = { Text(stringResource(R.string.opening_note)) }, modifier = Modifier.fillMaxWidth())
            }
            BigButton(stringResource(R.string.save), onClick = { submit() }, enabled = !saving, modifier = Modifier.fillMaxWidth())
        }
    }

    duplicate?.let { who ->
        ConfirmDialog(
            title = stringResource(R.string.dup_phone_title),
            text = stringResource(R.string.dup_phone_msg, who),
            confirmLabel = stringResource(R.string.save_anyway),
            onConfirm = { duplicate = null; persist() },
            onDismiss = { duplicate = null }
        )
    }
}
