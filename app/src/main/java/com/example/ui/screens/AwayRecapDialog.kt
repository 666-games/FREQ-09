package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.AwayRecapReport
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress

@Composable
fun AwayRecapDialog(
    report: AwayRecapReport,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = AmberPrimary
        ) {
            TuiFrame(title = "СВОДКА, ПОКА ВАС НЕ БЫЛО (${report.awayMinutes} МИН)") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (report.wokeUpCallsigns.isNotEmpty()) {
                        Text(
                            text = "ВЫСПАЛИСЬ И ГОТОВЫ: ${report.wokeUpCallsigns.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalOk
                        )
                    }
                    if (report.upkeepPaid > 0) {
                        Text(
                            text = "РАСХОДЫ БАЗЫ ОПЛАЧЕНЫ: -${report.upkeepPaid} CR",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberBright
                        )
                    }
                    if (report.unpaidCycles > 0) {
                        Text(
                            text = "[!] НЕУПЛАТА СОДЕРЖАНИЯ: ${report.unpaidCycles} цикл(а). Бойцы нервничают!",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalAlert
                        )
                    }
                    if (report.headlines.isNotEmpty()) {
                        Text("СОБЫТИЯ В КАЗАРМЕ:", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                        report.headlines.forEach { line ->
                            Text(
                                text = "• $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(7.dp)
                            )
                        }
                    } else if (report.wokeUpCallsigns.isEmpty() && report.upkeepPaid == 0 && report.unpaidCycles == 0) {
                        Text("На базе было тихо. Никто не подрался и ничего не сгорело.", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("away_recap_dismiss")
                    ) {
                        Text("ПРИНЯТЬ К СВЕДЕНИЮ", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
