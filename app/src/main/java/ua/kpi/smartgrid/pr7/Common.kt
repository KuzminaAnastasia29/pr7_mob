package ua.kpi.smartgrid.pr7

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class DisplayFor(val title: String) {
    BASIC_LEVEL("Базовий"),
    MIDDLE_LEVEL("Середній"),
    ADVANCED_LEVEL("Просунутий")
}

@Composable
fun DisplayModeSelector(
    selected: DisplayFor,
    onSelectedChange: (DisplayFor) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DisplayFor.entries.forEach { mode ->
            Button(
                onClick = { onSelectedChange(mode) },
                enabled = mode != selected,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) {
                Text(text = mode.title, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}