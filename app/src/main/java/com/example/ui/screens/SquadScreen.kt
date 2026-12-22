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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import com.example.data.db.OperativeEntity
import com.example.data.db.SquadEntity
import com.example.data.model.ContractCatalog
import com.example.data.model.MissionStatus
import com.example.data.model.OperativeRole
import com.example.data.model.OperativeStatus
import com.example.data.model.PmcTier
import com.example.data.model.TraitCatalog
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

@Composable
fun SquadScreen(
    state: TerminalUiState,
    onBack: () -> Unit,
    onCreateSquad: (String) -> Unit,
    onRenameSquad: (Long, String) -> Unit,
    onAssignToSlot: (opId: Long, squadId: Long, slotIndex: Int) -> Unit,
    onRemoveFromSquad: (opId: Long) -> Unit,
    onLaunchMission: (String, List<Long>) -> Unit,
    onOpenDossier: (Long) -> Unit,
    onGoToContracts: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val base = state.baseState
    val pmcTier = PmcTier.forRep(base?.reputation ?: 0)
    val livingOps = state.operatives.filter { it.statusName != OperativeStatus.DEAD.name }
    val unassignedOps = livingOps.filter { it.squadId == null }
    val selectedContract = ContractCatalog.byId(base?.selectedContractId ?: ContractCatalog.ALL.first().id)
    val missionActive = state.mission?.statusName in setOf(
        MissionStatus.EN_ROUTE.name,
        MissionStatus.AWAITING_ORDER.name
    )
    val nowMs = System.currentTimeMillis()

    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingSquad by remember { mutableStateOf<SquadEntity?>(null) }
    var pickingSlot by remember { mutableStateOf<Pair<SquadEntity, Int>?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Шапка: ТОЛЬКО отряды и лимиты
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("squad_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад к эфиру", tint = AmberBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("ОТРЯДЫ // СЛОТЫ", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "АКТИВНЫХ: ${state.squads.size}/${pmcTier.maxActiveSquads} | РЕЗЕРВ: ${unassignedOps.size} | УР.${pmcTier.rank}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                        color = AmberBright
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }
        }

        // Создание нового отряда / информация об открытии 2-го и 3-го
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.squads.size < pmcTier.maxActiveSquads) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("create_squad_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(" СОЗДАТЬ ОТРЯД (${state.squads.size + 1}/${pmcTier.maxActiveSquads})", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    val nextInfo = when (pmcTier.maxActiveSquads) {
                        1 -> "2-й отряд откроется на Ур.3 (45 РЕП)"
                        2 -> "3-й отряд откроется на Ур.5 (200 РЕП)"
                        else -> "Достигнут максимум: 3 активных отряда по 4 чел."
                    }
                    Text(
                        text = "ЛИМИТ ОТРЯДОВ: ${state.squads.size}/${pmcTier.maxActiveSquads} — $nextInfo",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberMuted,
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                    )
                }
            }
        }

        if (state.squads.isEmpty()) {
            item {
                TuiFrame(title = "НЕТ ОТРЯДОВ") {
                    Text(
                        "Создайте первый отряд и расставьте бойцов по 4 слотам. Без вашего решения никто в отряд не попадёт.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberMuted
                    )
                }
            }
        }

        // Карточки отрядов: имя, редактирование, 4 слота (занятых или пустых) и запуск на выбранный контракт
        items(state.squads, key = { it.id }) { squad ->
            val membersBySlot = livingOps
                .filter { it.squadId == squad.id && it.squadSlotIndex != null }
                .associateBy { it.squadSlotIndex!! }
            val squadMembers = livingOps.filter { it.squadId == squad.id }
            val restingCount = squadMembers.count { it.statusName == OperativeStatus.RESTING.name || it.fatigue >= 60 }
            val deployableIds = squadMembers
                .filter { it.statusName in setOf(OperativeStatus.READY.name, OperativeStatus.RESTING.name) }
                .map { it.id }

            TuiFrame(
                title = "${squad.name.uppercase()} (${squadMembers.size}/${squad.maxSlots})",
                trailing = {
                    IconButton(
                        onClick = { renamingSquad = squad },
                        modifier = Modifier.testTag("rename_squad_${squad.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Переименовать отряд ${squad.name}", tint = AmberBright)
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (slotIdx in 0 until squad.maxSlots) {
                        val op = membersBySlot[slotIdx]
                        if (op != null) {
                            SquadOccupiedSlotRow(
                                slotIndex = slotIdx,
                                op = op,
                                nowMs = nowMs,
                                onClick = { onOpenDossier(op.id) },
                                onRemove = { onRemoveFromSquad(op.id) }
                            )
                        } else {
                            SquadEmptySlotRow(
                                slotIndex = slotIdx,
                                reserveCount = unassignedOps.size,
                                onClick = { pickingSlot = squad to slotIdx }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onGoToContracts,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("ЗАКАЗ:\n${selectedContract.sectorCode}", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                        }
                        Button(
                            onClick = { onLaunchMission(selectedContract.id, deployableIds) },
                            enabled = !missionActive && deployableIds.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("launch_squad_${squad.id}")
                        ) {
                            Text(
                                text = when {
                                    missionActive -> "ИДЁТ ВЫЛАЗКА"
                                    deployableIds.isEmpty() -> "ПУСТОЙ ОТРЯД"
                                    restingCount > 0 -> "ПОДНЯТЬ СОННЫХ (${deployableIds.size})"
                                    else -> "В РЕЙД: ${selectedContract.sectorCode} (${deployableIds.size})"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        SquadNameDialog(
            title = "НОВЫЙ ОТРЯД",
            initialName = "ОТДЕЛЕНИЕ-${state.squads.size + 1}",
            confirmLabel = "СОЗДАТЬ",
            onConfirm = { name ->
                onCreateSquad(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    renamingSquad?.let { sq ->
        SquadNameDialog(
            title = "ПЕРЕИМЕНОВАТЬ ОТРЯД",
            initialName = sq.name,
            confirmLabel = "СОХРАНИТЬ",
            onConfirm = { newName ->
                onRenameSquad(sq.id, newName)
                renamingSquad = null
            },
            onDismiss = { renamingSquad = null }
        )
    }

    pickingSlot?.let { (squad, slotIdx) ->
        AssignOperativeDialog(
            squadName = squad.name,
            slotIndex = slotIdx,
            reserve = unassignedOps,
            onAssign = { opId ->
                onAssignToSlot(opId, squad.id, slotIdx)
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null }
        )
    }
}

@Composable
private fun SquadOccupiedSlotRow(
    slotIndex: Int,
    op: OperativeEntity,
    nowMs: Long,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val role = OperativeRole.fromCode(op.roleName)
    val stEnum = OperativeStatus.entries.firstOrNull { it.name == op.statusName } ?: OperativeStatus.READY
    val canRemove = stEnum != OperativeStatus.DEPLOYED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (stEnum == OperativeStatus.RESTING) SignalStress else MaterialTheme.colorScheme.outline)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(start = 6.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
            .testTag("squad_slot_filled_$slotIndex"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "${slotIndex + 1}",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsLatinMono),
            color = AmberMuted
        )
        PortraitAvatar(
            portraitKey = op.portraitKey,
            callsign = op.callsign,
            size = 40.dp,
            borderColor = when (stEnum) {
                OperativeStatus.READY -> SignalOk
                OperativeStatus.RESTING -> SignalStress
                else -> AmberBright
            }
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${op.callsign} [${role.code}]${if (op.isPregnant) " ♥" else ""}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("HP", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                AsciiBar(op.hp, segments = 6, fillColor = if (op.hp < 45) SignalAlert else SignalOk)
                Text("УСТ", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                AsciiBar(op.fatigue, segments = 6, fillColor = if (op.fatigue >= 60) SignalAlert else if (op.fatigue >= 35) SignalStress else SignalOk)
            }
        }
        IconButton(
            onClick = onRemove,
            enabled = canRemove,
            modifier = Modifier.testTag("remove_from_squad_${op.id}")
        ) {
            Icon(
                imageVector = Icons.Default.PersonRemove,
                contentDescription = if (canRemove) "Убрать ${op.callsign} из отряда" else "${op.callsign} на вылазке",
                tint = if (canRemove) SignalAlert else AmberMuted.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun SquadEmptySlotRow(
    slotIndex: Int,
    reserveCount: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("squad_slot_empty_$slotIndex"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "[СЛОТ ${slotIndex + 1} — ПУСТО]",
            style = MaterialTheme.typography.labelMedium,
            color = AmberMuted
        )
        Text(
            text = if (reserveCount > 0) "+ НАЗНАЧИТЬ ($reserveCount)" else "РЕЗЕРВ ПУСТ",
            style = MaterialTheme.typography.labelSmall,
            color = if (reserveCount > 0) SignalOk else AmberMuted
        )
    }
}

@Composable
private fun SquadNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = AmberPrimary
        ) {
            TuiFrame(title = title) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 24) name = it },
                        singleLine = true,
                        label = { Text("Название отряда", color = AmberMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AmberBright,
                            unfocusedTextColor = AmberPrimary,
                            focusedBorderColor = AmberBright,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("squad_name_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("ОТМЕНА", color = AmberMuted)
                        }
                        Button(
                            onClick = { onConfirm(name.trim().ifBlank { initialName }) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("squad_name_confirm")
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignOperativeDialog(
    squadName: String,
    slotIndex: Int,
    reserve: List<OperativeEntity>,
    onAssign: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = AmberPrimary
        ) {
            TuiFrame(title = "$squadName // СЛОТ ${slotIndex + 1}") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("ОТМЕНА", color = AmberMuted)
                    }
                    if (reserve.isEmpty()) {
                        Text(
                            "Свободных бойцов в резерве нет. Наймите рекрутов во вкладке ЛЮДИ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberMuted
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(reserve, key = { it.id }) { op ->
                                val role = OperativeRole.fromCode(op.roleName)
                                val traits = op.allTraitIds().distinct().take(2).joinToString { TraitCatalog.byId(it).title }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onAssign(op.id) }
                                        .padding(7.dp)
                                        .testTag("assign_op_${op.id}"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PortraitAvatar(portraitKey = op.portraitKey, callsign = op.callsign, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${op.callsign} [${role.code}]", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                                        Text("HP:${op.hp}% | УСТ:${op.fatigue}% | ${op.age}л", style = MaterialTheme.typography.labelSmall, color = AmberPrimary)
                                        Text(traits, style = MaterialTheme.typography.labelSmall, color = AmberMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
