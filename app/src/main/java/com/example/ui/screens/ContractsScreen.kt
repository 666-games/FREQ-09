package com.example.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContractCatalog
import com.example.data.model.ContractTier
import com.example.data.model.MissionStatus
import com.example.data.model.OperativeStatus
import com.example.data.model.PmcTier
import com.example.domain.FactionCatalog
import com.example.domain.GameMath
import com.example.ui.TerminalUiState
import com.example.ui.components.AsciiBar
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress

private enum class ContractsSubTab(val label: String) {
    LIST("ЗАКАЗЫ"),
    FACTIONS("ФРАКЦИИ")
}

@Composable
fun ContractsScreen(
    state: TerminalUiState,
    onBack: () -> Unit,
    onSelectContract: (String) -> Unit,
    onLaunchMission: (String, List<Long>) -> Unit,
    onMarkContractsSeen: (List<String>) -> Unit,
    onGoToSquads: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val base = state.baseState
    val pmcTier = PmcTier.forRep(base?.reputation ?: 0)
    val rareChance = GameMath.rareContractChancePercent(base?.reputation ?: 0)
    val seenIds = base?.seenContracts() ?: emptySet()
    val visibleContracts = remember(base?.reputation, base?.rareContractUnlockedId) {
        ContractCatalog.ALL.filter { c ->
            c.tier == ContractTier.STREET ||
                c.tier == ContractTier.SECTOR ||
                c.id == base?.rareContractUnlockedId ||
                pmcTier.rank >= 4
        }
    }
    val unseenIds = visibleContracts.map { it.id }.filter { it !in seenIds }
    val selectedContractId = base?.selectedContractId ?: ContractCatalog.ALL.first().id
    val missionActive = state.mission?.statusName in setOf(
        MissionStatus.EN_ROUTE.name,
        MissionStatus.AWAITING_ORDER.name
    )

    var selectedSquadId by remember(state.squads) {
        mutableStateOf(state.squads.firstOrNull()?.id)
    }

    val chosenSquad = state.squads.firstOrNull { it.id == selectedSquadId } ?: state.squads.firstOrNull()
    val squadMembers = remember(chosenSquad?.id, state.operatives) {
        if (chosenSquad == null) emptyList()
        else state.operatives.filter { it.statusName != OperativeStatus.DEAD.name && it.squadId == chosenSquad.id }
    }
    val restingCount = squadMembers.count { it.statusName == OperativeStatus.RESTING.name || it.fatigue >= 60 }
    val deployableIds = squadMembers
        .filter { it.statusName in setOf(OperativeStatus.READY.name, OperativeStatus.RESTING.name) }
        .map { it.id }

    var subTab by remember { mutableStateOf(ContractsSubTab.LIST) }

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("contracts_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад к эфиру", tint = AmberBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("КОНТРАКТЫ // УЛЕЙ", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "УР.${pmcTier.rank} | РЕП:${base?.reputation ?: 0} | РЕДК.ШАНС:$rareChance% | НОВЫХ:${unseenIds.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                        color = if (unseenIds.isNotEmpty()) SignalOk else AmberBright
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ContractsSubTab.entries.forEach { tab ->
                    val active = subTab == tab
                    OutlinedButton(
                        onClick = { subTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .testTag("contracts_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            color = if (active) AmberBright else AmberMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (subTab == ContractsSubTab.FACTIONS) {
            item {
                Text(
                    text = "Враждебные фракции поднимают цены в магазине (+25%) и устраивают засады; союзники дают скидки (-12%).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberMuted
                )
            }
            items(FactionCatalog.ALL, key = { it.id }) { def ->
                val rel = state.factions.firstOrNull { it.factionId == def.id }
                val rep = rel?.rep ?: def.defaultRep
                val label = FactionCatalog.standingLabel(rep)
                val col = when {
                    rep <= -15 -> SignalAlert
                    rep >= 25 -> SignalOk
                    else -> AmberBright
                }
                val priceTag = when {
                    rep <= -45 -> "Цены: +25%"
                    rep <= -15 -> "Цены: +12%"
                    rep >= 60 -> "Цены: -12%"
                    rep >= 25 -> "Цены: -6%"
                    else -> "Цены: база"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, col.copy(alpha = 0.65f))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(def.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = col, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TerminalBadge("$label ($rep)", col)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsciiBar(value = rep + 100, max = 200, segments = 10, fillColor = col)
                        Text(priceTag, style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                    }
                    Text(def.sectorNote, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                    if (rel != null && rel.lastEvent.isNotBlank()) {
                        Text("» ${rel.lastEvent}", style = MaterialTheme.typography.labelSmall, color = AmberPrimary)
                    }
                }
            }
        } else {

        // Лента конкурентов
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalStress.copy(alpha = 0.55f))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = base?.rivalTickerLine ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalStress
                )
            }
        }

        if (unseenIds.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { onMarkContractsSeen(unseenIds) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mark_contracts_seen")
                ) {
                    Text("ОТМЕТИТЬ ВСЕ НОВЫЕ ПРОСМОТРЕННЫМИ (${unseenIds.size})", style = MaterialTheme.typography.labelSmall, color = SignalOk)
                }
            }
        }

        // Список контрактов с меткой [НОВЫЙ]
        items(visibleContracts, key = { it.id }) { contract ->
            val isSelected = contract.id == selectedContractId
            val isNew = contract.id !in seenIds
            val beaconsHere = state.beacons.filter { it.sectorId == contract.id }
            val isRare = contract.tier == ContractTier.CORPORATE || contract.tier == ContractTier.ELITE

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = when {
                            isNew -> SignalOk
                            isRare -> SignalOk
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline
                        }
                    )
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable {
                        onSelectContract(contract.id)
                        if (isNew) onMarkContractsSeen(listOf(contract.id))
                    }
                    .padding(9.dp)
                    .testTag("contract_card_${contract.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isNew) {
                            TerminalBadge(text = "НОВЫЙ", color = SignalOk)
                        }
                        Text(
                            text = "${if (isSelected) "► " else ""}${contract.title.uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isRare || isNew) SignalOk else if (isSelected) AmberBright else AmberPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${contract.rewardCredits} CR",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsLatinMono),
                        color = SignalOk
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "[${contract.tier.label}] ЗАКАЗЧИК: ${contract.clientName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isRare) SignalOk else AmberMuted
                )
                Text(
                    text = "ЦЕЛЬ: ${contract.objective}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberBright
                )
                Text(
                    text = "РИСК: ${contract.riskLabel} | +${contract.repReward} РЕП | ${contract.frequencyMhz} MHz",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberMuted
                )
                if (beaconsHere.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "[!] МАЯК ТЕЛА: ${beaconsHere.joinToString { it.fallenCallsign }} (ЛУТ + СНАРЯЖЕНИЕ)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SignalAlert
                    )
                }
            }
        }

        // Назначение отряда на выбранный контракт
        item {
            TuiFrame(title = "ОТПРАВКА ОТРЯДА НА ЗАКАЗ") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.squads.isEmpty()) {
                        Text(
                            "Сначала создайте и укомплектуйте отряд во вкладке ОТРЯД.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberMuted
                        )
                        OutlinedButton(
                            onClick = onGoToSquads,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("ПЕРЕЙТИ К ОТРЯДАМ", color = AmberBright)
                        }
                    } else {
                        state.squads.forEach { sq ->
                            val isSel = sq.id == chosenSquad?.id
                            val count = state.operatives.count { it.statusName != OperativeStatus.DEAD.name && it.squadId == sq.id }
                            val sqResting = state.operatives.count { it.squadId == sq.id && it.statusName == OperativeStatus.RESTING.name }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                    .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .clickable { selectedSquadId = sq.id }
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${if (isSel) "► " else ""}${sq.name} ($count/${sq.maxSlots})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSel) AmberBright else AmberPrimary
                                )
                                Text(
                                    text = if (sqResting > 0) "СПЯТ: $sqResting" else "ГОТОВ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sqResting > 0) SignalStress else SignalOk
                                )
                            }
                        }

                        if (restingCount > 0) {
                            Text(
                                "[!] В отряде $restingCount чел. отдыхают или устали — вылазка без сна вызовет стресс, ошибки и скандалы!",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalStress
                            )
                        }

                        Button(
                            onClick = { onLaunchMission(selectedContractId, deployableIds) },
                            enabled = !missionActive && deployableIds.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("contracts_launch_button")
                        ) {
                            Text(
                                text = when {
                                    missionActive -> "ИДЁТ АКТИВНАЯ ВЫЛАЗКА (СМ. ЭФИР)"
                                    deployableIds.isEmpty() -> "В ОТРЯДЕ НЕТ БОЙЦОВ"
                                    restingCount > 0 -> "ПОДНЯТЬ ПО ТРЕВОГЕ (${deployableIds.size} ЧЕЛ.)"
                                    else -> "ОТПРАВИТЬ «${chosenSquad?.name ?: ""}» (${deployableIds.size} ЧЕЛ.)"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
