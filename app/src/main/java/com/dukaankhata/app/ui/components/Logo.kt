package com.dukaankhata.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dukaankhata.app.ui.theme.DK

/** Simple ledger-book logo: a ruled page with a rupee sign. */
@Composable
fun LedgerLogo(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size / 4)
    Box(
        modifier = modifier.size(size).background(DK.GreenSurface, shape).border(BorderStroke(2.dp, DK.Green), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            for (i in 0..2) {
                val y = h * (0.62f + i * 0.11f)
                drawLine(DK.Green.copy(alpha = 0.55f), Offset(w * 0.22f, y), Offset(w * 0.78f, y), strokeWidth = h * 0.025f)
            }
        }
        Text("\u20B9", color = DK.Green, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}
