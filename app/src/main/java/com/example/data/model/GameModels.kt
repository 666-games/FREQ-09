package com.example.data.model

enum class OperativeRole(
    val code: String,
    val title: String,
    val description: String,
    val primaryStat: StatType
) {
    ASSAULT("ШТР", "Штурмовик", "Прикрывает отход, снижает потери в засадах, несёт больше патронов и тяжёлой брони.", StatType.COMBAT),
    ENGINEER("ИНЖ", "Инженер", "Взломы шлюзов, полевой ремонт брони, экономия ремкомплектов.", StatType.TECH),
    MEDIC("МЕД", "Медик", "Лечит ожоги, инфекции и вирусы, принимает роды в походе, снимает стресс.", StatType.MED),
    SCOUT("РАЗ", "Разведчик", "Обнаруживает засады, находит обходы и тайники, выносит лут с тел.", StatType.RECON),
    COMMS("ПОЛ", "Психолог-связист", "Гасит панику, ревность и конфликты, удерживает чистый сигнал рации.", StatType.WILL);

    companion object {
        fun fromCode(name: String): OperativeRole =
            entries.firstOrNull { it.name == name || it.code == name } ?: ASSAULT
    }
}

enum class StatType(val short: String, val full: String) {
    COMBAT("БОЙ", "Бой"),
    TECH("ТЕХ", "Техника"),
    MED("МЕД", "Медицина"),
    RECON("ИНТ", "Разведка"),
    WILL("ВОЛ", "Воля")
}

enum class OperativeStatus(val label: String) {
    READY("ГОТОВ"),
    DEPLOYED("НА ВЫЛАЗКЕ"),
    RESTING("ОТДЫХ / СОН"),
    MEDBAY("МЕДОТСЕК"),
    PSYCH("ПСИХОБЛОК"),
    QUARANTINE("КАРАНТИН"),
    DEAD("ПОГИБ")
}

enum class RecruitTier(val label: String, val cost: Int, val subtitle: String) {
    UNDERHIVE("ДНО УЛЬЯ", 95, "Обездоленные с нижних ярусов: дёшево, в тряпках, с долгами и риском болезней."),
    SECTOR("СЕКТОР-ВЕТЕРАН", 290, "Наёмник со средних ярусов: проверенное здоровье и базовые навыки."),
    SYNDICATE("КОНТРАКТНИК", 580, "Бывший оперативник корпорации: высокие статы и чистая медкарта.")
}

enum class PmcTier(
    val rank: Int,
    val title: String,
    val minRep: Int,
    val rareBonusPercent: Int,
    val maxActiveSquads: Int,
    val maxRosterCap: Int
) {
    CELLAR(1, "Подвальная бригада", 0, 0, maxActiveSquads = 1, maxRosterCap = 8),
    GANG(2, "Артель подулья", 15, 1, maxActiveSquads = 1, maxRosterCap = 12),
    PMC(3, "Секторальное ЧВК", 45, 2, maxActiveSquads = 2, maxRosterCap = 16),
    CONTRACTOR(4, "Подрядчик корпораций", 100, 4, maxActiveSquads = 2, maxRosterCap = 20),
    SPIRE_ELITE(5, "Элита верхних шпилей", 200, 6, maxActiveSquads = 3, maxRosterCap = 24);

    companion object {
        fun forRep(rep: Int): PmcTier = entries.lastOrNull { rep >= it.minRep } ?: CELLAR
    }
}

enum class ContractTier(val code: String, val label: String) {
    STREET("УЛ", "Уличный"),
    SECTOR("СК", "Секторальный"),
    CORPORATE("КП", "Корпоративный [РЕДКИЙ]"),
    ELITE("ЭЛ", "Шпилевой [ЛЕГЕНД.]")
}

enum class EquipSlot(val label: String) {
    ARMOR("БРОНЯ"),
    WEAPON("ОРУЖИЕ"),
    TOOL("ИНСТРУМЕНТ")
}

data class EquipmentDef(
    val id: String,
    val name: String,
    val slot: EquipSlot,
    val tier: Int,
    val weightKg: Float,
    val cost: Int,
    val minPmcRank: Int = 1,
    val statBonus: Int,
    val armorProtection: Int = 0,
    val envSealed: Boolean = false,
    val carryBonusKg: Float = 0f,
    val ammoCapBonus: Int = 0,
    val craftWorkshopLv: Int = 1,
    val craftNeedsBlueprint: Boolean = false,
    val craftCredits: Int = 0,
    val craftScrap: Int = 0,
    val craftAlloy: Int = 0,
    val craftCores: Int = 0,
    val description: String
)

object EquipmentCatalog {
    val ALL: List<EquipmentDef> = listOf(
        // БРОНЯ: от тряпок до экзоскелета (Т5 — легенда корпоративного уровня на годы игры!)
        EquipmentDef(
            id = "armor_rags", name = "Грязные тряпки", slot = EquipSlot.ARMOR, tier = 1,
            weightKg = 1.2f, cost = 0, minPmcRank = 1, statBonus = 0, armorProtection = 10,
            craftWorkshopLv = 0, craftCredits = 0,
            description = "Обрывки ткани с нижних ярусов. Защиты почти нет."
        ),
        EquipmentDef(
            id = "armor_overalls", name = "Промасленная спецовка", slot = EquipSlot.ARMOR, tier = 1,
            weightKg = 2.8f, cost = 240, minPmcRank = 1, statBonus = 4, armorProtection = 28,
            craftWorkshopLv = 1, craftCredits = 65, craftScrap = 5,
            description = "Тяжёлый брезент шахтёров. Спасает от мелких брызг и ожогов."
        ),
        EquipmentDef(
            id = "armor_kevlar", name = "Кевлар подулья", slot = EquipSlot.ARMOR, tier = 2,
            weightKg = 5.4f, cost = 1_450, minPmcRank = 2, statBonus = 9, armorProtection = 55,
            craftWorkshopLv = 1, craftCredits = 380, craftScrap = 14, craftAlloy = 3,
            description = "Латаный бронежилет с пластинами от старых баррикад."
        ),
        EquipmentDef(
            id = "armor_envsuit", name = "Гермоскафандр С-4", slot = EquipSlot.ARMOR, tier = 3,
            weightKg = 9.5f, cost = 11_800, minPmcRank = 3, statBonus = 15, armorProtection = 78,
            envSealed = true, ammoCapBonus = 2,
            craftWorkshopLv = 2, craftNeedsBlueprint = true, craftCredits = 2_900, craftScrap = 32, craftAlloy = 12, craftCores = 2,
            description = "Фильтр воздуха, защита от вирусов, холода и токсинов."
        ),
        EquipmentDef(
            id = "armor_exo", name = "Экзоскелет «Эдем-7»", slot = EquipSlot.ARMOR, tier = 5,
            weightKg = 16.0f, cost = 420_000, minPmcRank = 5, statBonus = 28, armorProtection = 98,
            envSealed = true, carryBonusKg = 16f, ammoCapBonus = 8,
            craftWorkshopLv = 3, craftNeedsBlueprint = true, craftCredits = 68_000, craftScrap = 120, craftAlloy = 65, craftCores = 18,
            description = "Личная замкнутая экосистема и сервоприводы шпиля. Легенда, на которую копят годами."
        ),

        // ОРУЖИЕ
        EquipmentDef(
            id = "wpn_pipe", name = "Ржавый обрез", slot = EquipSlot.WEAPON, tier = 1,
            weightKg = 2.2f, cost = 0, minPmcRank = 1, statBonus = 0,
            craftWorkshopLv = 0,
            description = "Стреляет через раз, но в подворотне внушает уважение."
        ),
        EquipmentDef(
            id = "wpn_smg", name = "ПП «Скрип-9»", slot = EquipSlot.WEAPON, tier = 2,
            weightKg = 3.1f, cost = 780, minPmcRank = 1, statBonus = 7, ammoCapBonus = 4,
            craftWorkshopLv = 1, craftCredits = 240, craftScrap = 9, craftAlloy = 2,
            description = "Штампованный пистолет-пулемёт с нижних заводов."
        ),
        EquipmentDef(
            id = "wpn_carbine", name = "Карабин АКМ-И", slot = EquipSlot.WEAPON, tier = 3,
            weightKg = 4.3f, cost = 8_900, minPmcRank = 3, statBonus = 13, ammoCapBonus = 6,
            craftWorkshopLv = 2, craftNeedsBlueprint = true, craftCredits = 2_200, craftScrap = 26, craftAlloy = 10, craftCores = 1,
            description = "Надёжная индустриальная машина для зачистки коридоров."
        ),
        EquipmentDef(
            id = "wpn_shotgun", name = "Шотган «Клин»", slot = EquipSlot.WEAPON, tier = 4,
            weightKg = 5.8f, cost = 54_000, minPmcRank = 4, statBonus = 19, ammoCapBonus = 3,
            craftWorkshopLv = 3, craftNeedsBlueprint = true, craftCredits = 14_000, craftScrap = 55, craftAlloy = 26, craftCores = 6,
            description = "Рвёт корпоративную броню в упор. Только по допуску Ур.4 или по краденному чертежу."
        ),
        EquipmentDef(
            id = "wpn_plasma", name = "Импульсник «Гелиос»", slot = EquipSlot.WEAPON, tier = 5,
            weightKg = 6.4f, cost = 360_000, minPmcRank = 5, statBonus = 27, ammoCapBonus = 5,
            craftWorkshopLv = 3, craftNeedsBlueprint = true, craftCredits = 55_000, craftScrap = 105, craftAlloy = 58, craftCores = 16,
            description = "Оружие гвардии верхних шпилей. Потеря такого ствола — трагедия для всей ЧВК."
        ),

        // ИНСТРУМЕНТЫ
        EquipmentDef(
            id = "tool_crowbar", name = "Гнутый лом", slot = EquipSlot.TOOL, tier = 1,
            weightKg = 2.0f, cost = 0, minPmcRank = 1, statBonus = 0,
            craftWorkshopLv = 0,
            description = "Открывает ящики, двери и споры о дележе пайков."
        ),
        EquipmentDef(
            id = "tool_torch", name = "Сварочный резак", slot = EquipSlot.TOOL, tier = 2,
            weightKg = 3.4f, cost = 620, minPmcRank = 1, statBonus = 7,
            craftWorkshopLv = 1, craftCredits = 190, craftScrap = 8, craftAlloy = 1,
            description = "Варит шлюзы и режет переборки, но жрёт кислород."
        ),
        EquipmentDef(
            id = "tool_bioscan", name = "Био-сканер М-2", slot = EquipSlot.TOOL, tier = 3,
            weightKg = 1.5f, cost = 6_400, minPmcRank = 2, statBonus = 12,
            craftWorkshopLv = 2, craftNeedsBlueprint = true, craftCredits = 1_650, craftScrap = 18, craftAlloy = 8, craftCores = 2,
            description = "Рано ловит вирусы, инфекции и засады по теплу."
        ),
        EquipmentDef(
            id = "tool_decrypt", name = "Дешифратор шпиля", slot = EquipSlot.TOOL, tier = 4,
            weightKg = 1.8f, cost = 46_000, minPmcRank = 4, statBonus = 18,
            craftWorkshopLv = 3, craftNeedsBlueprint = true, craftCredits = 11_500, craftScrap = 42, craftAlloy = 22, craftCores = 7,
            description = "Вскрывает военные шлюзы и серверы корпораций."
        ),
        EquipmentDef(
            id = "tool_medpod", name = "Полевой био-кокон", slot = EquipSlot.TOOL, tier = 5,
            weightKg = 4.2f, cost = 290_000, minPmcRank = 5, statBonus = 24,
            craftWorkshopLv = 3, craftNeedsBlueprint = true, craftCredits = 42_000, craftScrap = 85, craftAlloy = 44, craftCores = 14,
            description = "Автономная хирургия шпиля. Спасает от сепсиса, ожогов и гибели прямо на вылазке."
        )
    )

    fun byId(id: String?): EquipmentDef =
        ALL.firstOrNull { it.id == id } ?: ALL.first { it.id == "armor_rags" }

    fun bySlot(slot: EquipSlot): List<EquipmentDef> = ALL.filter { it.slot == slot }

    fun defaultForSlot(slot: EquipSlot): EquipmentDef = when (slot) {
        EquipSlot.ARMOR -> byId("armor_rags")
        EquipSlot.WEAPON -> byId("wpn_pipe")
        EquipSlot.TOOL -> byId("tool_crowbar")
    }

    fun formatCredits(value: Int): String =
        value.toString().reversed().chunked(3).joinToString(" ").reversed()
}

/**
 * Правила заточки в духе Lineage 2:
 * до +3 безопасно (100%), дальше риск полного разрушения в кристаллы/сплав!
 */
object EnchantRules {
    const val SAFE_LEVEL = 3
    const val MAX_LEVEL = 16

    fun successChancePercent(currentLevel: Int, workshopLevel: Int): Int {
        if (currentLevel < SAFE_LEVEL) return 100
        val base = when (currentLevel) {
            3 -> 70
            4 -> 62
            5 -> 54
            6 -> 46
            7 -> 38
            8 -> 31
            9 -> 25
            10 -> 20
            11 -> 16
            12 -> 13
            13 -> 11
            else -> 9
        }
        return (base + workshopLevel * 2).coerceIn(5, 95)
    }

    fun bonusPerLevel(tier: Int): Int = when {
        tier >= 5 -> 5
        tier >= 4 -> 4
        tier >= 3 -> 3
        else -> 2
    }

    fun totalBonus(def: EquipmentDef, enchantLevel: Int, durability: Int): Int {
        val raw = def.statBonus + enchantLevel * bonusPerLevel(def.tier)
        return when {
            durability <= 0 -> raw / 3
            durability < 35 -> (raw * 0.7f).toInt()
            else -> raw
        }
    }

    fun shatterYield(def: EquipmentDef, enchantLevel: Int): Pair<Int, Int> {
        val scrap = def.tier * 4 + enchantLevel * 3
        val alloy = (def.tier - 1).coerceAtLeast(0) * 2 + enchantLevel
        return scrap to alloy
    }

    const val SCROLL_WEAPON_COST = 420
    const val SCROLL_ARMOR_COST = 360
    const val BLESSED_SCROLL_COST = 4_800
    const val REPAIR_CREDITS_PER_10 = 28
}

data class EspionageTarget(
    val id: String,
    val title: String,
    val faction: String,
    val minLabLv: Int,
    val costCredits: Int,
    val difficulty: Int,
    val scrapReward: IntRange,
    val alloyReward: IntRange,
    val coreChance: Int,
    val blueprintPool: List<String>,
    val deathRiskPercent: Int,
    val description: String
)

object EspionageCatalog {
    val ALL: List<EspionageTarget> = listOf(
        EspionageTarget(
            id = "spy_depot",
            title = "Ночной склад картеля",
            faction = "Картель «Ржавый Клык»",
            minLabLv = 1,
            costCredits = 280,
            difficulty = 10,
            scrapReward = 8..18,
            alloyReward = 2..5,
            coreChance = 20,
            blueprintPool = listOf("armor_envsuit", "wpn_carbine", "tool_bioscan"),
            deathRiskPercent = 8,
            description = "Кража схем цеховой сборки, сплавов и свитков."
        ),
        EspionageTarget(
            id = "spy_vector",
            title = "Архив корпорации «Вектор»",
            faction = "Корп. «Вектор» (Ярус-38)",
            minLabLv = 2,
            costCredits = 1_100,
            difficulty = 24,
            scrapReward = 14..28,
            alloyReward = 6..12,
            coreChance = 55,
            blueprintPool = listOf("wpn_shotgun", "tool_decrypt", "armor_envsuit", "wpn_carbine"),
            deathRiskPercent = 18,
            description = "Взлом серверов Т3–Т4. Охрана стреляет на поражение, провал бьёт по репутации!"
        ),
        EspionageTarget(
            id = "spy_spire",
            title = "Цитадель «Аурелия» (НИИ)",
            faction = "Совет Верхних Шпилей",
            minLabLv = 3,
            costCredits = 4_500,
            difficulty = 38,
            scrapReward = 24..46,
            alloyReward = 12..24,
            coreChance = 85,
            blueprintPool = listOf("armor_exo", "wpn_plasma", "tool_medpod"),
            deathRiskPercent = 30,
            description = "Сверхсекретный шпионаж за чертежами Т5. Выживают единицы, но победа меняет историю ЧВК."
        )
    )
}

object FacilityCatalog {
    fun workshopUpgradeCost(nextLevel: Int): Triple<Int, Int, Int> = when (nextLevel) {
        1 -> Triple(950, 14, 0)       // credits, scrap, alloy
        2 -> Triple(4_800, 36, 12)
        3 -> Triple(24_000, 80, 35)
        else -> Triple(0, 0, 0)
    }

    fun workshopTitle(level: Int): String = when (level) {
        0 -> "Нет (уровень 0)"
        1 -> "Подвальный верстак (Т2)"
        2 -> "Оружейная мастерская (Т3)"
        else -> "Цех корпорации (Т4–Т5)"
    }

    fun labUpgradeCost(nextLevel: Int): Triple<Int, Int, Int> = when (nextLevel) {
        1 -> Triple(1_200, 12, 2)
        2 -> Triple(6_200, 32, 14)
        3 -> Triple(31_000, 72, 38)
        else -> Triple(0, 0, 0)
    }

    fun labTitle(level: Int): String = when (level) {
        0 -> "Нет (уровень 0)"
        1 -> "Стол расшифровки (шпионаж I)"
        2 -> "Био-лаборатория (шпионаж II)"
        else -> "НИИ Шпиля (чертежи Т5)"
    }
}

enum class BaseSubTab(val label: String) {
    STORAGE("СКЛАД"),
    SHOP("МАГАЗИН"),
    LAB("ЦЕХ/ЛАБ")
}

data class TraitDef(
    val id: String,
    val title: String,
    val summary: String,
    val bonusText: String,
    val penaltyText: String,
    val dialogueHint: String,
    val isNegative: Boolean = false,
    val isNeutral: Boolean = false
)

object TraitCatalog {
    val ALL: List<TraitDef> = listOf(
        TraitDef(
            id = "cold_blood", title = "Холодная кровь",
            summary = "Не теряет голову под огнём, но держит дистанцию с напарниками.",
            bonusText = "+10% при стрессе ≥ 45, -25% к набору стресса",
            penaltyText = "Связи с отрядом растут медленнее",
            dialogueHint = "говорит сухо, коротко, без лишних эмоций"
        ),
        TraitDef(
            id = "enduring", title = "Двужильный",
            summary = "Вырос в шахтах нижнего яруса и привык работать без передышки.",
            bonusText = "-30% к набору усталости, быстрее восстанавливается во сне",
            penaltyText = "Теряет терпение рядом с ленивыми",
            dialogueHint = "почти не жалуется на тяжесть и недосып"
        ),
        TraitDef(
            id = "sharpshooter", title = "Меткий глаз",
            summary = "Бьёт точно в щель бронепластины с одного выстрела.",
            bonusText = "+8% к боевым проверкам",
            penaltyText = "Не любит тесные драки",
            dialogueHint = "спокойно и точно оценивает дистанцию"
        ),
        TraitDef(
            id = "iron_stomach", title = "Лужёный желудок",
            summary = "Выживал на гнилой воде коллекторов с детства.",
            bonusText = "Реже ловит инфекции и отравления",
            penaltyText = "Вонь и привычки раздражают соседей по койке",
            dialogueHint = "спокойно ест любую гадость и шутит про крыс"
        ),
        TraitDef(
            id = "loyal_hound", title = "Верный пёс",
            summary = "Идёт в ад за другом, но ломается, если не смог его прикрыть.",
            bonusText = "Двойной бонус от дружбы (+8% за уровень связи)",
            penaltyText = "При гибели друга или измене гарантирован срыв",
            dialogueHint = "всегда переживает за напарников и закрывает собой"
        ),
        TraitDef(
            id = "passionate", title = "Горячая кровь",
            summary = "Живёт на полную катушку даже в грязных коллекторах.",
            bonusText = "+6% к морали после романов и близости",
            penaltyText = "Чаще провоцирует романы, ревность и измены",
            dialogueHint = "флиртует, дерзит и легко поддаётся порыву",
            isNeutral = true
        ),
        TraitDef(
            id = "busty_notice", title = "Приметные формы",
            summary = "Трудно не заметить в казарме и тесных лазах.",
            bonusText = "Быстрее располагает к себе и снижает стресс напарникам",
            penaltyText = "Сложнее прятаться (-4% скрытность), чаще повод для сплетен и кличек",
            dialogueHint = "огрызается на пошлые взгляды и подколы",
            isNeutral = true
        ),
        TraitDef(
            id = "paranoid", title = "Параноик",
            summary = "Слышит шаги в каждой трубе и проверяет спину напарников.",
            bonusText = "+12% к проверкам засад и ловушек",
            penaltyText = "+6 лишнего стресса при провале или шуме",
            dialogueHint = "подозревает, что станция или штаб что-то скрывают",
            isNeutral = true
        ),
        // Явные НЕДОСТАТКИ (чтобы не все черты были хорошими!)
        TraitDef(
            id = "debtor", title = "Должник корпорации",
            summary = "Пошёл в подулей ради списания огромного счёта.",
            bonusText = "+15% к ценности найденного лута",
            penaltyText = "Спорит с отдыхом и рвётся в рейды без паузы",
            dialogueHint = "постоянно вспоминает о долгах и кредитах",
            isNegative = true
        ),
        TraitDef(
            id = "smoker", title = "Заядлый курильщик",
            summary = "Спасает нервы едким табаком и портит лёгкие.",
            bonusText = "На привалах сбрасывает -10 стресса",
            penaltyText = "Без стимуляторов/табака -10% ко всем проверкам",
            dialogueHint = "часто кашляет и выпрашивает затяжку",
            isNegative = true
        ),
        TraitDef(
            id = "weak_heart", title = "Слабое сердце",
            summary = "Одышка на лестницах и панические перебои пульса.",
            bonusText = "Нет",
            penaltyText = "+35% быстрее устаёт, -6% к проверкам при усталости ≥ 50",
            dialogueHint = "тяжело дышит и просит короткую передышку",
            isNegative = true
        ),
        TraitDef(
            id = "clumsy", title = "Неуклюжий",
            summary = "Цепляется ремнями за каждую трубу и роняет обоймы.",
            bonusText = "Нет",
            penaltyText = "-6% к проверкам, чаще ломает прочность снаряги",
            dialogueHint = "постоянно извиняется за шум и падения",
            isNegative = true
        ),
        TraitDef(
            id = "boozer", title = "Запойный",
            summary = "Тянет технический спирт и самогон прямо между вылазками.",
            bonusText = "Меньше боится ужасов (+4 морали)",
            penaltyText = "-7% к точности и технике, провоцирует драки в казарме",
            dialogueHint = "ищет чем похмелиться и шутит про спирт",
            isNegative = true
        ),
        TraitDef(
            id = "arrogant", title = "Зазнайка",
            summary = "Считает остальных мусором с нижнего яруса.",
            bonusText = "Нет",
            penaltyText = "-6% к работе в паре, чаще ссорится с напарниками",
            dialogueHint = "говорит свысока и критикует приказы",
            isNegative = true
        ),
        TraitDef(
            id = "hard_of_hearing", title = "Тугоухий",
            summary = "Оглох от взрыва в шахте С-2.",
            bonusText = "Меньше пугается шума",
            penaltyText = "-8% к разведке и обнаружению засад",
            dialogueHint = "переспрашивает приказы по рации",
            isNegative = true
        ),
        TraitDef(
            id = "insomniac", title = "Хронич. бессонница",
            summary = "Почти не спит даже в тихой казарме.",
            bonusText = "Нет",
            penaltyText = "Усталость спадает на 35% медленнее, +4 стресса на вылазке",
            dialogueHint = "жалуется на красные глаза и кошмары",
            isNegative = true
        )
    )

    fun byId(id: String): TraitDef = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun rollInitialTraits(random: kotlin.random.Random = kotlin.random.Random.Default): List<TraitDef> {
        val positives = ALL.filter { !it.isNegative && !it.isNeutral }
        val neutrals = ALL.filter { it.isNeutral }
        val negatives = ALL.filter { it.isNegative }
        val picked = mutableListOf<TraitDef>()
        picked.add(negatives.random(random)) // У каждого бойца минимум 1 реальный недостаток!
        if (random.nextBoolean()) picked.add(positives.random(random)) else picked.add(neutrals.random(random))
        if (random.nextInt(100) < 45) {
            val extra = ALL.filter { it !in picked }.random(random)
            picked.add(extra)
        }
        return picked
    }
}

enum class GearType(val label: String, val unitCost: Int, val bonusPercent: Int, val weightKg: Float, val description: String) {
    MEDKIT("Аптечка", 90, 15, 0.8f, "Лечит +28 HP, ожоги, обморожения и ранения."),
    ANTIBIOTIC("Антибиотик / Вакцина", 115, 12, 0.4f, "Останавливает инфекции, сепсис и вирусы подулья."),
    REPAIR_KIT("Ремкомплект", 85, 16, 1.4f, "Чинит +30% брони и помогает на взломах/шлюзах."),
    FLARE("Сигнальная ракета", 60, 14, 0.5f, "Освещает засаду, отпугивает аномалии и снижает стресс."),
    STIMPACK("Стимулятор / Табак", 70, 10, 0.3f, "Снимает -20 стресса, спасает зависимых от ломки."),
    AMMO_BOX("Ящик патронов", 75, 12, 2.2f, "Добавляет +8 патронов отряду (в пределах лимита веса)."),
    DECRYPTOR("Модуль взлома", 140, 20, 0.9f, "Решает задачи с замкнутыми шлюзами и реле.")
}

enum class NodeType(val code: String, val title: String) {
    AIRLOCK("ШЛ", "Шлюз"),
    TUNNEL("ТН", "Тех-тоннель"),
    HAZARD("!!", "Угроза"),
    BEACON("МЯ", "Маяк тела"),
    ANOMALY("??", "Аномалия"),
    TARGET("ЦЛ", "Цель"),
    EVAC("ЭВ", "Эвакуация")
}

enum class MissionStatus(val label: String) {
    EN_ROUTE("В ПУТИ"),
    AWAITING_ORDER("ЖДЁТ ПРИКАЗА"),
    COMPLETED("ЗАВЕРШЕНА"),
    FAILED("ПРОВАЛЕНА")
}

enum class LogType {
    SYSTEM,
    BANTER,
    HAZARD,
    DISPATCH,
    AI_REPLY,
    DEATH,
    LOOT,
    STRESS,
    REPORT,
    STORY_ROMANCE,
    STORY_ABSURD,
    STORY_MEDICAL,
    STORY_RIVAL
}

enum class LogSource(val badge: String) {
    SYSTEM("СИСТ"),
    LOCAL("ЛОК"),
    GEMINI("AI"),
    PLAYER("ДИСП"),
    AUTO("АВТО")
}

enum class SimSpeed(val label: String, val multiplier: Long, val tickIntervalMs: Long) {
    REALTIME("×1", 1L, 18 * 60_000L),
    FAST("×10", 10L, 108_000L),
    MANUAL("ШАГ", 0L, Long.MAX_VALUE)
}

enum class FontScaleMode(val label: String, val factor: Float) {
    COMPACT("КОМП", 0.90f),
    STANDARD("СТАНД", 1.00f),
    LARGE("КРУПН", 1.14f)
}

enum class ScreenTab(val code: String, val title: String) {
    RADIO("01", "ЭФИР"),
    SQUAD("02", "ОТРЯД"),
    CONTRACTS("03", "ЗАКАЗЫ"),
    ROSTER("04", "ЛЮДИ"),
    SUPPLY("05", "БАЗА")
}

enum class AiChannelStatus(val label: String) {
    READY("AI: ГОТОВ"),
    TRANSMITTING("AI: ЭФИР..."),
    OFFLINE("AI: ОФЛАЙН"),
    ERROR("AI: СБОЙ")
}

data class TacticalChoice(
    val id: String,
    val label: String,
    val description: String,
    val statType: StatType,
    val operativeId: Long,
    val operativeCallsign: String,
    val difficulty: Int,
    val gearType: GearType? = null,
    val ammoCost: Int = 0,
    val stressCostOnSuccess: Int = 0,
    val chancePercent: Int = 50,
    val breakdownText: String = ""
)

data class ContractSpec(
    val id: String,
    val sectorCode: String,
    val title: String,
    val clientName: String,
    val objective: String,
    val tier: ContractTier,
    val riskLabel: String,
    val difficultyBase: Int,
    val estimatedMinutes: Int,
    val rewardCredits: Int,
    val repReward: Int,
    val briefing: String,
    val frequencyMhz: String
)

object ContractCatalog {
    val ALL: List<ContractSpec> = listOf(
        ContractSpec(
            id = "vent_b4",
            sectorCode = "Б4",
            title = "Вентиляция-Б4",
            clientName = "Мусорный синдикат «Труба»",
            objective = "Снять датчики воздуха, найти чёрный ящик и проверить аварийный маяк.",
            tier = ContractTier.STREET,
            riskLabel = "ВЫСОКИЙ",
            difficultyBase = 7,
            estimatedMinutes = 25,
            rewardCredits = 420,
            repReward = 4,
            briefing = "Загерметизированный коллектор подулья. Внизу тысячи забытых тел и слабый сигнал прошлой группы.",
            frequencyMhz = "144.8"
        ),
        ContractSpec(
            id = "dock_k2",
            sectorCode = "К2",
            title = "Грузовой док К-2",
            clientName = "Мастер-логист Сарк",
            objective = "Вынести 2 топливные ячейки и очистить док от мародёров.",
            tier = ContractTier.STREET,
            riskLabel = "СРЕДНИЙ",
            difficultyBase = 0,
            estimatedMinutes = 18,
            rewardCredits = 310,
            repReward = 3,
            briefing = "Нижние эстакады, где никогда не видят неба. Конкуренты из банды «Ржавый Клык» тоже туда идут.",
            frequencyMhz = "142.3"
        ),
        ContractSpec(
            id = "reactor_s7",
            sectorCode = "С7",
            title = "Контур охлаждения С-7",
            clientName = "Бюро теплосетей Яруса-12",
            objective = "Перезапустить аварийный клапан и спасти блок от расплава.",
            tier = ContractTier.SECTOR,
            riskLabel = "КРИТИЧ.",
            difficultyBase = 16,
            estimatedMinutes = 35,
            rewardCredits = 780,
            repReward = 7,
            briefing = "Ожоги, пар и радиация. Предыдущая артель не вышла на связь.",
            frequencyMhz = "147.6"
        ),
        ContractSpec(
            id = "bio_sump",
            sectorCode = "Ж9",
            title = "Био-отстойник Ж-9",
            clientName = "Цех очистки «Аква-Слив»",
            objective = "Взять пробу штамма и запечатать вентиляционный шлюз.",
            tier = ContractTier.SECTOR,
            riskLabel = "БИОУГРОЗА",
            difficultyBase = 12,
            estimatedMinutes = 28,
            rewardCredits = 640,
            repReward = 6,
            briefing = "Вода кишит спорами и гнилостными бактериями. Без антибиотиков и гермоброни туда лезут только смертники.",
            frequencyMhz = "149.1"
        ),
        ContractSpec(
            id = "corp_vault",
            sectorCode = "В1",
            title = "Хранилище корпорации «Вектор»",
            clientName = "Анонимный курьер (сарафанное радио)",
            objective = "Вскрыть сейф на 40-м ярусе и уйти до прибытия карателей.",
            tier = ContractTier.CORPORATE,
            riskLabel = "СМЕРТЕЛЬН.",
            difficultyBase = 22,
            estimatedMinutes = 40,
            rewardCredits = 1950,
            repReward = 18,
            briefing = "РЕДКИЙ КОНТРАКТ (выпал по слухам подулья!). Если справитесь — о вашей ЧВК узнают на верхних ярусах.",
            frequencyMhz = "151.4"
        ),
        ContractSpec(
            id = "spire_purge",
            sectorCode = "Ш0",
            title = "Зачистка шпиля «Аурелия»",
            clientName = "Совет верхнего яруса",
            objective = "Устранить заражение в закрытой обсерватории над облаками.",
            tier = ContractTier.ELITE,
            riskLabel = "ЛЕГЕНДАРН.",
            difficultyBase = 28,
            estimatedMinutes = 50,
            rewardCredits = 4200,
            repReward = 35,
            briefing = "УНИКАЛЬНЫЙ ЗАКАЗ! Конкуренция жесточайшая — один провал похоронит репутацию компании навсегда.",
            frequencyMhz = "156.0"
        )
    )

    fun byId(id: String): ContractSpec = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

enum class CheckTier(val label: String) {
    CRIT_SUCCESS("КРИТ. УСПЕХ"),
    SUCCESS("УСПЕХ"),
    PARTIAL_FAIL("ЧАСТ. ПРОВАЛ"),
    CRIT_FAIL("КРИТ. ПРОВАЛ")
}

data class CheckBreakdown(
    val totalChance: Int,
    val base: Int,
    val statTerm: Int,
    val gearTerm: Int,
    val equipTerm: Int,
    val bondTerm: Int,
    val traitTerm: Int,
    val stressPenalty: Int,
    val injuryPenalty: Int,
    val weightPenalty: Int,
    val difficulty: Int
) {
    fun toCompactFormula(): String {
        val parts = mutableListOf("БАЗ:$base")
        if (statTerm != 0) parts.add("СТАТ:${signed(statTerm)}")
        if (equipTerm != 0) parts.add("ЭКИП:${signed(equipTerm)}")
        if (gearTerm != 0) parts.add("СНАР:${signed(gearTerm)}")
        if (bondTerm != 0) parts.add("СВЯЗ:${signed(bondTerm)}")
        if (traitTerm != 0) parts.add("ЧЕРТ:${signed(traitTerm)}")
        if (stressPenalty != 0) parts.add("СТР:-$stressPenalty")
        if (injuryPenalty != 0) parts.add("РАН:-$injuryPenalty")
        if (weightPenalty != 0) parts.add("ВЕС:-$weightPenalty")
        if (difficulty != 0) parts.add("СЛОЖ:${signed(-difficulty)}")
        return parts.joinToString(" ")
    }

    private fun signed(value: Int): String = if (value >= 0) "+$value" else "$value"
}

data class TerminalSettings(
    val crtScanlines: Boolean = true,
    val crtFlicker: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val fontScaleMode: FontScaleMode = FontScaleMode.STANDARD,
    val simSpeed: SimSpeed = SimSpeed.REALTIME,
    val githubRepo: String = ""
)
