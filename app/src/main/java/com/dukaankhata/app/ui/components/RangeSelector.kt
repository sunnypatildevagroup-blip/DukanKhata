package com.dukaankhata.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dukaankhata.app.R
import com.dukaankhata.app.domain.RangeChoice

@Composable
fun rangeLabel(c: RangeChoice): String = stringResource(
    when (c) {
        RangeChoice.ALL -> R.string.all_time
        RangeChoice.THIS_MONTH -> R.string.this_month
        RangeChoice.LAST_30 -> R.string.last_30_days
        RangeChoice.CUSTOM -> R.string.custom_range
    }
)

@Composable
fun RangeSelector(
    choices: List<RangeChoice>, choice: RangeChoice, onChoice: (RangeChoice) -> Unit,
    customFrom: Long, customTo: Long, onFrom: (Long) -> Unit, onTo: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { c ->
                FilterChip(selected = choice == c, onClick = { onChoice(c) }, label = { Text(rangeLabel(c)) })
            }
        }
        if (choice == RangeChoice.CUSTOM) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateTimeField(stringResource(R.string.from_date), customFrom, onFrom, Modifier.weight(1f), withTime = false)
                DateTimeField(stringResource(R.string.to_date), customTo, onTo, Modifier.weight(1f), withTime = false)
            }
        }
    }
}
