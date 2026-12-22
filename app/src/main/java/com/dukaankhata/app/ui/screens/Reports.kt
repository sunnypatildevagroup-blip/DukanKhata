package com.dukaankhata.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.domain.Fmt
import com.dukaankhata.app.domain.Money
import com.dukaankhata.app.domain.RangeChoice
import com.dukaankhata.app.domain.RangeResolver
import com.dukaankhata.app.domain.Reports
import com.dukaankhata.app.export.Csv
import com.dukaankhata.app.export.Labels
import com.dukaankhata.app.export.PdfExporter
import com.dukaankhata.app.export.Share
import com.dukaankhata.app.ui.components.DkTopBar
import com.dukaankhata.app.ui.components.EmptyState
import com.dukaankhata.app.ui.components.MessageDialog
import com.dukaankhata.app.ui.components.RangeSelector
import com.dukaankhata.app.ui.components.SectionCard
import com.dukaankhata.app.ui.components.StatCard
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportsScreen(vm: MainViewModel, shop: ShopProfileEntity) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    var choice by rememberSaveable { mutableStateOf(RangeChoice.THIS_MONTH) }
    var cf by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var ct by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var problem by remember { mutableStateOf<String?>(null) }

    val (from, to) = RangeResolver.resolve(choice, cf, ct, System.currentTimeMillis())
    val report = remember(snap, from, to) { Reports.period(snap.entries, from, to) }
    val outstandingNow = summaries.sumOf { it.outstanding }
    val owing = remember(summaries) { Labels.owing(summaries) }

    Column(Modifier.fillMaxSize()) {
        DkTopBar(stringResource(R.string.nav_reports))
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                RangeSelector(listOf(RangeChoice.THIS_MONTH, RangeChoice.LAST_30, RangeChoice.ALL, RangeChoice.CUSTOM),
                    choice, { choice = it }, cf, ct, { cf = it }, { ct = it })
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.period_given), Money.format(report.given), Modifier.weight(1f), DK.Coral)
                    StatCard(stringResource(R.string.period_received), Money.format(report.received), Modifier.weight(1f), DK.Green)
                }
            }
            item {
                SectionCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.outstanding_now_all), color = DK.Muted)
                    Text(Money.format(outstandingNow), style = MaterialTheme.typography.headlineSmall.tabular(), fontWeight = FontWeight.Bold,
                        color = if (outstandingNow > 0) DK.Coral else DK.Green)
                    Text(stringResource(R.string.report_note), color = DK.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (snap.entries.isEmpty()) {
                item { EmptyState(stringResource(R.string.empty_report_title), stringResource(R.string.empty_report_body)) }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                try {
                                    val f = withContext(Dispatchers.IO) {
                                        Share.newFile(ctx, "report.csv").also { it.writeText(Csv.report(from, to, report, outstandingNow, owing)) }
                                    }
                                    Share.file(ctx, f, "text/csv", ctx.getString(R.string.share_csv))
                                } catch (e: Exception) { problem = ctx.getString(R.string.err_generic) }
                            }
                        }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.share_csv)) }
                        OutlinedButton(onClick = {
                            scope.launch {
                                try {
                                    val f = withContext(Dispatchers.IO) { PdfExporter.report(ctx, shop, from, to, report, outstandingNow, owing) }
                                    Share.file(ctx, f, "application/pdf", ctx.getString(R.string.share_pdf))
                                } catch (e: Exception) { problem = ctx.getString(R.string.err_generic) }
                            }
                        }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.share_pdf)) }
                    }
                }
                if (owing.isNotEmpty()) {
                    item { Text(stringResource(R.string.top_outstanding), style = MaterialTheme.typography.titleMedium) }
                    items(owing.take(5).size) { i ->
                        val s = owing[i]
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.customer.name, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(Money.format(s.outstanding), color = DK.Coral, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge.tabular())
                        }
                        HorizontalDivider(color = DK.Divider)
                    }
                }
                item { Text(stringResource(R.string.daily_summary), style = MaterialTheme.typography.titleMedium) }
                if (report.daily.isEmpty()) item { Text(stringResource(R.string.no_data_period), color = DK.Muted) }
                items(report.daily.size) { i ->
                    val d = report.daily[i]
                    SummaryRow(Fmt.day(d.date), d.given, d.received)
                }
                item { Text(stringResource(R.string.monthly_summary), style = MaterialTheme.typography.titleMedium) }
                items(report.monthly.size) { i ->
                    val m = report.monthly[i]
                    SummaryRow(Fmt.month(m.month), m.given, m.received)
                }
                item { Text(stringResource(R.string.customer_wise), style = MaterialTheme.typography.titleMedium) }
                items(owing.size) { i ->
                    val s = owing[i]
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.customer.name, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(Money.format(s.outstanding), color = DK.Coral, style = MaterialTheme.typography.bodyLarge.tabular())
                    }
                }
                if (owing.isEmpty()) item { Text(stringResource(R.string.nobody_owes), color = DK.Green) }
            }
        }
    }
    problem?.let { MessageDialog(stringResource(R.string.cannot_save), it) { problem = null } }
}

@Composable
private fun SummaryRow(label: String, given: Long, received: Long) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.period_given_short, Money.format(given)), color = DK.Coral, style = MaterialTheme.typography.bodyMedium.tabular())
            Text(stringResource(R.string.period_received_short, Money.format(received)), color = DK.Green, style = MaterialTheme.typography.bodyMedium.tabular())
        }
        HorizontalDivider(color = DK.Divider)
    }
}
