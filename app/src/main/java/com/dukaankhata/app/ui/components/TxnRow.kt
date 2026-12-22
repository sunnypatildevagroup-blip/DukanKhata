package com.dukaankhata.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.LedgerEntryEntity
import com.dukaankhata.app.domain.EntryType
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.entryType
import com.dukaankhata.app.export.Labels
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.tabular

/** One ledger line. [title] is usually the customer name (home) or the note (customer khata). */
@Composable
fun TxnRow(title: String, e: LedgerEntryEntity, balance: Long? = null, onClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val type = e.entryType()
    val owesMore = when (type) {
        EntryType.PAYMENT_RECEIVED -> false
        EntryType.ADJUSTMENT -> e.amountPaise > 0
        else -> true
    }
    val color = if (e.isVoided) DK.Muted else if (owesMore) DK.Coral else DK.Green
    val amountText = when (type) {
        EntryType.ADJUSTMENT -> (if (e.amountPaise > 0) "+" else "-") + Money.format(Math.abs(e.amountPaise))
        EntryType.PAYMENT_RECEIVED -> "-" + Money.format(e.amountPaise)
        else -> "+" + Money.format(e.amountPaise)
    }
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            if (title.isNotBlank()) Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(Labels.type(ctx, e) + if (e.isVoided) "  \u2022  " + stringResource(R.string.voided) else "",
                color = color, style = MaterialTheme.typography.bodySmall)
            Text(Fmt.dateTime(e.timestamp), color = DK.Muted, style = MaterialTheme.typography.bodySmall)
            e.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = DK.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(amountText, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium.tabular(),
                textDecoration = if (e.isVoided) TextDecoration.LineThrough else null, textAlign = TextAlign.End)
            if (balance != null) Text(stringResource(R.string.balance_after_short, Money.format(balance)), color = DK.Muted,
                style = MaterialTheme.typography.bodySmall.tabular())
        }
    }
}
