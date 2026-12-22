package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.OperativeEntity
import com.example.data.db.RadioLogEntity
import com.example.data.model.AiChannelStatus
import com.example.data.model.LogSource
import com.example.data.model.LogType
import com.example.data.model.MissionStatus
import com.example.data.model.OperativeStatus
import com.example.data.model.SimSpeed
import com.example.data.model.TacticalChoice
import com.example.domain.GameMath
import com.example.ui.TerminalUiState
import com.example.ui.components.AsciiSectorMap
import com.example.ui.components.EcgWaveform
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RadioScreen(
    state: TerminalUiState,
    onAdvanceStep: () -> Unit,
    onToggleHoldOrder: () -> Unit,
    onCycleSpeed: (SimSpeed) -> Unit,
    onSelectChoice: (TacticalChoice) -> Unit,
    onRequestReport: () -> Unit,
    onSendOrder: (String) -> Unit,
    onOpenDossier: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onGoToSquad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mission = state.mission
    if (mission == null) {
        EmptyRadioState(onGoToSquad = onGoToSquad, onOpenSettings = onOpenSettings, modifier = modifier)
        return
    }

    var orderText by remember { mutableStateOf("") }
    var mapExpanded by rememberSaveable { mutableStateOf(true) }
    var logExpanded by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val squadOps = remember(state.operatives, mission.squadIdsCsv) {
        val ids = mission.squadIds().toSet()
        state.operatives.filter { it.id in ids }.take(4)
    }
    val status = MissionStatus.entries.firstOrNull { it.name == mission.statusName } ?: MissionStatus.EN_ROUTE
    val holdOn = state.baseState?.holdOrderEnabled ?: false
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LaunchedEffect(state.logs.size) {
        if (state.logs.isNotEmpty()) listState.animateScrollToItem(state.logs.lastIndex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp)
    ) {
        // Компактная шапка частоты + статус AI + HOLD + настройки
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, if (holdOn) SignalStress else MaterialTheme.colorScheme.outline)
                .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "● ${mission.frequencyMhz} MHz",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsLatinMono),
                            color = if (holdOn || status == MissionStatus.AWAITING_ORDER) SignalStress else SignalOk
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = mission.sectorTitle.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (mission.isAutonomous) {
                            Spacer(Modifier.width(4.dp))
                            TerminalBadge("АВТО", SignalStress)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${status.label} ${mission.currentNodeIndex + 1}/${mission.totalNodes} | ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val aiColor = when (state.aiStatus) {
                            AiChannelStatus.READY -> SignalOk
                            AiChannelStatus.TRANSMITTING -> AmberBright
                            AiChannelStatus.OFFLINE -> SignalStress
                            AiChannelStatus.ERROR -> SignalAlert
                        }
                        Text(
                            text = state.aiStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = aiColor,
                            modifier = Modifier
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .testTag("radio_ai_status_badge")
                        )
                    }
                }
                IconButton(
                    onClick = onToggleHoldOrder,
                    modifier = Modifier.testTag("hold_order_button")
                ) {
                    Icon(
                        imageVector = if (holdOn) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (holdOn) "Снять стоп-приказ" else "Приказ: ждать меня",
                        tint = if (holdOn) SignalStress else SignalOk
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Настройки терминала",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            AnimatedVisibility(visible = !logExpanded) {
                Text(
                    text = "ЦЕЛЬ: ${mission.objectiveText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp, bottom = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Всегда видимые показатели сердцебиения отряда (4 человека в 2 ряда)
        val rows = remember(squadOps) { squadOps.chunked(2) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    pair.forEach { op ->
                        val hasMedIssue = state.traumas.any {
                            it.operativeId == op.id && it.kind in setOf("INFECTION", "BURN", "FROSTBITE", "VIRUS", "RAD")
                        }
                        BioStripCard(
                            op = op,
                            hasMedIssue = hasMedIssue,
                            onClick = { onOpenDossier(op.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Разворачиваемая / сворачиваемая КАРТА СЕКТОРА
        if (!logExpanded) {
            TuiFrame(
                title = "КАРТА СЕКТОРА",
                contentPadding = if (mapExpanded) 5.dp else 0.dp,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (mapExpanded) {
                            SimSpeed.entries.forEach { spd ->
                                val active = state.settings.simSpeed == spd
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                        .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                        .clickable { onCycleSpeed(spd) }
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .testTag("speed_${spd.name.lowercase()}")
                                ) {
                                    Text(
                                        text = spd.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) AmberBright else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { mapExpanded = !mapExpanded },
                            modifier = Modifier.testTag("toggle_map_expand_button")
                        ) {
                            Icon(
                                imageVector = if (mapExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (mapExpanded) "Свернуть карту сектора" else "Развернуть карту сектора",
                                tint = AmberBright
                            )
                        }
                    }
                }
            ) {
                if (mapExpanded) {
                    Column {
                        AsciiSectorMap(nodes = state.nodes, currentIndex = mission.currentNodeIndex)
                        val curNode = state.nodes.getOrNull(mission.currentNodeIndex)
                        var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(mission.id, status, mapExpanded) {
                            while (mapExpanded && status == MissionStatus.EN_ROUTE) {
                                nowMs = System.currentTimeMillis()
                                kotlinx.coroutines.delay(15_000L)
                            }
                        }
                        val etaText = if (status == MissionStatus.EN_ROUTE && state.settings.simSpeed != SimSpeed.MANUAL) {
                            val nextMin = ((mission.nextEventEpochMs - nowMs).coerceAtLeast(0L) / 60_000L) + 1L
                            val leftNodes = (mission.totalNodes - mission.currentNodeIndex - 1).coerceAtLeast(0)
                            val legMin = (state.settings.simSpeed.tickIntervalMs / 60_000L).coerceAtLeast(1L)
                            val totalLeftMin = nextMin + leftNodes * legMin
                            val h = totalLeftMin / 60
                            val m = totalLeftMin % 60
                            if (h > 0) " | СЛЕД.:~${nextMin}м • ВСЕГО:~${h}ч${m}м" else " | СЛЕД.:~${nextMin}м • ВСЕГО:~${m}м"
                        } else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${curNode?.label ?: "—"} | ${mission.lootCredits} CR$etaText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (status == MissionStatus.EN_ROUTE) {
                                OutlinedButton(
                                    onClick = onAdvanceStep,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("next_step_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Text("ШАГ", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        AnimatedVisibility(visible = state.lastCheckBanner != null && !logExpanded) {
            state.lastCheckBanner?.let { banner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .border(1.dp, MaterialTheme.colorScheme.primary)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("РЕЗУЛЬТАТ: $banner", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                }
            }
        }

        // Разворачиваемая лента радиопереговоров и историй
        TuiFrame(
            title = "ЭФИР И ИСТОРИИ (${state.logs.size})",
            modifier = Modifier.weight(1f),
            contentPadding = 6.dp,
            trailing = {
                IconButton(
                    onClick = { logExpanded = !logExpanded },
                    modifier = Modifier.testTag("toggle_log_expand_button")
                ) {
                    Icon(
                        imageVector = if (logExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                        contentDescription = if (logExpanded) "Свернуть ленту эфира" else "Развернуть эфир и истории",
                        tint = AmberBright
                    )
                }
            }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.logs, key = { it.id }) { log ->
                    RadioLogRow(log = log, timeStr = timeFmt.format(Date(log.timestampEpochMs)))
                }
                if (state.isBusyOrder) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(14.dp).width(14.dp),
                                strokeWidth = 2.dp,
                                color = AmberBright
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "ПЕРЕДАЧА НА ${mission.frequencyMhz} MHz...",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberBright
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (status == MissionStatus.AWAITING_ORDER && state.pendingChoices.isNotEmpty()) {
            TuiFrame(
                title = "РАЗВИЛКА: ${mission.pendingEventTitle ?: "СИТУАЦИЯ"}",
                borderColor = SignalStress,
                titleColor = SignalStress,
                contentPadding = 5.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.pendingChoices.forEachIndexed { idx, choice ->
                        TacticalChoiceRow(index = idx + 1, choice = choice, onClick = { onSelectChoice(choice) })
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        } else if (status == MissionStatus.COMPLETED || status == MissionStatus.FAILED) {
            Button(
                onClick = onGoToSquad,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("launch_next_mission_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (status == MissionStatus.FAILED) SignalAlert else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (status == MissionStatus.FAILED) "ОТРЯД ПОТЕРЯН — В ШТАБ" else "ВЫЛАЗКА ЗАВЕРШЕНА — К НОВОМУ ЗАКАЗУ",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onRequestReport,
                enabled = !state.isBusyOrder && (status == MissionStatus.EN_ROUTE || status == MissionStatus.AWAITING_ORDER),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("request_report_button")
            ) {
                Icon(Icons.Default.Assessment, contentDescription = "Запросить отчёт")
            }

            OutlinedTextField(
                value = orderText,
                onValueChange = { orderText = it },
                placeholder = {
                    Text(
                        "> Любой приказ в эфир...",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = AmberBright),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = AmberBright,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (orderText.isNotBlank()) {
                        onSendOrder(orderText)
                        orderText = ""
                    }
                }),
                modifier = Modifier.weight(1f).testTag("custom_order_input")
            )

            IconButton(
                onClick = {
                    if (orderText.isNotBlank()) {
                        onSendOrder(orderText)
                        orderText = ""
                    }
                },
                enabled = orderText.isNotBlank() && !state.isBusyOrder,
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.primary)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .testTag("send_order_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить приказ", tint = AmberBright)
            }
        }
    }
}

@Composable
private fun BioStripCard(
    op: OperativeEntity,
    hasMedIssue: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alive = op.statusName != OperativeStatus.DEAD.name && op.hp > 0
    val bpm = GameMath.estimateBpm(op)
    val border = when {
        !alive -> SignalAlert
        hasMedIssue || op.isOverweight() -> SignalStress
        op.stress >= 70 -> SignalStress
        else -> MaterialTheme.colorScheme.outline
    }
    Column(
        modifier = modifier
            .border(1.dp, border)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 3.dp)
            .testTag("bio_card_${op.callsign.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = op.callsign + if (op.isPregnant) " ♥" else "",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (alive) MaterialTheme.colorScheme.primary else SignalAlert,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (alive) "${bpm} BPM" else "НЕТ",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                color = if (!alive) SignalAlert else if (bpm >= 120) SignalStress else SignalOk
            )
        }
        EcgWaveform(
            bpm = bpm,
            stress = op.stress,
            isAlive = alive,
            modifier = Modifier.fillMaxWidth().height(16.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "HP:${op.hp}",
                style = MaterialTheme.typography.labelSmall,
                color = if (op.hp < 40) SignalAlert else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "STR:${op.stress}",
                style = MaterialTheme.typography.labelSmall,
                color = if (op.stress >= 65) SignalStress else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "У:${op.fatigue}",
                style = MaterialTheme.typography.labelSmall,
                color = if (op.fatigue >= 60) SignalAlert else if (op.fatigue >= 35) SignalStress else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RadioLogRow(log: RadioLogEntity, timeStr: String) {
    val type = LogType.entries.firstOrNull { it.name == log.logTypeName } ?: LogType.BANTER
    val source = LogSource.entries.firstOrNull { it.name == log.sourceName } ?: LogSource.LOCAL
    val color = when (type) {
        LogType.DEATH -> SignalAlert
        LogType.HAZARD, LogType.STORY_MEDICAL, LogType.STORY_RIVAL -> SignalStress
        LogType.LOOT -> SignalOk
        LogType.DISPATCH -> AmberBright
        LogType.STORY_ROMANCE -> AmberBright
        LogType.STORY_ABSURD -> SignalOk
        LogType.AI_REPLY, LogType.REPORT -> MaterialTheme.colorScheme.primary
        LogType.STRESS -> SignalStress
        else -> MaterialTheme.colorScheme.onSurface
    }
    val typeTag = when (type) {
        LogType.STORY_ROMANCE -> "ЛИЧНОЕ"
        LogType.STORY_ABSURD -> "АБСУРД"
        LogType.STORY_MEDICAL -> "МЕД"
        LogType.STORY_RIVAL -> "КОНК"
        else -> null
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(timeStr, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono), color = AmberDim)
            Spacer(Modifier.width(5.dp))
            Text("[${log.sender}]", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
            if (typeTag != null) {
                Spacer(Modifier.width(4.dp))
                TerminalBadge(typeTag, color)
            }
            if (source == LogSource.GEMINI || source == LogSource.AUTO) {
                Spacer(Modifier.width(4.dp))
                TerminalBadge(source.badge, if (source == LogSource.GEMINI) SignalOk else SignalStress)
            }
        }
        Text("> ${log.text}", style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun TacticalChoiceRow(index: Int, choice: TacticalChoice, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("tactical_choice_$index")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[$index] ${choice.label}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = choice.operativeCallsign,
                style = MaterialTheme.typography.labelSmall,
                color = AmberBright
            )
        }
        Text(
            text = choice.description,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyRadioState(onGoToSquad: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Radio, contentDescription = "Нет активного сигнала", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 12.dp))
        Text("НЕТ АКТИВНОЙ ЧАСТОТЫ", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text("Если не включён стоп-приказ, свободные бойцы скоро сами возьмут контракт ради денег.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onGoToSquad, modifier = Modifier.heightIn(min = 48.dp)) { Text("ПЕРЕЙТИ В ШТАБ") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) { Text("НАСТРОЙКИ ТЕРМИНАЛА") }
    }
}
