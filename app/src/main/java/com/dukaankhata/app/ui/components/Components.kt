package com.dukaankhata.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.CustomerEntity
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Summaries
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DK.Surface),
        border = BorderStroke(1.dp, DK.Divider)
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = DK.Text) {
    SectionCard(modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = DK.Muted)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, color = DK.Muted, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
        }
    }
}

@Composable
fun BigButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    container: Color = DK.Green, content: Color = DK.Bg
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content)
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun MessageDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DkTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = DK.Bg, titleContentColor = DK.Text,
            navigationIconColor = DK.Text, actionIconContentColor = DK.Text
        )
    )
}

@Composable
fun AmountField(value: String, onChange: (String) -> Unit, label: String, error: String?, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 12 && v.all { it.isDigit() || it == '.' || it == ',' }) onChange(v) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = { if (error != null) Text(error) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.titleLarge.tabular(),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun ClickableField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, error: String? = null) {
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, enabled = false,
            label = { Text(label) }, singleLine = true, isError = error != null,
            supportingText = { if (error != null) Text(error) },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = DK.Text, disabledBorderColor = if (error != null) DK.Coral else DK.Divider,
                disabledLabelColor = DK.Muted, disabledSupportingTextColor = DK.Coral
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}

/** Date (and optionally time) picker field. The value is epoch millis in the device time zone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(label: String, millis: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier, withTime: Boolean = true) {
    val zone = ZoneId.systemDefault()
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf(LocalDate.now()) }
    val local = Instant.ofEpochMilli(millis).atZone(zone)

    ClickableField(label, if (withTime) Fmt.dateTime(millis) else Fmt.date(millis), { showDate = true }, modifier)

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val sel = state.selectedDateMillis
                    showDate = false
                    if (sel != null) {
                        pickedDate = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate()
                        if (withTime) showTime = true else onChange(pickedDate.atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli())
                    }
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.cancel)) } }
        ) { DatePicker(state = state) }
    }
    if (showTime) {
        val ts = rememberTimePickerState(initialHour = local.hour, initialMinute = local.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    showTime = false
                    onChange(pickedDate.atTime(LocalTime.of(ts.hour, ts.minute)).atZone(zone).toInstant().toEpochMilli())
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state = ts) }
        )
    }
}

/** Pick an existing active customer, or add a new one without leaving the form. */
@Composable
fun CustomerPickerDialog(
    customers: List<CustomerEntity>,
    onPick: (String) -> Unit,
    onQuickAdd: (name: String, phone: String?, done: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var duplicate by remember { mutableStateOf<CustomerEntity?>(null) }
    val active = customers.filter { !it.isArchived }

    fun submit() {
        if (newName.isBlank()) { nameError = true; return }
        onQuickAdd(newName.trim(), newPhone.trim().ifBlank { null }) { id -> onPick(id) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (adding) R.string.add_customer else R.string.select_customer)) },
        text = {
            if (!adding) {
                Column {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text(stringResource(R.string.search_hint)) }, modifier = Modifier.fillMaxWidth()
                    )
                    val shown = active.filter { c ->
                        query.isBlank() || c.name.contains(query, true) || (c.phone ?: "").contains(query)
                    }.sortedBy { it.name.lowercase() }
                    if (shown.isEmpty()) {
                        Text(stringResource(R.string.no_customer_found), color = DK.Muted, modifier = Modifier.padding(vertical = 16.dp))
                    }
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(shown, key = { it.id }) { c ->
                            Column(Modifier.fillMaxWidth().clickable { onPick(c.id) }.heightIn(min = 48.dp).padding(vertical = 8.dp)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold)
                                if (!c.phone.isNullOrBlank()) Text(c.phone, color = DK.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(color = DK.Divider)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it; nameError = false }, singleLine = true,
                        label = { Text(stringResource(R.string.customer_name)) }, isError = nameError,
                        supportingText = { if (nameError) Text(stringResource(R.string.err_required)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPhone, onValueChange = { newPhone = it }, singleLine = true,
                        label = { Text(stringResource(R.string.phone_optional)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (adding) {
                TextButton(onClick = {
                    duplicate = Summaries.findDuplicatePhone(customers, newPhone, null)
                    if (duplicate == null) submit()
                }) { Text(stringResource(R.string.save)) }
            } else {
                TextButton(onClick = { adding = true }) { Text(stringResource(R.string.add_new_customer)) }
            }
        },
        dismissButton = { TextButton(onClick = { if (adding) adding = false else onDismiss() }) { Text(stringResource(R.string.cancel)) } }
    )

    duplicate?.let { d ->
        ConfirmDialog(
            title = stringResource(R.string.dup_phone_title),
            text = stringResource(R.string.dup_phone_msg, d.name),
            confirmLabel = stringResource(R.string.save_anyway),
            onConfirm = { duplicate = null; submit() },
            onDismiss = { duplicate = null }
        )
    }
}
