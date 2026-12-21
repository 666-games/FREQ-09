package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.TerminalUiState
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemorialScreen(
    state: TerminalUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("memorial_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад к эфиру", tint = AmberBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("СТЕНА ПАМЯТИ // УЛЕЙ", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "ПОТЕРЬ: ${state.memorials.size} | МАЯКОВ АКТИВНО: ${state.beacons.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                        color = if (state.beacons.isNotEmpty()) SignalAlert else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }
        }

        if (state.memorials.isEmpty()) {
            item {
                TuiFrame(title = "АРХИВ ПУСТ") {
                    Text("Пока все бойцы вернулись живыми.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(state.memorials, key = { it.id }) { entry ->
            val relicColor = when (entry.relicStatus) {
                "LOST" -> SignalAlert
                "RECOVERED" -> SignalOk
                "INHERITED" -> AmberBright
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val relicLabel = when (entry.relicStatus) {
                "LOST" -> "УТЕРЯНО В СЕКТОРЕ"
                "RECOVERED" -> "ВОЗВРАЩЕНО НА СКЛАД"
                "INHERITED" -> "УНАСЛЕДОВАНО"
                else -> "БЕЗ РЕЛИКВИИ"
            }

            TuiFrame(
                title = "✖ ${entry.callsign} [${entry.roleCode}] // ${dateFmt.format(Date(entry.diedAtEpochMs))}",
                borderColor = SignalAlert.copy(alpha = 0.65f),
                titleColor = SignalAlert
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${entry.fullName} — МИССИЙ: ${entry.missionsCount} — ${entry.sectorTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("ПРИЧИНА: ${entry.causeOfDeath}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text("ПОСЛЕДНЯЯ ФРАЗА: ${entry.lastWords}", style = MaterialTheme.typography.bodySmall, color = AmberBright)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("СКОРБЯТ: ${entry.mournersCsv}", style = MaterialTheme.typography.labelSmall, color = SignalStress)
                        if (entry.relicName != null) TerminalBadge("${entry.relicName}: $relicLabel", relicColor)
                    }
                }
            }
        }

        if (state.beacons.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                TuiFrame(title = "АКТИВНЫЕ МАЯКИ ЭВАКУАЦИИ ТЕЛ", borderColor = SignalStress, titleColor = SignalStress) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.beacons.forEach { b ->
                            Text("[!] ${b.fallenCallsign} [${b.fallenRole}] — лут ${b.creditsLoot} CR. Выберите контракт в штабе для возврата.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
