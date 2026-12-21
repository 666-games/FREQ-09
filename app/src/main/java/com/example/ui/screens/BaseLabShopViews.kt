package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.EquipmentInstanceEntity
import com.example.data.model.ContractCatalog
import com.example.data.model.EnchantRules
import com.example.data.model.EquipSlot
import com.example.data.model.EquipmentCatalog
import com.example.data.model.EspionageCatalog
import com.example.data.model.FacilityCatalog
import com.example.data.model.GearType
import com.example.data.model.OperativeStatus
import com.example.data.model.PmcTier
import com.example.ui.TerminalUiState
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress

fun enchantGlowColor(level: Int): Color = when {
    level >= 10 -> SignalAlert
    level >= 6 -> SignalOk
    level >= 3 -> AmberBright
    else -> AmberPrimary
}

fun LazyListScope.storageSection(
    state: TerminalUiState,
    onEquipInstance: (Long, Long) -> Unit,
    onUnequipSlot: (Long, EquipSlot) -> Unit,
    onEnchantInstance: (Long, Boolean) -> Unit,
    onRepairInstance: (Long) -> Unit,
    onSalvageInstance: (Long) -> Unit,
    onAssignRelic: (Long, Long) -> Unit
) {
    val base = state.baseState
    val livingOps = state.operatives.filter { it.statusName != OperativeStatus.DEAD.name }
    val firstAliveOp = livingOps.firstOrNull()
    val opMap = state.operatives.associateBy { it.id }
    val ownedGear = state.gear.filter { it.quantity > 0 }
    val workshopLv = base?.workshopLevel ?: 0

    item {
        TuiFrame(title = "МАТЕРИАЛЫ, СВИТКИ И ЧЕРТЕЖИ") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "ЛОМ: ${base?.scrapCount ?: 0} | СПЛАВ: ${base?.alloyCount ?: 0} | ЯДРА: ${base?.bioCoreCount ?: 0}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsLatinMono),
                    color = AmberBright
                )
                Text(
                    "СВ.ОРУЖ: ${base?.enchantScrollWeapon ?: 0} | СВ.БРОНИ: ${base?.enchantScrollArmor ?: 0} | БЛАГОСЛ.: ${base?.blessedScrollCount ?: 0}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if ((base?.blessedScrollCount ?: 0) > 0) SignalOk else AmberMuted
                )
                val bps = base?.unlockedBlueprints().orEmpty()
                Text(
                    if (bps.isEmpty()) "ЧЕРТЕЖИ: нет (добываются шпионажем в ЦЕХ/ЛАБ)"
                    else "ЧЕРТЕЖИ (${bps.size}): ${bps.joinToString { EquipmentCatalog.byId(it).name }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bps.isNotEmpty()) SignalOk else AmberMuted
                )
            }
        }
    }

    item {
        Text(
            "══ ВАШЕ СНАРЯЖЕНИЕ (${state.equipmentInstances.size}) ══",
            style = MaterialTheme.typography.titleSmall,
            color = AmberBright,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    if (state.equipmentInstances.isEmpty()) {
        item {
            Text(
                "Склад пуст. Покупайте в МАГАЗИН или крафтите в ЦЕХ/ЛАБ.",
                style = MaterialTheme.typography.bodySmall,
                color = AmberMuted,
                modifier = Modifier.padding(8.dp)
            )
        }
    } else {
        items(state.equipmentInstances, key = { "inst_${it.id}" }) { inst ->
            EquipmentInstanceCard(
                inst = inst,
                ownerCallsign = inst.assignedOperativeId?.let { opMap[it]?.callsign },
                firstAliveCallsign = firstAliveOp?.callsign,
                firstAliveId = firstAliveOp?.id,
                workshopLv = workshopLv,
                hasNormalScroll = if (EquipmentCatalog.byId(inst.defId).slot == EquipSlot.WEAPON) {
                    (base?.enchantScrollWeapon ?: 0) > 0
                } else {
                    (base?.enchantScrollArmor ?: 0) > 0
                },
                hasBlessedScroll = (base?.blessedScrollCount ?: 0) > 0,
                onEquip = { opId -> onEquipInstance(inst.id, opId) },
                onUnequip = { opId -> onUnequipSlot(opId, EquipmentCatalog.byId(inst.defId).slot) },
                onEnchant = { blessed -> onEnchantInstance(inst.id, blessed) },
                onRepair = { onRepairInstance(inst.id) },
                onSalvage = { onSalvageInstance(inst.id) }
            )
        }
    }

    // Имеющиеся расходники (только > 0!)
    if (ownedGear.isNotEmpty()) {
        item {
            Text(
                "══ РАСХОДНИКИ НА СКЛАДЕ (${ownedGear.size}) ══",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(ownedGear, key = { "own_g_${it.gearTypeName}" }) { item ->
            val type = GearType.entries.firstOrNull { it.name == item.gearTypeName }
            if (type != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(type.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = AmberPrimary)
                        Text("ВЕС: ${type.weightKg} кг | ${type.description}", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                    }
                    TerminalBadge("x${item.quantity}", SignalOk)
                }
            }
        }
    }

    // Реликвии
    if (state.relics.isNotEmpty()) {
        item {
            TuiFrame(title = "ИМЕННЫЕ РЕЛИКВИИ (${state.relics.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.relics.forEach { relic ->
                        val holder = state.operatives.firstOrNull { it.equippedRelicId == relic.id }
                        val statusColor = when (relic.locationStatus) {
                            "LOST_BEACON" -> SignalAlert
                            "EQUIPPED" -> AmberBright
                            else -> SignalOk
                        }
                        val statusText = when (relic.locationStatus) {
                            "LOST_BEACON" -> "МАЯК: ${relic.sectorId?.let { ContractCatalog.byId(it).title } ?: "СЕКТОР"}"
                            "EQUIPPED" -> "У ${holder?.callsign ?: "БОЙЦА"}"
                            else -> "НА СКЛАДЕ"
                        }
                        Column(modifier = Modifier.fillMaxWidth().border(1.dp, statusColor).padding(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(relic.name, style = MaterialTheme.typography.labelLarge, color = AmberBright)
                                TerminalBadge(statusText, statusColor)
                            }
                            Text("БЫВШИЙ: ${relic.formerOwnerCallsign} | ${relic.bonusStatText}", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                            if (relic.locationStatus == "STORAGE" && firstAliveOp != null) {
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(onClick = { onAssignRelic(relic.id, firstAliveOp.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("ВЫДАТЬ ${firstAliveOp.callsign}", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EquipmentInstanceCard(
    inst: EquipmentInstanceEntity,
    ownerCallsign: String?,
    firstAliveCallsign: String?,
    firstAliveId: Long?,
    workshopLv: Int,
    hasNormalScroll: Boolean,
    hasBlessedScroll: Boolean,
    onEquip: (Long) -> Unit,
    onUnequip: (Long) -> Unit,
    onEnchant: (Boolean) -> Unit,
    onRepair: () -> Unit,
    onSalvage: () -> Unit
) {
    val def = EquipmentCatalog.byId(inst.defId)
    val glow = enchantGlowColor(inst.enchantLevel)
    val lost = inst.status != "INTACT"
    val chance = EnchantRules.successChancePercent(inst.enchantLevel, workshopLv)
    val risky = inst.enchantLevel >= EnchantRules.SAFE_LEVEL
    val repairCost = (((100 - inst.durability) + 9) / 10) * EnchantRules.REPAIR_CREDITS_PER_10
    val totalBonus = EnchantRules.totalBonus(def, inst.enchantLevel, inst.durability)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (lost) SignalAlert else glow)
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    "Т${def.tier} ${inst.displayName()}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (lost) SignalAlert else glow
                )
                Text(
                    "${def.slot.label} | БОНУС: +$totalBonus% | ВЕС: ${def.weightKg} кг | ПРОЧН: ${inst.durability}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (inst.durability < 35) SignalAlert else AmberBright
                )
                val history = buildList {
                    if (inst.isCrafted) add("КРАФТ")
                    if (inst.missionsSurvived > 0) add("ВЫЖИЛ В ${inst.missionsSurvived} ВЫЛ.")
                    inst.formerOwnerCallsign?.let { add("БЫВШ: $it") }
                    if (def.envSealed) add("ГЕРМО")
                }.joinToString(" | ")
                if (history.isNotEmpty()) {
                    Text(history, style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                }
            }
            TerminalBadge(
                text = when {
                    lost -> "МАЯК"
                    ownerCallsign != null -> ownerCallsign
                    else -> "СКЛАД"
                },
                color = when {
                    lost -> SignalAlert
                    ownerCallsign != null -> AmberBright
                    else -> SignalOk
                }
            )
        }

        if (lost) {
            Text(
                "УТЕРЯНО С ТЕЛОМ в «${inst.sectorId?.let { ContractCatalog.byId(it).title } ?: "секторе"}». Отправьте группу к маяку!",
                style = MaterialTheme.typography.labelSmall,
                color = SignalAlert
            )
        } else {
            Text(
                if (risky) "ЗАТОЧКА +${inst.enchantLevel}→+${inst.enchantLevel + 1}: шанс $chance% (ПРОВАЛ = ПОЛНЫЙ СЛОМ В ЛОМ!)"
                else "ЗАТОЧКА +${inst.enchantLevel}→+${inst.enchantLevel + 1}: БЕЗОПАСНО 100%",
                style = MaterialTheme.typography.labelSmall,
                color = if (risky) SignalStress else SignalOk
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (inst.enchantLevel < EnchantRules.MAX_LEVEL) {
                    Button(
                        onClick = { onEnchant(false) },
                        enabled = hasNormalScroll,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (risky) SignalAlert else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("enchant_inst_${inst.id}")
                    ) {
                        Text(if (risky) "ТОЧИТЬ ($chance%)" else "ТОЧИТЬ +1", style = MaterialTheme.typography.labelSmall)
                    }
                    if (risky && hasBlessedScroll) {
                        OutlinedButton(
                            onClick = { onEnchant(true) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("БЛАГОСЛ.", style = MaterialTheme.typography.labelSmall, color = SignalOk)
                        }
                    }
                }
                if (inst.durability < 100) {
                    OutlinedButton(
                        onClick = onRepair,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("РЕМ ($repairCost)", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                    }
                }
                if (inst.assignedOperativeId != null) {
                    OutlinedButton(
                        onClick = { onUnequip(inst.assignedOperativeId) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("НА СКЛАД", style = MaterialTheme.typography.labelSmall, color = AmberPrimary)
                    }
                } else {
                    if (firstAliveId != null && firstAliveCallsign != null) {
                        OutlinedButton(
                            onClick = { onEquip(firstAliveId) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("→ $firstAliveCallsign", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                        }
                    }
                    OutlinedButton(
                        onClick = onSalvage,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("В ЛОМ", style = MaterialTheme.typography.labelSmall, color = SignalStress)
                    }
                }
            }
        }
    }
}

fun LazyListScope.shopSection(
    state: TerminalUiState,
    onBuyEquipment: (String) -> Unit,
    onBuyScroll: (String) -> Unit,
    onBuyGear: (GearType) -> Unit
) {
    val base = state.baseState
    val credits = base?.credits ?: 0
    val pmcTier = PmcTier.forRep(base?.reputation ?: 0)
    val gearMap = state.gear.associate { it.gearTypeName to it.quantity }

    item {
        TuiFrame(title = "ЧЁРНЫЙ РЫНОК И АРСЕНАЛ КОРПОРАЦИЙ") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "ДОПУСК ЧВК: ${pmcTier.title.uppercase()} (УР.${pmcTier.rank})",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberBright
                )
                Text(
                    "Топ-экипировка Т4–Т5 закрыта до роста репутации корпорации. Обойти запрет можно только шпионажем и крафтом в ЦЕХ/ЛАБ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberMuted
                )
            }
        }
    }

    // Свитки заточки
    item {
        Text("══ СВИТКИ ЗАТОЧКИ (L2-СИСТЕМА) ══", style = MaterialTheme.typography.titleSmall, color = AmberBright)
    }
    item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ScrollBuyRow(
                title = "Свиток оружейника (+1)",
                desc = "Заточка оружия. До +3 безопасно, дальше риск слома! (Есть: ${base?.enchantScrollWeapon ?: 0})",
                cost = EnchantRules.SCROLL_WEAPON_COST,
                enabled = credits >= EnchantRules.SCROLL_WEAPON_COST,
                lockedText = null,
                onClick = { onBuyScroll("WEAPON") }
            )
            ScrollBuyRow(
                title = "Свиток бронника (+1)",
                desc = "Заточка брони и инструментов. (Есть: ${base?.enchantScrollArmor ?: 0})",
                cost = EnchantRules.SCROLL_ARMOR_COST,
                enabled = credits >= EnchantRules.SCROLL_ARMOR_COST,
                lockedText = null,
                onClick = { onBuyScroll("ARMOR") }
            )
            val blessedUnlocked = pmcTier.rank >= 2 || (base?.labLevel ?: 0) >= 1
            ScrollBuyRow(
                title = "Благословенный свиток",
                desc = "При провале заточки спасает вещь и сбрасывает на +0! (Есть: ${base?.blessedScrollCount ?: 0})",
                cost = EnchantRules.BLESSED_SCROLL_COST,
                enabled = blessedUnlocked && credits >= EnchantRules.BLESSED_SCROLL_COST,
                lockedText = if (!blessedUnlocked) "НУЖНА ЧВК УР.2 ИЛИ ЛАБА УР.1" else null,
                onClick = { onBuyScroll("BLESSED") }
            )
        }
    }

    EquipSlot.entries.forEach { slot ->
        item {
            Text(
                text = "══ ${slot.label} (Т1–Т5) ══",
                style = MaterialTheme.typography.titleSmall,
                color = AmberBright,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        val list = EquipmentCatalog.bySlot(slot).filter { it.cost > 0 }
        items(list, key = { "shop_${it.id}" }) { eq ->
            val rankOk = pmcTier.rank >= eq.minPmcRank
            val borderCol = when {
                !rankOk -> SignalAlert.copy(alpha = 0.7f)
                eq.tier >= 5 -> SignalAlert
                eq.envSealed -> SignalOk
                else -> MaterialTheme.colorScheme.outline
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderCol)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Т${eq.tier} ${eq.name}", style = MaterialTheme.typography.labelLarge, color = if (rankOk) AmberPrimary else AmberMuted)
                            if (eq.envSealed) TerminalBadge("ГЕРМО", SignalOk)
                            if (!rankOk) TerminalBadge("УР.${eq.minPmcRank}", SignalAlert)
                        }
                        Text(eq.description, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                        Text(
                            "ВЕС:${eq.weightKg}кг | БОНУС:+${eq.statBonus}%${if (eq.carryBonusKg > 0f) " | +${eq.carryBonusKg.toInt()}кг" else ""}${if (eq.ammoCapBonus > 0) " | +${eq.ammoCapBonus}ПАТР" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBright
                        )
                        if (!rankOk) {
                            Text("ЗАКРЫТО: требуется ранг ЧВК Ур.${eq.minPmcRank} (или крафт)", style = MaterialTheme.typography.labelSmall, color = SignalAlert)
                        }
                    }
                    Button(
                        onClick = { onBuyEquipment(eq.id) },
                        enabled = rankOk && credits >= eq.cost,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            "${EquipmentCatalog.formatCredits(eq.cost)}\nCR",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }

    item {
        Text("══ РАСХОДНИКИ И МЕДИКАМЕНТЫ ══", style = MaterialTheme.typography.titleSmall, color = AmberBright, modifier = Modifier.padding(top = 4.dp))
    }
    items(GearType.entries, key = { "shop_g_${it.name}" }) { type ->
        val qty = gearMap[type.name] ?: 0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline)
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(type.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    TerminalBadge("x$qty", if (qty > 0) SignalOk else AmberMuted)
                }
                Text(type.description, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                Text("ВЕС:${type.weightKg}кг | БОНУС:+${type.bonusPercent}%", style = MaterialTheme.typography.labelSmall, color = AmberBright)
            }
            Button(
                onClick = { onBuyGear(type) },
                enabled = credits >= type.unitCost,
                modifier = Modifier.heightIn(min = 48.dp).testTag("buy_${type.name.lowercase()}")
            ) {
                Text("+1\n${type.unitCost} CR", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ScrollBuyRow(
    title: String,
    desc: String,
    cost: Int,
    enabled: Boolean,
    lockedText: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (lockedText != null) SignalAlert else MaterialTheme.colorScheme.outline)
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = AmberBright)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
            if (lockedText != null) Text(lockedText, style = MaterialTheme.typography.labelSmall, color = SignalAlert)
        }
        Button(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("${EquipmentCatalog.formatCredits(cost)}\nCR", style = MaterialTheme.typography.labelSmall)
        }
    }
}

fun LazyListScope.labWorkshopSection(
    state: TerminalUiState,
    selectedSpyId: Long?,
    onSelectSpy: (Long) -> Unit,
    onUpgradeWorkshop: () -> Unit,
    onUpgradeLab: () -> Unit,
    onCraft: (String) -> Unit,
    onRunEspionage: (String, Long) -> Unit
) {
    val base = state.baseState
    val credits = base?.credits ?: 0
    val wsLv = base?.workshopLevel ?: 0
    val labLv = base?.labLevel ?: 0
    val scrap = base?.scrapCount ?: 0
    val alloy = base?.alloyCount ?: 0
    val cores = base?.bioCoreCount ?: 0
    val bps = base?.unlockedBlueprints().orEmpty()
    val readyOps = state.operatives.filter { it.statusName == OperativeStatus.READY.name }
    val activeSpy = readyOps.firstOrNull { it.id == selectedSpyId } ?: readyOps.firstOrNull()

    item {
        TuiFrame(title = "БАЗА: МАСТЕРСКАЯ И ЛАБОРАТОРИЯ") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "РЕСУРСЫ: ${EquipmentCatalog.formatCredits(credits)} CR | ЛОМ: $scrap | СПЛАВ: $alloy | ЯДРА: $cores",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                    color = AmberBright
                )
                // Оружейная мастерская
                val nextWs = wsLv + 1
                val (wCr, wSc, wAl) = FacilityCatalog.workshopUpgradeCost(nextWs)
                Row(
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("ОРУЖЕЙНАЯ: УР.$wsLv", style = MaterialTheme.typography.labelLarge, color = AmberPrimary)
                        Text(FacilityCatalog.workshopTitle(wsLv), style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                        if (wsLv < 3) {
                            Text("Апгрейд: ${EquipmentCatalog.formatCredits(wCr)} CR, $wSc лома, $wAl сплава (+2% заточка)", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                        }
                    }
                    if (wsLv < 3) {
                        Button(
                            onClick = onUpgradeWorkshop,
                            enabled = credits >= wCr && scrap >= wSc && alloy >= wAl,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("СТРОИТЬ\nУР.$nextWs", style = MaterialTheme.typography.labelSmall) }
                    } else TerminalBadge("МАКС", SignalOk)
                }

                // Лаборатория и шпионаж
                val nextLab = labLv + 1
                val (lCr, lSc, lAl) = FacilityCatalog.labUpgradeCost(nextLab)
                Row(
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("ЛАБОРАТОРИЯ: УР.$labLv", style = MaterialTheme.typography.labelLarge, color = AmberPrimary)
                        Text(FacilityCatalog.labTitle(labLv), style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                        if (labLv < 3) {
                            Text("Апгрейд: ${EquipmentCatalog.formatCredits(lCr)} CR, $lSc лома, $lAl сплава", style = MaterialTheme.typography.labelSmall, color = AmberBright)
                        }
                    }
                    if (labLv < 3) {
                        Button(
                            onClick = onUpgradeLab,
                            enabled = credits >= lCr && scrap >= lSc && alloy >= lAl,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("СТРОИТЬ\nУР.$nextLab", style = MaterialTheme.typography.labelSmall) }
                    } else TerminalBadge("МАКС", SignalOk)
                }
            }
        }
    }

    // Корпоративный шпионаж
    item {
        TuiFrame(title = "КОРПОРАТИВНЫЙ ШПИОНАЖ (ЧЕРТЕЖИ И ЯДРА)") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (readyOps.isEmpty()) {
                    Text("Нет свободных бойцов (статус ГОТОВ) для шпионской вылазки.", style = MaterialTheme.typography.bodySmall, color = SignalStress)
                } else {
                    Text("АГЕНТ (выберите готового бойца):", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        readyOps.take(4).forEach { op ->
                            val sel = activeSpy?.id == op.id
                            Text(
                                text = "[${op.callsign}]",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) AmberBright else AmberMuted,
                                modifier = Modifier
                                    .border(1.dp, if (sel) AmberBright else MaterialTheme.colorScheme.outline)
                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .clickable { onSelectSpy(op.id) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                EspionageCatalog.ALL.forEach { target ->
                    val unlocked = labLv >= target.minLabLv
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (unlocked) MaterialTheme.colorScheme.outline else SignalAlert.copy(alpha = 0.6f))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(target.title, style = MaterialTheme.typography.labelLarge, color = if (unlocked) AmberBright else AmberMuted)
                            Text(target.description, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
                            Text(
                                "РИСК СМЕРТИ: ${target.deathRiskPercent}% | ЦЕНА: ${EquipmentCatalog.formatCredits(target.costCredits)} CR",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) SignalStress else SignalAlert
                            )
                        }
                        Button(
                            onClick = { activeSpy?.let { onRunEspionage(target.id, it.id) } },
                            enabled = unlocked && activeSpy != null && credits >= target.costCredits,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (unlocked) "ЗАСЛАТЬ" else "ЛАБ\nУР.${target.minLabLv}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    // Крафт в мастерской
    item {
        Text("══ КРАФТ В ОРУЖЕЙНОЙ МАСТЕРСКОЙ ══", style = MaterialTheme.typography.titleSmall, color = AmberBright, modifier = Modifier.padding(top = 4.dp))
    }
    val craftable = EquipmentCatalog.ALL.filter { it.craftWorkshopLv >= 1 }
    items(craftable, key = { "craft_${it.id}" }) { eq ->
        val wsOk = wsLv >= eq.craftWorkshopLv
        val bpOk = !eq.craftNeedsBlueprint || eq.id in bps
        val resOk = credits >= eq.craftCredits && scrap >= eq.craftScrap && alloy >= eq.craftAlloy && cores >= eq.craftCores
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (wsOk && bpOk) SignalOk else MaterialTheme.colorScheme.outline)
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Т${eq.tier} ${eq.name}", style = MaterialTheme.typography.labelLarge, color = if (wsOk && bpOk) AmberBright else AmberMuted)
                    if (eq.craftNeedsBlueprint) TerminalBadge(if (bpOk) "ЧЕРТЁЖ ✓" else "НЕТ ЧЕРТЕЖА", if (bpOk) SignalOk else SignalAlert)
                }
                Text(
                    "ЦЕХ Ур.${eq.craftWorkshopLv} | ${EquipmentCatalog.formatCredits(eq.craftCredits)} CR | ${eq.craftScrap} лом | ${eq.craftAlloy} сплав${if (eq.craftCores > 0) " | ${eq.craftCores} ядр" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (resOk) AmberBright else AmberMuted
                )
            }
            Button(
                onClick = { onCraft(eq.id) },
                enabled = wsOk && bpOk && resOk,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("КРАФТ", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
