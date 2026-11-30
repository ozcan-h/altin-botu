package com.honeyday.app.ui.screens.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.honeyday.app.ui.theme.HoneyColors

@Composable
fun PinDots(length: Int, max: Int = 6, error: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(max.coerceAtLeast(length)) { i ->
            val filled = i < length
            Box(
                Modifier.size(16.dp).clip(CircleShape)
                    .background(if (filled) (if (error) HoneyColors.NegativeDark else HoneyColors.Brown) else Color.Transparent)
                    .border(2.dp, if (error) HoneyColors.NegativeDark else HoneyColors.Brown, CircleShape)
            )
        }
    }
}

/** Sayısal PIN klavyesi. */
@Composable
fun PinPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onBiometric: (() -> Unit)? = null) {
    val rows = listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9'))
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { row.forEach { d -> PinKey(d.toString()) { onDigit(d) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBiometric != null) {
                Box(Modifier.size(72.dp).clip(CircleShape).clickable(onClick = onBiometric), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Fingerprint, "Parmak izi", tint = HoneyColors.Brown, modifier = Modifier.size(34.dp))
                }
            } else Spacer(Modifier.width(72.dp))
            PinKey("0") { onDigit('0') }
            Box(Modifier.size(72.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, "Sil", tint = HoneyColors.Text)
            }
        }
    }
}

@Composable
private fun PinKey(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(Color.White).border(1.dp, HoneyColors.Outline, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.typography.headlineSmall) }
}
