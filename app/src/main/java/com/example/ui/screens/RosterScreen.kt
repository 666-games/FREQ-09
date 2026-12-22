package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OperativeRole
import com.example.data.model.OperativeStatus
import com.example.data.model.PmcTier
import com.example.data.model.RecruitTier
import com.example.data.model.TraitCatalog
import com.example.domain.UpkeepCalculator
import com.example.ui.TerminalUiState
import com.example.ui.components.AsciiBar
import com.example.ui.components.PortraitAvatar
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.components.formatRemainingRest
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RosterSubTab(val label: String) {
    LIVING("ЖИВЫЕ"),
    BARRACKS("КАЗАРМА"),
    MEMORIAL("ПАМЯТЬ")
}

@Composable
fun RosterScreen(
    state: TerminalUiState,
    onBack: () -> Unit,
    onRecruitTier: (RecruitTier) -> Unit,
    onOpenDossier: (Long) -> Unit,
    onWakeOperative: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableStateOf(RosterSubTab.LIVING) }
    val base = state.baseState
    val pmcTier = PmcTier.forRep(base?.reputation ?: 0)
    val livingOps = state.operatives.filter { it.statusName != OperativeStatus.DEAD.name }
    val rosterFull = livingOps.size >= pmcTier.maxRosterCap
    val nowMs = System.currentTimeMillis()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Шапка + переключение ЖИВЫЕ / ПАМЯТЬ
        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("roster_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад к эфиру", tint = AmberBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("ЛИЧНЫЙ СОСТАВ // ${pmcTier.title.uppercase()}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "ШТАТ: ${livingOps.size}/${pmcTier.maxRosterCap} | ПОТЕРЬ: ${state.memorials.size} | CR:${base?.credits ?: 0}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                        color = if (rosterFull) SignalStress else AmberBright
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RosterSubTab.entries.forEach { tab ->
                    val active = subTab == tab
                    OutlinedButton(
                        onClick = { subTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .testTag("roster_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = when (tab) {
                                RosterSubTab.LIVING -> "ЛЮДИ (${livingOps.size})"
                                RosterSubTab.BARRACKS -> "КАЗАРМА"
                                RosterSubTab.MEMORIAL -> "ПАМЯТЬ (${state.memorials.size})"
                            },
                            color = if (active) AmberBright else AmberMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (subTab == RosterSubTab.BARRACKS) {
            val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
            val upkeep = base?.let { UpkeepCalculator.calculate(it, livingOps.size, state.squads.size) }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (base != null && upkeep != null) {
                    item {
                        TuiFrame(
                            title = "РАСХОДЫ И СОДЕРЖАНИЕ БАЗЫ",
                            borderColor = if (base.unpaidUpkeepCycles > 0) SignalAlert else MaterialTheme.colorScheme.outline
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Итого за цикл (20 мин): ${upkeep.total} CR", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                                Text(
                                    "Койки и свет: ${upkeep.bunksAndPower} CR | Пайки и фильтры: ${upkeep.rationsAndFilters} CR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberMuted
                                )
                                Text(
                                    "Жалование (${livingOps.size} чел.): ${upkeep.salaries} CR | Цех/Лаба: ${upkeep.facilityUpkeep} CR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberMuted
                                )
                                if (base.nextUpkeepEpochMs > 0L) {
                                    Text(
                                        "До следующего списания: ${formatRemainingRest(base.nextUpkeepEpochMs, nowMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalOk
                                    )
                                }
                                if (base.unpaidUpkeepCycles > 0) {
                                    Text(
                                        "[!] ДОЛГ: ${base.unpaidUpkeepCycles} пропущенных цикла! Растут стресс и риск бунта.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalAlert
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text("СВОДКИ КАЗАРМЫ (${state.barracksEvents.size})", style = MaterialTheme.typography.titleSmall, color = AmberBright)
                }
                if (state.barracksEvents.isEmpty()) {
                    item {
                        Text("Пока в казарме тихо. Бойцы отдыхают и отсыпаются.", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                    }
                } else {
                    items(state.barracksEvents, key = { it.id }) { ev ->
                        val col = when (ev.severity) {
                            "ALERT" -> SignalAlert
                            "ROMANCE" -> AmberBright
                            "WARN" -> SignalStress
                            else -> SignalOk
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, col.copy(alpha = 0.65f))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ev.title, style = MaterialTheme.typography.labelLarge, color = col, modifier = Modifier.weight(1f))
                                Text(fmt.format(Date(ev.timestampEpochMs)), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono), color = AmberMuted)
                            }
                            Text(ev.description, style = MaterialTheme.typography.bodySmall, color = AmberPrimary)
                        }
                    }
                }
            }
        } else if (subTab == RosterSubTab.MEMORIAL) {
            MemorialScreen(
                state = state,
                onBack = { subTab = RosterSubTab.LIVING },
                onOpenSettings = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                // Набор рекрутов с соблюдением лимита штата
                item {
                    TuiFrame(title = "НАЙМ РЕКРУТОВ (${livingOps.size}/${pmcTier.maxRosterCap})") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (rosterFull) {
                                Text(
                                    "Лимит штата достигнут! Повышайте репутацию ЧВК, чтобы расширить казарму (след. ранг увеличивает лимит).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalStress
                                )
                            } else {
                                Text(
                                    "Все новобранцы поступают в РЕЗЕРВ — вы сами решаете, кого поставить в отряд.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberMuted
                                )
                            }
                            RecruitTier.entries.forEach { tier ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(tier.label, style = MaterialTheme.typography.labelLarge, color = AmberBright)
                                        Text(tier.subtitle, style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                    }
                                    Button(
                                        onClick = { onRecruitTier(tier) },
                                        enabled = !rosterFull && (base?.credits ?: 0) >= tier.cost,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("recruit_${tier.name.lowercase()}")
                                    ) {
                                        Text("${tier.cost} CR", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                items(livingOps, key = { it.id }) { op ->
                    val role = OperativeRole.fromCode(op.roleName)
                    val opTraumas = state.traumas.filter { it.operativeId == op.id }
                    val squadName = state.squads.firstOrNull { it.id == op.squadId }?.name
                    val stEnum = OperativeStatus.entries.firstOrNull { it.name == op.statusName } ?: OperativeStatus.READY
                    val traitList = op.allTraitIds().distinct().map { TraitCatalog.byId(it) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (opTraumas.isNotEmpty() || op.fatigue >= 65) SignalStress else MaterialTheme.colorScheme.outline)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onOpenDossier(op.id) }
                            .padding(8.dp)
                            .testTag("roster_card_${op.callsign.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            PortraitAvatar(
                                portraitKey = op.portraitKey,
                                callsign = op.callsign,
                                size = 56.dp,
                                borderColor = when (stEnum) {
                                    OperativeStatus.READY -> SignalOk
                                    OperativeStatus.RESTING -> SignalStress
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${op.callsign} [${role.code}]${if (op.isPregnant) " ♥" else ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AmberPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TerminalBadge(
                                        text = if (stEnum == OperativeStatus.RESTING) "СОН ${formatRemainingRest(op.restUntilEpochMs, nowMs)}" else stEnum.label,
                                        color = when (stEnum) {
                                            OperativeStatus.READY -> SignalOk
                                            OperativeStatus.DEPLOYED -> AmberBright
                                            else -> SignalStress
                                        }
                                    )
                                }
                                Text(
                                    text = "${op.fullName} | ${op.age}л, ${op.heightCm}см, ${op.weightKg}кг",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ОТРЯД: ${squadName ?: "В РЕЗЕРВЕ"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (squadName != null) SignalOk else AmberMuted
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("HP", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                    AsciiBar(op.hp, segments = 8, fillColor = if (op.hp < 45) SignalAlert else SignalOk)
                                    Text("УСТ", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                    AsciiBar(op.fatigue, segments = 8, fillColor = if (op.fatigue >= 60) SignalAlert else if (op.fatigue >= 35) SignalStress else SignalOk)
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        val traitSummary = traitList.joinToString(" • ") { t ->
                            val sign = when {
                                t.isNegative -> "-"
                                t.isNeutral -> "~"
                                else -> "+"
                            }
                            "$sign${t.title}"
                        }
                        Text(
                            text = "ЧЕРТЫ: $traitSummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBright,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (opTraumas.isNotEmpty()) {
                            Text(
                                text = "МЕД: ${opTraumas.joinToString { it.title }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalStress
                            )
                        }
                        if (stEnum == OperativeStatus.RESTING) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = { onWakeOperative(op.id) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("РАЗБУДИТЬ СЕЙЧАС (+СТРЕСС)", style = MaterialTheme.typography.labelSmall, color = SignalAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}
