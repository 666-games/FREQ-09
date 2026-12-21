package com.example.domain

import com.example.data.db.BondEntity
import com.example.data.db.GearItemEntity
import com.example.data.db.MissionNodeEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.RelicWeaponEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.GearType
import com.example.data.model.NodeType
import com.example.data.model.OperativeRole
import com.example.data.model.StatType
import com.example.data.model.TacticalChoice
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

data class GeneratedEvent(
    val title: String,
    val description: String,
    val choices: List<TacticalChoice>,
    val isAmbushOrTrap: Boolean
)

data class RadioReplyLine(
    val callsign: String,
    val text: String
)

data class AiOrderOutcome(
    val replies: List<RadioReplyLine>,
    val outcomeSummary: String,
    val hpDeltaEach: Int,
    val stressDeltaEach: Int,
    val ammoDelta: Int,
    val armorDelta: Int,
    val bondDelta: Int,
    val creditsDelta: Int,
    val advanceNode: Boolean,
    val triggerTraumaTitle: String?,
    val sourceIsAi: Boolean,
    val isAbsurdReaction: Boolean = false
)

object LocalRadioEngine {

    private data class EventBlueprint(
        val title: String,
        val desc: String,
        val isAmbush: Boolean,
        val nodeTypes: Set<NodeType>,
        val opt1: Triple<String, StatType, Int>,
        val opt1Gear: GearType?,
        val opt2: Triple<String, StatType, Int>,
        val opt2Ammo: Int,
        val opt3: Triple<String, StatType, Int>,
        val opt3Stress: Int
    )

    private val BLUEPRINTS = listOf(
        EventBlueprint(
            title = "ЗАКЛИНИВШИЙ ШЛЮЗ",
            desc = "Гермодверь подулья не реагирует на ключ. На щитке искрит обгоревший силовой контур, из-за переборки тянет гарью и гнилой водой.",
            isAmbush = false,
            nodeTypes = setOf(NodeType.AIRLOCK, NodeType.TUNNEL),
            opt1 = Triple("Взломать щиток", StatType.TECH, 4),
            opt1Gear = GearType.DECRYPTOR,
            opt2 = Triple("Срезать засов / силой", StatType.COMBAT, 10),
            opt2Ammo = 3,
            opt3 = Triple("Обход по вентиляции", StatType.RECON, 6),
            opt3Stress = 10
        ),
        EventBlueprint(
            title = "СКРЕЖЕТ В ПЕРЕКРЫТИЯХ",
            desc = "Над головой сотни ярусов ржавого металла. Что-то тяжёлое скользит в темноте параллельно отряду.",
            isAmbush = true,
            nodeTypes = setOf(NodeType.HAZARD, NodeType.TUNNEL),
            opt1 = Triple("Осветить ракетой", StatType.RECON, 2),
            opt1Gear = GearType.FLARE,
            opt2 = Triple("Встретить очередями", StatType.COMBAT, 12),
            opt2Ammo = 4,
            opt3 = Triple("Замереть без света", StatType.WILL, 8),
            opt3Stress = 12
        ),
        EventBlueprint(
            title = "АВАРИЙНЫЙ МАЯК ПОГИБШЕГО",
            desc = "В углу отсека мигает янтарный огонёк транспондера. Рядом разбросаны гильзы и чехол с личным клеймом вашей ЧВК.",
            isAmbush = false,
            nodeTypes = setOf(NodeType.BEACON),
            opt1 = Triple("Аккуратно снять реликвию", StatType.RECON, 0),
            opt1Gear = null,
            opt2 = Triple("Быстро забрать и уйти", StatType.WILL, 6),
            opt2Ammo = 0,
            opt3 = Triple("Осмотреть тело на вирус", StatType.MED, 4),
            opt3Stress = 8
        ),
        EventBlueprint(
            title = "БИО-УТЕЧКА И ПАР",
            desc = "Прорвало магистраль стоков нижнего яруса. Едкая взвесь и обжигающий пар — без гермозащиты грозит ожог или инфекция.",
            isAmbush = true,
            nodeTypes = setOf(NodeType.ANOMALY, NodeType.HAZARD),
            opt1 = Triple("Вакцина и проход", StatType.MED, 6),
            opt1Gear = GearType.ANTIBIOTIC,
            opt2 = Triple("Заварить течь", StatType.TECH, 8),
            opt2Ammo = 0,
            opt3 = Triple("Прорыв бегом сквозь пар", StatType.WILL, 12),
            opt3Stress = 10
        ),
        EventBlueprint(
            title = "ЗАБЛОКИРОВАННЫЙ СЕЙФ ЦЕЛИ",
            desc = "Нужные данные и топливные ячейки заперты за тяжёлой переборкой. Соседние банды уже слышат наш шум.",
            isAmbush = false,
            nodeTypes = setOf(NodeType.TARGET),
            opt1 = Triple("Считать данные / взлом", StatType.TECH, 8),
            opt1Gear = GearType.DECRYPTOR,
            opt2 = Triple("Вынести силой", StatType.COMBAT, 10),
            opt2Ammo = 2,
            opt3 = Triple("Осторожно взять часть", StatType.WILL, 2),
            opt3Stress = 0
        ),
        EventBlueprint(
            title = "ОБВАЛ НА ТОЧКЕ ЭВАКУАЦИИ",
            desc = "До лифта верхних ярусов сорок метров, но потолочная балка рухнула. Вентиляция воет, кислород падает.",
            isAmbush = false,
            nodeTypes = setOf(NodeType.EVAC),
            opt1 = Triple("Укрепить упор ремкомплектом", StatType.TECH, 4),
            opt1Gear = GearType.REPAIR_KIT,
            opt2 = Triple("Прикрыть отход огнём", StatType.COMBAT, 8),
            opt2Ammo = 3,
            opt3 = Triple("Вытащить раненых", StatType.MED, 4),
            opt3Stress = 8
        )
    )

    fun generateEvent(
        node: MissionNodeEntity,
        difficultyBase: Int,
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        relics: Map<Long, RelicWeaponEntity>,
        gear: List<GearItemEntity>,
        random: Random = Random.Default
    ): GeneratedEvent {
        val matching = BLUEPRINTS.filter { node.nodeTypeName in it.nodeTypes.map(Enum<*>::name) }
        val bp = if (node.hasBeacon) {
            BLUEPRINTS.first { NodeType.BEACON in it.nodeTypes }
        } else {
            (matching.ifEmpty { BLUEPRINTS }).random(random)
        }

        val aliveIds = aliveSquad.map { it.id }.toSet()
        val hasStims = (gear.firstOrNull { it.gearTypeName == GearType.STIMPACK.name }?.quantity ?: 0) > 0
        val gearMap = gear.associate { it.gearTypeName to it.quantity }

        fun pickBest(stat: StatType): OperativeEntity =
            aliveSquad.maxByOrNull { it.statValue(stat) * 10 - it.stress + it.equipTotalBonus() } ?: aliveSquad.first()

        fun buildChoice(
            id: String,
            spec: Triple<String, StatType, Int>,
            gearType: GearType?,
            ammoCost: Int,
            stressCost: Int
        ): TacticalChoice {
            val op = pickBest(spec.second)
            val useGear = gearType?.takeIf { (gearMap[it.name] ?: 0) > 0 }
            val breakdown = GameMath.computeCheck(
                operative = op,
                statType = spec.second,
                squadAliveIds = aliveIds,
                bonds = bonds,
                traumas = traumas.filter { it.operativeId == op.id },
                relic = op.equippedRelicId?.let { relics[it] },
                gearUsed = useGear,
                hasStimsInStock = hasStims,
                difficulty = spec.third + difficultyBase,
                isAmbushOrTrap = bp.isAmbush
            )
            val gearSuffix = when {
                useGear != null -> " [${useGear.label}]"
                ammoCost > 0 -> " [АММО-$ammoCost]"
                stressCost > 0 -> " [СТР+$stressCost]"
                else -> ""
            }
            return TacticalChoice(
                id = id,
                label = "${spec.first}$gearSuffix",
                description = "${op.callsign} (${spec.second.short}:${op.statValue(spec.second)})",
                statType = spec.second,
                operativeId = op.id,
                operativeCallsign = op.callsign,
                difficulty = spec.third + difficultyBase,
                gearType = useGear,
                ammoCost = ammoCost,
                stressCostOnSuccess = stressCost,
                chancePercent = breakdown.totalChance,
                breakdownText = breakdown.toCompactFormula()
            )
        }

        return GeneratedEvent(
            title = bp.title,
            description = bp.desc,
            choices = listOf(
                buildChoice("opt1", bp.opt1, bp.opt1Gear, 0, 0),
                buildChoice("opt2", bp.opt2, null, bp.opt2Ammo, 0),
                buildChoice("opt3", bp.opt3, null, 0, bp.opt3Stress)
            ),
            isAmbushOrTrap = bp.isAmbush
        )
    }

    fun generateLocalBanter(
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        nodeLabel: String,
        random: Random = Random.Default
    ): List<RadioReplyLine> {
        if (aliveSquad.isEmpty()) return emptyList()
        val speaker = aliveSquad.random(random)
        val other = aliveSquad.filter { it.id != speaker.id }.randomOrNull(random)
        val bondLevel = if (other != null) {
            bonds.firstOrNull {
                (it.operativeAId == speaker.id && it.operativeBId == other.id) ||
                    (it.operativeBId == speaker.id && it.operativeAId == other.id)
            }?.level ?: 0
        } else 0

        val soloLines = listOf(
            "Проходим «$nodeLabel». Сотни миллиардов людей наверху, а тут даже неба никто не видел.",
            "Если не закрою долг до конца месяца — меня выкинут в шлаковый сброс.",
            when (speaker.traitId) {
                "smoker" -> "Дай мне пять минут тишины и нормальный фильтр — руки трясутся."
                "debtor" -> "Главное не сдохнуть до расчёта. Надо набить рюкзак до отказа."
                "paranoid" -> "Слушайте, у меня ощущение, что конкуренты сидят прямо у нас на хвосте."
                "passionate" -> "Как вы тут вообще выживаете без тепла? Если вернёмся — закроемся в каюте до утра."
                "cold_blood" -> "Пульс в норме. Идём дальше, личные дела после эвакуации."
                else -> "Держу дистанцию. Если кто-то попадёт под удар — прикрою."
            }
        )
        if (other == null) return listOf(RadioReplyLine(speaker.callsign, soloLines.random(random)))
        return when {
            speaker.partnerCallsign == other.callsign -> listOf(
                RadioReplyLine(speaker.callsign, "Не отходи далеко, ${other.callsign}. Мне не хочется возвращаться одному."),
                RadioReplyLine(other.callsign, "Я рядом. Выберемся — и ну её, эту ЧВК, к чёрту.")
            )
            bondLevel <= -1 -> listOf(
                RadioReplyLine(speaker.callsign, "${other.callsign}, следи за языком и не лезь куда не просят."),
                RadioReplyLine(other.callsign, "Попробуй сам хоть раз не облажаться.")
            )
            else -> listOf(
                RadioReplyLine(speaker.callsign, soloLines.random(random)),
                RadioReplyLine(other.callsign, "Слышу тебя. Идём через «$nodeLabel», держим вес и патроны.")
            )
        }
    }

    fun generateLocalReport(
        aliveSquad: List<OperativeEntity>,
        nodeLabel: String,
        objective: String,
        pendingTitle: String?
    ): List<RadioReplyLine> {
        if (aliveSquad.isEmpty()) return listOf(RadioReplyLine("СИСТ", "БИОСИГНАЛ ОТСУТСТВУЕТ."))
        val lead = aliveSquad.first()
        val avgStress = aliveSquad.map { it.stress }.average().toInt()
        val minHp = aliveSquad.minOf { it.hp }
        val totalAmmo = aliveSquad.sumOf { it.ammo }
        val taskWord = if (pendingTitle != null) "Стоим на «$pendingTitle»." else "Идём через «$nodeLabel»."
        val lines = mutableListOf(
            RadioReplyLine(
                lead.callsign,
                "Принял, штаб. Цель: $objective $taskWord Мин.HP $minHp%, стресс~$avgStress%, патроны $totalAmmo."
            )
        )
        aliveSquad.getOrNull(1)?.let { second ->
            val role = OperativeRole.fromCode(second.roleName)
            val note = when {
                second.isPregnant -> "Меня мутит, пульс скачет... береги нас."
                second.isOverweight() -> "Рюкзак плечи рвёт, перегруз!"
                second.stress >= 65 -> "Люди на нервах, лучше не тянуть."
                else -> "${role.title} в строю, частота держится."
            }
            lines.add(RadioReplyLine(second.callsign, note))
        }
        return lines
    }

    fun processLocalCustomOrder(
        orderText: String,
        aliveSquad: List<OperativeEntity>,
        hasPendingEvent: Boolean
    ): AiOrderOutcome {
        val lead = aliveSquad.firstOrNull()
        val second = aliveSquad.getOrNull(1)
        val lower = orderText.lowercase()
        val isAbsurd = listOf("петь", "танц", "колыбель", "анекдот", "прыг", "брось", "спать", "обним", "секс", "поцел", "разден", "чай", "пицц").any { it in lower }
        val isQuiet = listOf("тихо", "спряч", "замр", "выключ", "жд", "слуш", "стоп").any { it in lower }
        val isAggressive = listOf("огонь", "стрел", "бей", "штурм", "ломай", "прорыв", "гранат").any { it in lower }
        val isSupport = listOf("отдох", "привал", "кури", "подыш", "успок", "аптеч", "почин").any { it in lower }

        return when {
            isAbsurd -> AiOrderOutcome(
                replies = listOfNotNull(
                    lead?.let { RadioReplyLine(it.callsign, "...Штаб, у вас там воздух не кончился? Ну раз такой приказ — ладно, попробуем.") },
                    second?.let { RadioReplyLine(it.callsign, "Психика подулья и так трещит, а тут ещё и это. Зато чуть отпустило!") }
                ),
                outcomeSummary = "Офлайн-разбор: отряд выполнил нестандартный приказ (стресс -7, связь +1).",
                hpDeltaEach = 0, stressDeltaEach = -7, ammoDelta = 0, armorDelta = 0, bondDelta = 1,
                creditsDelta = 0, advanceNode = false, triggerTraumaTitle = null, sourceIsAi = false, isAbsurdReaction = true
            )
            isAggressive -> AiOrderOutcome(
                replies = listOfNotNull(
                    lead?.let { RadioReplyLine(it.callsign, "Принял! Идём жёстко!") },
                    second?.let { RadioReplyLine(it.callsign, "Стволы горячие, держу сектор!") }
                ),
                outcomeSummary = "Офлайн-разбор: силовой прорыв (-3 патрона, -6% брони, +8 стресса).",
                hpDeltaEach = -4, stressDeltaEach = 8, ammoDelta = -3, armorDelta = -6, bondDelta = 0,
                creditsDelta = 40, advanceNode = hasPendingEvent, triggerTraumaTitle = null, sourceIsAi = false
            )
            isQuiet -> AiOrderOutcome(
                replies = listOfNotNull(lead?.let { RadioReplyLine(it.callsign, "Гасим фонари. Тишина в эфире...") }),
                outcomeSummary = "Офлайн-разбор: скрытное ожидание (-4 стресса).",
                hpDeltaEach = 0, stressDeltaEach = -4, ammoDelta = 0, armorDelta = 0, bondDelta = 0,
                creditsDelta = 0, advanceNode = false, triggerTraumaTitle = null, sourceIsAi = false
            )
            isSupport -> AiOrderOutcome(
                replies = listOfNotNull(
                    lead?.let { RadioReplyLine(it.callsign, "Переводим дух, проверяем швы и раны.") },
                    second?.let { RadioReplyLine(it.callsign, "Спасибо, диспетчер.") }
                ),
                outcomeSummary = "Офлайн-разбор: передышка (+4 HP, -10 стресса, связь +1).",
                hpDeltaEach = 4, stressDeltaEach = -10, ammoDelta = 0, armorDelta = 2, bondDelta = 1,
                creditsDelta = 0, advanceNode = false, triggerTraumaTitle = null, sourceIsAi = false
            )
            else -> AiOrderOutcome(
                replies = listOfNotNull(lead?.let { RadioReplyLine(it.callsign, "Приказ «${orderText.take(42)}» принят.") }),
                outcomeSummary = "Офлайн-разбор: команда передана (AI недоступен — применён локальный протокол).",
                hpDeltaEach = 0, stressDeltaEach = 2, ammoDelta = 0, armorDelta = 0, bondDelta = 0,
                creditsDelta = 0, advanceNode = hasPendingEvent, triggerTraumaTitle = null, sourceIsAi = false
            )
        }
    }

    fun serializeChoices(choices: List<TacticalChoice>): String {
        val arr = JSONArray()
        for (c in choices) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("label", c.label)
                put("description", c.description)
                put("statType", c.statType.name)
                put("operativeId", c.operativeId)
                put("operativeCallsign", c.operativeCallsign)
                put("difficulty", c.difficulty)
                put("gearType", c.gearType?.name ?: "")
                put("ammoCost", c.ammoCost)
                put("stressCostOnSuccess", c.stressCostOnSuccess)
                put("chancePercent", c.chancePercent)
                put("breakdownText", c.breakdownText)
            })
        }
        return arr.toString()
    }

    fun deserializeChoices(json: String?): List<TacticalChoice> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val gearStr = obj.optString("gearType", "")
                TacticalChoice(
                    id = obj.getString("id"),
                    label = obj.getString("label"),
                    description = obj.getString("description"),
                    statType = StatType.valueOf(obj.getString("statType")),
                    operativeId = obj.getLong("operativeId"),
                    operativeCallsign = obj.getString("operativeCallsign"),
                    difficulty = obj.getInt("difficulty"),
                    gearType = gearStr.takeIf { it.isNotBlank() }?.let { GearType.valueOf(it) },
                    ammoCost = obj.optInt("ammoCost", 0),
                    stressCostOnSuccess = obj.optInt("stressCostOnSuccess", 0),
                    chancePercent = obj.optInt("chancePercent", 50),
                    breakdownText = obj.optString("breakdownText", "")
                )
            }
        }.getOrDefault(emptyList())
    }
}
