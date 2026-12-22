package com.example.domain

import com.example.data.db.BaseStateEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.SquadEntity
import kotlin.random.Random

data class FactionDef(
    val id: String,
    val title: String,
    val sectorNote: String,
    val defaultRep: Int
)

object FactionCatalog {
    val ALL: List<FactionDef> = listOf(
        FactionDef("syndicate", "Синдикат «Труба»", "Коллекторы и чёрный рынок (Т1–Т2).", 8),
        FactionDef("heat_bureau", "Бюро теплосетей Яр.-12", "Контуры охлаждения и био-отстойники.", 4),
        FactionDef("rust_fang", "Банда «Ржавый Клык»", "Конкуренты подулья, налёты и саботаж.", -22),
        FactionDef("vector_corp", "Корпорация «Вектор»", "Тяжёлое вооружение, данные и чертежи Т3–Т4.", -5),
        FactionDef("spire_council", "Совет верхнего шпиля", "Элитные контракты и экзоскелеты Т5.", 0)
    )

    fun byId(id: String): FactionDef = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun factionForContract(contractId: String): String = when (contractId) {
        "vent_b4", "dock_k2" -> "syndicate"
        "reactor_s7", "bio_sump" -> "heat_bureau"
        "corp_vault" -> "vector_corp"
        "spire_purge" -> "spire_council"
        else -> "syndicate"
    }

    fun factionForEspionage(targetFaction: String): String = when {
        targetFaction.contains("Шпиль", ignoreCase = true) -> "spire_council"
        targetFaction.contains("Клык", ignoreCase = true) -> "rust_fang"
        targetFaction.contains("Труба", ignoreCase = true) -> "syndicate"
        else -> "vector_corp"
    }

    fun standingLabel(rep: Int): String = when {
        rep <= -45 -> "ВРАГИ"
        rep <= -15 -> "НЕДРУГИ"
        rep < 25 -> "НЕЙТРАЛ"
        rep < 60 -> "СВОИ"
        else -> "СОЮЗНИКИ"
    }

    /**
     * Множитель цен в магазине для снаряжения соответствующего тира.
     */
    fun shopPriceMultiplier(tier: Int, repForFaction: (String) -> Int): Float {
        val fId = when {
            tier <= 2 -> "syndicate"
            tier <= 4 -> "vector_corp"
            else -> "spire_council"
        }
        val rep = repForFaction(fId)
        return when {
            rep <= -45 -> 1.25f
            rep <= -15 -> 1.12f
            rep >= 60 -> 0.88f
            rep >= 25 -> 0.94f
            else -> 1.0f
        }
    }
}

data class UpkeepBreakdown(
    val bunksAndPower: Int,
    val rationsAndFilters: Int,
    val salaries: Int,
    val facilityUpkeep: Int
) {
    val total: Int get() = bunksAndPower + rationsAndFilters + salaries + facilityUpkeep
}

object UpkeepCalculator {
    const val CYCLE_INTERVAL_MS: Long = 20 * 60 * 1000L // каждые 20 минут реального времени

    fun calculate(base: BaseStateEntity, livingCount: Int, squadCount: Int): UpkeepBreakdown {
        val bunksAndPower = 28 + squadCount * 18
        val rationsAndFilters = livingCount * 14
        val salaries = livingCount * 22
        val facilityUpkeep = base.workshopLevel * 35 + base.labLevel * 45
        return UpkeepBreakdown(bunksAndPower, rationsAndFilters, salaries, facilityUpkeep)
    }
}

data class AwayRecapReport(
    val awayMinutes: Int,
    val wokeUpCallsigns: List<String>,
    val upkeepPaid: Int,
    val unpaidCycles: Int,
    val headlines: List<String>
)

data class GeneratedBarracksEvent(
    val title: String,
    val description: String,
    val severity: String, // INFO, ROMANCE, WARN, ALERT
    val hpDeltaMap: Map<Long, Int> = emptyMap(),
    val stressDeltaMap: Map<Long, Int> = emptyMap(),
    val chronicleEntries: List<Pair<Long, String>> = emptyList(),
    val affairPair: Pair<Long, Long>? = null,
    val creditsDelta: Int = 0
)

object BarracksGenerator {
    fun generate(
        living: List<OperativeEntity>,
        squads: List<SquadEntity>,
        unpaidCycles: Int
    ): GeneratedBarracksEvent? {
        if (living.isEmpty()) return null
        val squadName = { id: Long? -> squads.firstOrNull { it.id == id }?.name ?: "Резерв" }

        // Невыплата жалования / аренды провоцирует бунт, пьянку или драки!
        if (unpaidCycles > 0 && Random.nextInt(100) < 62) {
            val a = living.random()
            val penaltyStress = 10 + unpaidCycles * 5
            return GeneratedBarracksEvent(
                title = if (unpaidCycles >= 2) "ЗАБАСТОВКА В КАЗАРМЕ" else "РОПОТ ИЗ-ЗА ДОЛГОВ",
                description = "${a.callsign} (${squadName(a.squadId)}) громко требует жалование и нормальный паёк. Фильтры воздуха гудят на износ.",
                severity = if (unpaidCycles >= 2) "ALERT" else "WARN",
                stressDeltaMap = mapOf(a.id to penaltyStress),
                chronicleEntries = listOf(a.id to "Устроил скандал в казарме из-за задержки жалования.")
            )
        }

        val pick = Random.nextInt(100)
        return when {
            // Кросс-отрядный роман / измена в казарме!
            living.size >= 2 && pick < 26 -> {
                val a = living.random()
                val others = living.filter { it.id != a.id }
                val b = others.firstOrNull { it.squadId != a.squadId } ?: others.random()
                val crossSquad = a.squadId != b.squadId
                val isCheating = a.partnerCallsign != null && a.partnerCallsign != b.callsign
                val title = when {
                    isCheating -> "ТАЙНАЯ ИЗМЕНА В КАЗАРМЕ"
                    crossSquad -> "РОМАН МЕЖДУ ОТРЯДАМИ"
                    else -> "БЛИЗОСТЬ НА ДЕЖУРСТВЕ"
                }
                val desc = if (isCheating) {
                    "Дежурный заметил, как ${a.callsign} и ${b.callsign} (${squadName(b.squadId)}) выскользнули из сушилки под утро. Опасные слухи уже ползут к ${a.partnerCallsign}."
                } else {
                    "${a.callsign} (${squadName(a.squadId)}) и ${b.callsign} (${squadName(b.squadId)}) провели ночь вдвоём в пустом медблоке. К утру весь ярус тихо ухмылялся."
                }
                GeneratedBarracksEvent(
                    title = title,
                    description = desc,
                    severity = "ROMANCE",
                    stressDeltaMap = mapOf(a.id to -8, b.id to -8),
                    chronicleEntries = listOf(
                        a.id to if (isCheating) "Тайная ночь в казарме с ${b.callsign} (измена)." else "Сблизился в казарме с ${b.callsign}.",
                        b.id to "Провёл ночь в казарме с ${a.callsign}."
                    ),
                    affairPair = if (isCheating) a.id to b.id else null
                )
            }
            // Пьяная драка в казарме
            living.size >= 2 && pick < 48 -> {
                val a = living.firstOrNull { it.hasTrait("boozer") || it.hasTrait("arrogant") } ?: living.random()
                val b = living.filter { it.id != a.id }.random()
                GeneratedBarracksEvent(
                    title = "ДРАКА ЗА КОЙКУ И СПИРТ",
                    description = "${a.callsign} и ${b.callsign} подрались из-за последней банки синтетического кофе и одеяла. Обоим досталось по рёбрам.",
                    severity = "WARN",
                    hpDeltaMap = mapOf(a.id to -8, b.id to -6),
                    stressDeltaMap = mapOf(a.id to 8, b.id to 8),
                    chronicleEntries = listOf(
                        a.id to "Подрался в казарме с ${b.callsign} из-за пайка.",
                        b.id to "Схлестнулся с ${a.callsign} в курилке казармы."
                    )
                )
            }
            // Сплетни про кличку/позывной
            pick < 70 -> {
                val a = living.random()
                val others = living.filter { it.id != a.id }
                val gossip = if (others.isNotEmpty()) others.random().callsign else "новобранцы"
                GeneratedBarracksEvent(
                    title = "СПЛЕТНИ ПРО ПОЗЫВНОЙ «${a.callsign}»",
                    description = "В столовой $gossip снова травил байку: «${a.callsignOrigin}». Половина яруса хохотала до слёз.",
                    severity = "INFO",
                    stressDeltaMap = mapOf(a.id to 4),
                    chronicleEntries = listOf(a.id to "В казарме снова обсуждали происхождение позывного «${a.callsign}».")
                )
            }
            // Проблемы со светом, фильтрами или крысами
            pick < 86 -> {
                val a = living.random()
                GeneratedBarracksEvent(
                    title = "АВАРИЙНЫЙ РЕМОНТ ВЕНТИЛЯЦИИ",
                    description = "Ночью забился угольный фильтр. ${a.callsign} выгребал сажу и крысиные гнёзда — пришлось докупить расходники (-25 CR).",
                    severity = "WARN",
                    stressDeltaMap = mapOf(a.id to 5),
                    creditsDelta = -25,
                    chronicleEntries = listOf(a.id to "Разгребал засор фильтра в казарме вместо сна.")
                )
            }
            // Тёплый момент у печки
            else -> {
                val a = living.random()
                GeneratedBarracksEvent(
                    title = "ТИХАЯ НОЧЬ НА БАЗЕ",
                    description = "${a.callsign} нашёл рабочий фильтр для чая и устроил тихие посиделки. Бойцы реально выспались.",
                    severity = "INFO",
                    stressDeltaMap = mapOf(a.id to -10),
                    chronicleEntries = listOf(a.id to "Устроил редкий спокойный вечер для товарищей в казарме.")
                )
            }
        }
    }
}
