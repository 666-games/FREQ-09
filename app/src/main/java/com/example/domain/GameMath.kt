package com.example.domain

import com.example.data.db.BondEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.RelicWeaponEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.CheckBreakdown
import com.example.data.model.CheckTier
import com.example.data.model.GearType
import com.example.data.model.PmcTier
import com.example.data.model.StatType
import kotlin.math.floor
import kotlin.random.Random

/**
 * Расширенная формула проверок с учётом экипировки, перегруза, болезней,
 * романов/ревности, ПТСР и сложности заказа города-планеты.
 */
object GameMath {
    const val BASE_CHANCE = 50

    fun computeCheck(
        operative: OperativeEntity,
        statType: StatType,
        squadAliveIds: Set<Long>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        relic: RelicWeaponEntity?,
        gearUsed: GearType?,
        hasStimsInStock: Boolean,
        difficulty: Int,
        isAmbushOrTrap: Boolean = false
    ): CheckBreakdown {
        val statVal = operative.statValue(statType)
        val statTerm = (statVal - 5) * 7

        val equipTerm = operative.equipTotalBonus()
        val gearTerm = (gearUsed?.bonusPercent ?: 0) + (relic?.bonusPercent ?: 0)

        var bondTerm = 0
        val bondMultiplier = if (operative.traitId == "loyal_hound") 8 else 4
        for (bond in bonds) {
            val partnerId = when (operative.id) {
                bond.operativeAId -> bond.operativeBId
                bond.operativeBId -> bond.operativeAId
                else -> continue
            }
            if (partnerId in squadAliveIds) {
                bondTerm += bond.level * bondMultiplier
                if (bond.relationTag == "ПАРА" || bond.relationTag == "РОМАН") {
                    bondTerm += 4
                } else if (bond.relationTag == "ИЗМЕНА" || bond.relationTag == "РЕВНОСТЬ") {
                    bondTerm -= 6
                }
            }
        }

        var traitTerm = 0
        if (operative.hasTrait("cold_blood") && operative.stress >= 45) traitTerm += 10
        if (operative.hasTrait("paranoid") && isAmbushOrTrap) traitTerm += 12
        if (operative.hasTrait("sharpshooter") && statType == StatType.COMBAT) traitTerm += 8
        if (operative.hasTrait("smoker") && !hasStimsInStock) traitTerm -= 10
        if (operative.hasTrait("passionate") && operative.partnerCallsign != null) traitTerm += 6
        if (operative.hasTrait("busty_notice") && statType == StatType.RECON) traitTerm -= 4
        if (operative.hasTrait("weak_heart") && operative.fatigue >= 50) traitTerm -= 6
        if (operative.hasTrait("clumsy")) traitTerm -= 6
        if (operative.hasTrait("boozer") && (statType == StatType.COMBAT || statType == StatType.TECH)) traitTerm -= 7
        if (operative.hasTrait("arrogant") && squadAliveIds.size >= 2) traitTerm -= 6
        if (operative.hasTrait("hard_of_hearing") && (statType == StatType.RECON || isAmbushOrTrap)) traitTerm -= 8
        traitTerm -= traumas.sumOf { it.checkPenalty }

        val stressPenalty = floor(operative.stress / 15.0).toInt() * 5 +
            when {
                operative.fatigue >= 80 -> 18
                operative.fatigue >= 60 -> 10
                operative.fatigue >= 40 -> 4
                else -> 0
            }

        val hpRatio = operative.hp.toFloat() / operative.maxHp.coerceAtLeast(1)
        val injuryPenalty = when {
            hpRatio >= 0.60f -> 0
            hpRatio >= 0.30f -> 10
            else -> 22
        }

        // Реалистичный штраф за перегруз (кг > лимит)
        val overweightKg = (operative.totalCarryKg() - operative.maxCarryKg()).coerceAtLeast(0f)
        val weightPenalty = if (overweightKg > 0f) (overweightKg * 4f).toInt().coerceIn(4, 24) else 0

        val raw = BASE_CHANCE + statTerm + equipTerm + gearTerm + bondTerm + traitTerm -
            stressPenalty - injuryPenalty - weightPenalty - difficulty

        val clamped = raw.coerceIn(5, 95)

        return CheckBreakdown(
            totalChance = clamped,
            base = BASE_CHANCE,
            statTerm = statTerm,
            gearTerm = gearTerm,
            equipTerm = equipTerm,
            bondTerm = bondTerm,
            traitTerm = traitTerm,
            stressPenalty = stressPenalty,
            injuryPenalty = injuryPenalty,
            weightPenalty = weightPenalty,
            difficulty = difficulty
        )
    }

    fun rollOutcome(chancePercent: Int, random: Random = Random.Default): Pair<Int, CheckTier> {
        val roll = random.nextInt(1, 101)
        val critThreshold = floor(chancePercent * 0.20).toInt().coerceAtLeast(3)
        val tier = when {
            roll <= critThreshold -> CheckTier.CRIT_SUCCESS
            roll <= chancePercent -> CheckTier.SUCCESS
            roll <= (chancePercent + 25).coerceAtMost(99) -> CheckTier.PARTIAL_FAIL
            else -> CheckTier.CRIT_FAIL
        }
        return roll to tier
    }

    /**
     * Сарафанное радио города-планеты:
     * Базовый шанс 1% открыть редкий крупный контракт (+ бонус от репутации ЧВК).
     */
    fun rareContractChancePercent(reputation: Int): Int {
        val tier = PmcTier.forRep(reputation)
        return (1 + tier.rareBonusPercent).coerceIn(1, 12)
    }

    fun estimateBpm(operative: OperativeEntity): Int {
        if (operative.statusName == "DEAD" || operative.hp <= 0) return 0
        val hpRatio = operative.hp.toFloat() / operative.maxHp.coerceAtLeast(1)
        val base = 68
        val stressBoost = (operative.stress * 0.65f).toInt()
        val painBoost = ((1f - hpRatio) * 42f).toInt()
        val pregBoost = if (operative.isPregnant) 10 else 0
        return (base + stressBoost + painBoost + pregBoost).coerceIn(58, 182)
    }

    fun bondLevelLabel(level: Int, tag: String = ""): String {
        if (tag.isNotBlank()) return tag
        return when {
            level >= 3 -> "БРАТЬЯ ПО ОРУЖИЮ"
            level == 2 -> "БЛИЗКИЕ НАПАРНИКИ"
            level == 1 -> "ДОВЕРИЕ"
            level == 0 -> "НЕЙТРАЛЬНО"
            level == -1 -> "НАПРЯЖЕНИЕ"
            level == -2 -> "КОНФЛИКТ"
            else -> "НЕНАВИСТЬ"
        }
    }

    data class ConditionTemplate(
        val title: String,
        val kind: String,
        val description: String,
        val statPenaltyText: String,
        val checkPenalty: Int,
        val healCost: Int,
        val tickHpDamage: Int = 0,
        val contagious: Boolean = false
    )

    val PTSD_POOL = listOf(
        ConditionTemplate("Клаустрофобия", "PTSD", "Задыхается в узких коллекторах и шахтах.", "-8% к проверкам", 8, 190),
        ConditionTemplate("Дрожь рук", "PTSD", "Тремор пальцев при прицеливании и пайке реле.", "-10% к проверкам", 10, 210),
        ConditionTemplate("Бессонница", "PTSD", "Вздрагивает от белого шума рации и чужих шагов.", "-6% ко всем проверкам", 6, 150),
        ConditionTemplate("Синдром выжившего", "PTSD", "Не может простить себе гибель напарника внизу.", "-7% к проверкам", 7, 230)
    )

    val MEDICAL_POOL = listOf(
        ConditionTemplate("Сепсис / Инфекция", "INFECTION", "Загрязнение раны ржавой водой подулья. Жар и бред.", "-9% к проверкам, -4 HP/узел", 9, 240, tickHpDamage = 4),
        ConditionTemplate("Хим-ожог 2 ст.", "BURN", "Пар и щелочная пыль сожгли предплечья и шею.", "-8% к проверкам, -2 HP/узел", 8, 200, tickHpDamage = 2),
        ConditionTemplate("Обморожение", "FROSTBITE", "Отказ обогрева в крио-ветке отморозил пальцы.", "-11% к проверкам", 11, 180, tickHpDamage = 1),
        ConditionTemplate("Штамм «Серая слизь»", "VIRUS", "Заразный вирус из био-отстойника! Риск для всего отряда.", "-10% к проверкам, -3 HP/узел [ЗАРАЗЕН]", 10, 310, tickHpDamage = 3, contagious = true),
        ConditionTemplate("Рад-отравление", "RAD", "Тошнота и кровотечение дёсен от фонящего ядра.", "-12% к проверкам, -4 HP/узел", 12, 340, tickHpDamage = 4)
    )
}
