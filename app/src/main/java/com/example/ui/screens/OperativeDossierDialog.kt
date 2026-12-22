package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.BondEntity
import com.example.data.db.ChronicleEntryEntity
import com.example.data.db.EquipmentInstanceEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.OwnedEquipmentEntity
import com.example.data.db.RelicWeaponEntity
import com.example.data.db.SquadEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.EquipSlot
import com.example.data.model.EquipmentCatalog
import com.example.data.model.OperativeRole
import com.example.data.model.OperativeStatus
import com.example.data.model.TraitCatalog
import com.example.domain.GameMath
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

@Composable
fun OperativeDossierDialog(
    operative: OperativeEntity,
    allOperatives: List<OperativeEntity>,
    squads: List<SquadEntity>,
    ownedEquipment: List<OwnedEquipmentEntity>,
    equipmentInstances: List<EquipmentInstanceEntity>,
    bonds: List<BondEntity>,
    traumas: List<TraumaEntity>,
    relics: List<RelicWeaponEntity>,
    chronicle: List<ChronicleEntryEntity>,
    onDismiss: () -> Unit,
    onTreatBody: () -> Unit,
    onTreatStress: () -> Unit,
    onHealTrauma: (TraumaEntity) -> Unit,
    onWakeOperative: () -> Unit,
    onRemoveFromSquad: () -> Unit,
    onEquipInstance: (Long) -> Unit,
    onUnequipSlot: (EquipSlot) -> Unit,
    onAssignRelic: (Long) -> Unit
) {
    val role = OperativeRole.fromCode(operative.roleName)
    val myTraumas = traumas.filter { it.operativeId == operative.id }
    val myBonds = bonds.filter { it.operativeAId == operative.id || it.operativeBId == operative.id }
    val freeInstances = equipmentInstances.filter { it.status == "INTACT" && it.assignedOperativeId == null }
    val availableRelics = relics.filter { it.locationStatus == "STORAGE" || operative.equippedRelicId == it.id }
    val squadName = squads.firstOrNull { it.id == operative.squadId }?.name
    val stEnum = OperativeStatus.entries.firstOrNull { it.name == operative.statusName } ?: OperativeStatus.READY
    val nowMs = System.currentTimeMillis()
    var pickingSlot by remember { mutableStateOf<EquipSlot?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.97f),
            contentColor = AmberPrimary
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                TuiFrame(title = "ЛИЧНОЕ ДЕЛО: ${operative.callsign} // ${operative.fullName.uppercase()}") {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dossier_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = AmberBright)
                                Text(" НАЗАД", color = AmberBright, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        // Фото, позывной, антропометрия, статус отряда
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                PortraitAvatar(
                                    portraitKey = operative.portraitKey,
                                    callsign = operative.callsign,
                                    size = 76.dp,
                                    borderColor = when (stEnum) {
                                        OperativeStatus.RESTING -> SignalStress
                                        OperativeStatus.DEAD -> SignalAlert
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${operative.callsign} [${role.code}]",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = AmberBright,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        TerminalBadge(
                                            text = stEnum.label,
                                            color = when (stEnum) {
                                                OperativeStatus.READY -> SignalOk
                                                OperativeStatus.DEPLOYED -> AmberBright
                                                OperativeStatus.DEAD -> SignalAlert
                                                else -> SignalStress
                                            }
                                        )
                                    }
                                    Text("${role.title} | ${operative.originLabel}", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                                    Text(
                                        "ВОЗРАСТ: ${operative.age} | РОСТ: ${operative.heightCm} см | ВЕС: ${operative.weightKg} кг",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberPrimary
                                    )
                                    Text(
                                        "ПРИМЕТЫ: ${operative.appearanceNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberMuted
                                    )
                                    Text(
                                        "ОТРЯД: ${squadName ?: "В РЕЗЕРВЕ"}${if (operative.squadSlotIndex != null) " (слот ${operative.squadSlotIndex + 1})" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (squadName != null) SignalOk else AmberMuted
                                    )
                                }
                            }
                        }

                        // Происхождение позывного
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("ИСТОРИЯ ПОЗЫВНОГО «${operative.callsign}»", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                                    Text(operative.callsignOrigin, style = MaterialTheme.typography.bodySmall, color = AmberPrimary)
                                }
                            }
                        }

                        // Статы, усталость, отдых, снятие из отряда
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("БОЙ:${operative.combat}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                                Text("ТЕХ:${operative.tech}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                                Text("МЕД:${operative.med}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                                Text("ИНТ:${operative.recon}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                                Text("ВОЛ:${operative.will}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("HP", style = MaterialTheme.typography.labelSmall, color = AmberMuted, modifier = Modifier.width(34.dp))
                                AsciiBar(operative.hp, fillColor = if (operative.hp < 45) SignalAlert else SignalOk)
                                Text("${operative.hp}%", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("STR", style = MaterialTheme.typography.labelSmall, color = AmberMuted, modifier = Modifier.width(34.dp))
                                AsciiBar(operative.stress, fillColor = if (operative.stress >= 65) SignalStress else AmberPrimary)
                                Text("${operative.stress}%", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("УСТ", style = MaterialTheme.typography.labelSmall, color = AmberMuted, modifier = Modifier.width(34.dp))
                                AsciiBar(operative.fatigue, fillColor = if (operative.fatigue >= 60) SignalAlert else if (operative.fatigue >= 35) SignalStress else SignalOk)
                                Text("${operative.fatigue}%", style = MaterialTheme.typography.labelSmall, color = if (operative.fatigue >= 60) SignalAlert else AmberBright)
                            }
                            if (stEnum == OperativeStatus.RESTING) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "СОН/ОТДЫХ: ~${formatRemainingRest(operative.restUntilEpochMs, nowMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalStress
                                    )
                                    OutlinedButton(
                                        onClick = onWakeOperative,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("dossier_wake_button")
                                    ) {
                                        Text("ПРЕРВАТЬ СОН", style = MaterialTheme.typography.labelSmall, color = SignalAlert)
                                    }
                                }
                            }
                            if (operative.squadId != null && operative.statusName != OperativeStatus.DEPLOYED.name) {
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = onRemoveFromSquad,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dossier_remove_squad_button")
                                ) {
                                    Text("УБРАТЬ ИЗ ОТРЯДА В РЕЗЕРВ", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "ВЕС: ${"%.1f".format(operative.totalCarryKg())} / ${"%.0f".format(operative.maxCarryKg())} кг ${if (operative.isOverweight()) "[ПЕРЕГРУЗ!]" else "[НОРМА]"} | ПАТРОНЫ: ${operative.ammo}/${operative.maxAmmoCap()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (operative.isOverweight()) SignalAlert else SignalOk
                            )
                            Text("МОТИВАЦИЯ: ${operative.motivation}", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            Text("ПРИВЫЧКА: ${operative.habit}", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            Text("МИССИЙ: ${operative.missionsCompleted} | ДОЛГ ЧВК: ${operative.debtCredits} CR", style = MaterialTheme.typography.labelSmall, color = SignalStress)
                        }

                        // Кликабельные слоты снаряжения
                        item {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(4.dp))
                            Text("СНАРЯЖЕНИЕ И СЛОТЫ (НАЖМИТЕ ДЛЯ ЗАМЕНЫ)", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                EquipSlot.entries.forEach { slot ->
                                    val slotLabel = when (slot) {
                                        EquipSlot.ARMOR -> "ОБМУНДИРОВАНИЕ"
                                        EquipSlot.WEAPON -> "ОРУЖИЕ"
                                        EquipSlot.TOOL -> "ИНСТРУМЕНТ"
                                    }
                                    val slotInfo = when (slot) {
                                        EquipSlot.ARMOR -> DossierSlotInfo(operative.armorItemId, operative.armorInstanceId, operative.armorEnchant, operative.armorDurability)
                                        EquipSlot.WEAPON -> DossierSlotInfo(operative.weaponItemId, operative.weaponInstanceId, operative.weaponEnchant, operative.weaponDurability)
                                        EquipSlot.TOOL -> DossierSlotInfo(operative.toolItemId, operative.toolInstanceId, operative.toolEnchant, operative.toolDurability)
                                    }
                                    val curDef = EquipmentCatalog.byId(slotInfo.defId)
                                    val matchingFreeCount = freeInstances.count { EquipmentCatalog.byId(it.defId).slot == slot }
                                    val encTag = if (slotInfo.enchant > 0) "+${slotInfo.enchant} " else ""
                                    val isDeployed = operative.statusName == OperativeStatus.DEPLOYED.name
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, enchantGlowColor(slotInfo.enchant).copy(alpha = 0.75f))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable(enabled = !isDeployed) { pickingSlot = slot }
                                            .heightIn(min = 52.dp)
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("equip_slot_${slot.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(slotLabel, style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                            Text(
                                                if (isDeployed) "НА ВЫЛАЗКЕ" else "СКЛАД: $matchingFreeCount ►",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (matchingFreeCount > 0 && !isDeployed) SignalOk else AmberMuted
                                            )
                                        }
                                        Text(
                                            text = "$encTag${curDef.name} [T${curDef.tier}]",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = enchantGlowColor(slotInfo.enchant)
                                        )
                                        Text(
                                            text = "Вес: ${curDef.weightKg} кг | Прочн.: ${slotInfo.durability}% | Бонус: +${curDef.statBonus}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberMuted
                                        )
                                    }
                                }
                            }
                        }

                        // Все черты характера (хорошие, нейтральные, плохие)
                        item {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(4.dp))
                            Text("ЧЕРТЫ ХАРАКТЕРА И ИЗЪЯНЫ (${operative.allTraitIds().size})", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                operative.allTraitIds().distinct().forEach { tId ->
                                    val t = TraitCatalog.byId(tId)
                                    val borderCol = when {
                                        t.isNegative -> SignalAlert
                                        t.isNeutral -> AmberBright
                                        else -> SignalOk
                                    }
                                    val prefix = when {
                                        t.isNegative -> "[-]"
                                        t.isNeutral -> "[~]"
                                        else -> "[+]"
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, borderCol.copy(alpha = 0.7f))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(7.dp)
                                    ) {
                                        Text("$prefix ${t.title.uppercase()}", style = MaterialTheme.typography.labelMedium, color = borderCol)
                                        if (t.bonusText.isNotBlank() && t.bonusText != "Нет") {
                                            Text("+ ${t.bonusText}", style = MaterialTheme.typography.labelSmall, color = SignalOk)
                                        }
                                        if (t.penaltyText.isNotBlank() && t.penaltyText != "Нет") {
                                            Text("- ${t.penaltyText}", style = MaterialTheme.typography.labelSmall, color = SignalAlert)
                                        }
                                    }
                                }
                            }
                        }

                        // Личная жизнь / беременность / измены
                        item {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text("ЛИЧНАЯ ЖИЗНЬ", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                            if (operative.partnerCallsign == null && operative.affairWithCallsign == null && !operative.isPregnant) {
                                Text("Пока без романов и скандалов.", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            }
                            if (operative.partnerCallsign != null) {
                                Text("ПОСТОЯННЫЙ ПАРТНЁР: ${operative.partnerCallsign}", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                            }
                            if (operative.affairWithCallsign != null) {
                                Text("ТАЙНАЯ СВЯЗЬ / ИЗМЕНА: ${operative.affairWithCallsign}", style = MaterialTheme.typography.labelMedium, color = SignalStress)
                            }
                            if (operative.isPregnant) {
                                Text(
                                    "БЕРЕМЕННОСТЬ: ${operative.pregnancyProgress}% (отец: ${operative.pregnancyFatherCallsign ?: "?"}${if (operative.pregnancyFromAffair) " — ИЗМЕНА!" else ""})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalAlert
                                )
                            }
                        }

                        // Медкарта
                        item {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text("МЕДКАРТА: БОЛЕЗНИ, ТРАВМЫ, ПТСР (${myTraumas.size})", style = MaterialTheme.typography.labelLarge, color = SignalStress)
                            if (myTraumas.isEmpty()) {
                                Text("Чисто. Инфекций, ожогов и срывов нет.", style = MaterialTheme.typography.bodySmall, color = SignalOk)
                            } else {
                                myTraumas.forEach { t ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).border(1.dp, SignalStress).padding(6.dp)
                                    ) {
                                        Text("■ ${t.title.uppercase()} [${t.kind}]", style = MaterialTheme.typography.labelMedium, color = SignalStress)
                                        Text(t.description, style = MaterialTheme.typography.bodySmall, color = AmberPrimary)
                                        Text(t.statPenaltyText, style = MaterialTheme.typography.labelSmall, color = SignalAlert)
                                        Spacer(Modifier.height(4.dp))
                                        OutlinedButton(onClick = { onHealTrauma(t) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Text(
                                                if (t.kind == "PREGNANCY") "НАБЛЮДЕНИЕ / РОДБЛОК (${t.healCost} CR)" else "ЛЕЧЕНИЕ (${t.healCost} CR)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberBright
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Связи в отряде
                        item {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text("СВЯЗИ В ОТРЯДЕ", style = MaterialTheme.typography.labelLarge, color = AmberPrimary)
                            if (myBonds.isEmpty()) {
                                Text("Пока без тесных связей.", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            } else {
                                myBonds.forEach { b ->
                                    val otherId = if (b.operativeAId == operative.id) b.operativeBId else b.operativeAId
                                    val other = allOperatives.firstOrNull { it.id == otherId }
                                    if (other != null) {
                                        val sign = if (b.level >= 0) "+${b.level}" else "${b.level}"
                                        val col = if (b.relationTag == "ИЗМЕНА" || b.relationTag == "РЕВНОСТЬ" || b.level < 0) SignalAlert else SignalOk
                                        Column(modifier = Modifier.padding(top = 4.dp)) {
                                            Text("${other.callsign} [$sign] — ${GameMath.bondLevelLabel(b.level, b.relationTag)}", style = MaterialTheme.typography.labelMedium, color = col)
                                            Text("  » ${b.lastMemory}", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                                        }
                                    }
                                }
                            }
                        }

                        if (availableRelics.isNotEmpty() && operative.statusName != OperativeStatus.DEAD.name) {
                            item {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Text("ИМЕННОЕ ОРУЖИЕ (РЕЛИКВИЯ)", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                                availableRelics.forEach { r ->
                                    val eq = operative.equippedRelicId == r.id
                                    OutlinedButton(
                                        onClick = { onAssignRelic(r.id) },
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp)
                                    ) {
                                        Text(if (eq) "✓ ${r.name} (ЭКИП.)" else "ВЫДАТЬ: ${r.name}", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                                    }
                                }
                            }
                        }

                        if (operative.statusName != OperativeStatus.DEAD.name) {
                            item {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onTreatBody, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                        Text("МЕДОТСЕК\n110 CR", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(onClick = onTreatStress, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                        Text("ПСИХОБЛОК\n95 CR", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                                    }
                                }
                            }
                        }

                        // Летопись (дневник) бойца
                        item {
                            val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(4.dp))
                            Text("ЛЕТОПИСЬ БОЙЦА (${chronicle.size})", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                            if (chronicle.isEmpty()) {
                                Text("Записей пока нет.", style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    chronicle.take(20).forEach { entry ->
                                        val col = when (entry.category) {
                                            "DEATH", "WOUND" -> SignalAlert
                                            "ROMANCE", "CALLSIGN" -> AmberBright
                                            "MISSION", "GEAR" -> SignalOk
                                            "BARRACKS" -> SignalStress
                                            else -> AmberMuted
                                        }
                                        val tag = when (entry.category) {
                                            "MISSION" -> "РЕЙД"
                                            "ROMANCE" -> "ЛИЧН"
                                            "CALLSIGN" -> "ПОЗВ"
                                            "WOUND" -> "ТРАВ"
                                            "GEAR" -> "ЭКИП"
                                            "BARRACKS" -> "БАЗА"
                                            "DEATH" -> "ГИБЛ"
                                            else -> "НАЙМ"
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = fmt.format(Date(entry.timestampEpochMs)),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                                                color = AmberMuted
                                            )
                                            TerminalBadge(tag, col)
                                            Text(
                                                text = entry.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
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

    pickingSlot?.let { slot ->
        val slotLabel = when (slot) {
            EquipSlot.ARMOR -> "ОБМУНДИРОВАНИЕ"
            EquipSlot.WEAPON -> "ОРУЖИЕ"
            EquipSlot.TOOL -> "ИНСТРУМЕНТ"
        }
        val currentInstId = when (slot) {
            EquipSlot.ARMOR -> operative.armorInstanceId
            EquipSlot.WEAPON -> operative.weaponInstanceId
            EquipSlot.TOOL -> operative.toolInstanceId
        }
        val availableItems = freeInstances.filter { EquipmentCatalog.byId(it.defId).slot == slot }

        EquipmentPickerDialog(
            title = "ВЫБОР: $slotLabel",
            items = availableItems,
            canUnequip = currentInstId != null,
            onSelect = { instId ->
                onEquipInstance(instId)
                pickingSlot = null
            },
            onUnequip = {
                onUnequipSlot(slot)
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null }
        )
    }
}

@Composable
private fun EquipmentPickerDialog(
    title: String,
    items: List<EquipmentInstanceEntity>,
    canUnequip: Boolean,
    onSelect: (Long) -> Unit,
    onUnequip: () -> Unit,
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
            TuiFrame(title = title) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть", tint = AmberBright)
                        Text(" ОТМЕНА", color = AmberBright, style = MaterialTheme.typography.labelLarge)
                    }
                    if (canUnequip) {
                        OutlinedButton(
                            onClick = onUnequip,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("equip_picker_unequip")
                        ) {
                            Text("СНЯТЬ ТЕКУЩЕЕ НА СКЛАД", color = SignalStress, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (items.isEmpty()) {
                        Text(
                            "На складе нет свободных подходящих предметов. Купите их в МАГАЗИНЕ или изготовьте в ЦЕХУ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberMuted
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(items, key = { it.id }) { inst ->
                                val eq = EquipmentCatalog.byId(inst.defId)
                                val col = enchantGlowColor(inst.enchantLevel)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, col.copy(alpha = 0.8f))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onSelect(inst.id) }
                                        .heightIn(min = 48.dp)
                                        .padding(8.dp)
                                        .testTag("pick_instance_${inst.id}")
                                ) {
                                    Text(
                                        text = "${inst.displayName()} [T${eq.tier}]",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = col
                                    )
                                    Text(
                                        text = "Вес: ${eq.weightKg} кг | Прочн.: ${inst.durability}% | Бонус: +${eq.statBonus + inst.enchantLevel * 2}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class DossierSlotInfo(val defId: String, val instId: Long?, val enchant: Int, val durability: Int)
