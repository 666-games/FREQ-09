package com.example.domain

import com.example.data.db.BondEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.LogType
import kotlin.random.Random

data class GeneratedStoryResult(
    val logType: LogType,
    val title: String,
    val lines: List<RadioReplyLine>,
    val systemSummary: String,
    val hpDeltaMap: Map<Long, Int> = emptyMap(),
    val stressDeltaMap: Map<Long, Int> = emptyMap(),
    val ammoDelta: Int = 0,
    val creditsDelta: Int = 0,
    val newTrauma: TraumaEntity? = null,
    val bondChange: Triple<Long, Long, Int>? = null, // A, B, delta
    val bondTag: String? = null,
    val bondMemory: String? = null,
    val setPartnerPair: Pair<Long, Long>? = null,
    val setAffairPair: Pair<Long, Long>? = null,
    val pregnancyEvent: PregnancyEvent? = null,
    val rivalNews: String? = null,
    val renameCallsign: Triple<Long, String, String>? = null // operativeId, newCallsign, storyReason
)

data class PregnancyEvent(
    val operativeId: Long,
    val fatherCallsign: String,
    val fromAffair: Boolean
)

/**
 * Генератор историй в духе RimWorld:
 * абсурд, жёсткий подулей, болезни, конкуренция ЧВК, страсть, измены,
 * интим (взрослый подтекст, fade-to-black) и даже беременность в измене.
 */
object StoryGenerator {

    fun generateRandomStory(
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        sectorTitle: String,
        random: Random = Random.Default
    ): GeneratedStoryResult? {
        if (aliveSquad.isEmpty()) return null
        val roll = random.nextInt(100)

        return when {
            aliveSquad.any { it.fatigue >= 65 } && roll < 22 -> generateExhaustionStory(aliveSquad, sectorTitle, random)
            roll < 16 -> generateCallsignStory(aliveSquad, sectorTitle, random)
            aliveSquad.size >= 2 && roll < 40 -> generateRomanceOrDrama(aliveSquad, bonds, sectorTitle, random)
            roll < 58 -> generateMedicalOrEnvEvent(aliveSquad, sectorTitle, random)
            roll < 78 -> generateAbsurdHiveEvent(aliveSquad, sectorTitle, random)
            roll < 92 -> generateRivalOrWindfall(aliveSquad, sectorTitle, random)
            else -> generateMadnessEvent(aliveSquad, sectorTitle, random)
        }
    }

    private fun generateExhaustionStory(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val tired = squad.filter { it.fatigue >= 65 }.random(random)
        return GeneratedStoryResult(
            logType = LogType.STRESS,
            title = "ИСТОЩЕНИЕ БЕЗ СНА",
            lines = listOf(
                RadioReplyLine(tired.callsign, "Я... я на ходу засыпаю. Сколько уже без отдыха? Мы не машины, штаб!")
            ),
            systemSummary = "УСТАЛОСТЬ: ${tired.callsign} еле держится на ногах из-за вылазок без паузы (-6 HP, +16 стресса). Нужен отдых!",
            hpDeltaMap = mapOf(tired.id to -6),
            stressDeltaMap = mapOf(tired.id to 16)
        )
    }

    private fun generateCallsignStory(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val target = squad.random(random)
        val witness = squad.firstOrNull { it.id != target.id }
        val existingCallsigns = squad.map { it.callsign }.toSet()

        if (target.hasTrait("busty_notice") && "БУБЫ" !in existingCallsigns) {
            return GeneratedStoryResult(
                logType = LogType.STORY_ABSURD,
                title = "НОВЫЙ ПОЗЫВНОЙ: БУБЫ",
                lines = listOfNotNull(
                    witness?.let { RadioReplyLine(it.callsign, "Ну всё, застряла в люке на груди... С этого дня официально зовёшься «БУБЫ»!") },
                    RadioReplyLine(target.callsign, "Пошёл к чёрту, сам туда лезь! Ржака вам, а ремни жмут!")
                ),
                systemSummary = "ПОЗЫВНОЙ: ${target.fullName} закрепила кличку «БУБЫ» — застряла в узком шлюзе «$sectorTitle», весь отряд умирал со смеху.",
                stressDeltaMap = squad.associate { it.id to -10 },
                renameCallsign = Triple(target.id, "БУБЫ", "Застряла грудью в узком шлюзе «$sectorTitle», чем обеспечила кличку навсегда")
            )
        }

        val candidates = listOf(
            Triple("ГРЯЗЬ", "Упал с головой в сточную жижу коллектора «$sectorTitle», весь отряд ржал до икоты", "Убери смех из эфира, я просто поскользнулся!"),
            Triple("КОПОТЬ", "Сжёг себе брови и усы на клапане в «$sectorTitle», теперь ходит чёрный как труба", "Блин, пахнет палёным... Это мои ресницы?!"),
            Triple("ПИСК", "Визгнул от крысы-мутанта громче сирены шлюза в «$sectorTitle»", "Она была размером с собаку! Я не визжал, это рация!"),
            Triple("СПИРТ", "Выжрал полканистры антифриза в «$sectorTitle» и даже не моргнул", "Горло жжёт, но ноги снова идут!"),
            Triple("ШКАФ", "Голыми руками удержал переборку в «$sectorTitle», пока остальные выползали", "Давайте быстрее, спина трещит..."),
            Triple("КРЫСА", "Спрятал три банки тушёнки в рюкзак на привале в «$sectorTitle»", "Это был... стратегический запас!")
        ).filter { it.first !in existingCallsigns }

        val pick = candidates.randomOrNull(random)
            ?: Triple("ФЛЮС", "Ходит с раздутой щекой после сухпайка в «$sectorTitle»", "Зуб ноет, не смешите меня...")

        return GeneratedStoryResult(
            logType = LogType.STORY_ABSURD,
            title = "НОВЫЙ ПОЗЫВНОЙ: ${pick.first}",
            lines = listOfNotNull(
                RadioReplyLine(target.callsign, pick.third),
                witness?.let { RadioReplyLine(it.callsign, "Ха-ха! Всё, записывай в журнал: отныне ты «${pick.first}»!") }
            ),
            systemSummary = "ПОЗЫВНОЙ: ${target.fullName} получил(а) кличку «${pick.first}» — ${pick.second}.",
            stressDeltaMap = squad.associate { it.id to -8 },
            renameCallsign = Triple(target.id, pick.first, pick.second)
        )
    }

    private fun generateRomanceOrDrama(
        squad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val shuffled = squad.shuffled(random)
        val a = shuffled[0]
        val b = shuffled[1]
        val c = shuffled.getOrNull(2)

        val existingBond = bonds.firstOrNull {
            (it.operativeAId == a.id && it.operativeBId == b.id) ||
                (it.operativeBId == a.id && it.operativeAId == b.id)
        }
        val alreadyPartner = a.partnerCallsign == b.callsign
        val someoneHasOtherPartner = (a.partnerCallsign != null && a.partnerCallsign != b.callsign) ||
            (b.partnerCallsign != null && b.partnerCallsign != a.callsign)

        // Сценарий: измена и/или случайная беременность
        if (someoneHasOtherPartner || (alreadyPartner && random.nextInt(100) < 35)) {
            val isAffair = someoneHasOtherPartner
            val pregnantTrigger = isAffair && !a.isPregnant && random.nextInt(100) < 42
            if (pregnantTrigger) {
                return GeneratedStoryResult(
                    logType = LogType.STORY_ROMANCE,
                    title = "БЕРЕМЕННОСТЬ В ИЗМЕНЕ",
                    lines = listOf(
                        RadioReplyLine(a.callsign, "Выключи запись... У меня положительный тест. И это не от ${a.partnerCallsign ?: "него"}."),
                        RadioReplyLine(b.callsign, "Тихо! Если ${a.partnerCallsign ?: "все"} узнает прямо в «$sectorTitle», нас тут самих пристрелят.")
                    ),
                    systemSummary = "ИСТОРИЯ: ${a.callsign} беременна от тайной связи с ${b.callsign} (измена ${a.partnerCallsign ?: ""}). Стресс и напряжение в отряде резко выросли!",
                    stressDeltaMap = mapOf(a.id to 20, b.id to 16) + (c?.let { mapOf(it.id to 8) } ?: emptyMap()),
                    bondChange = Triple(a.id, b.id, 1),
                    bondTag = "ИЗМЕНА",
                    bondMemory = "Тайная беременность вопреки отношениям с ${a.partnerCallsign ?: "партнёром"}",
                    setAffairPair = a.id to b.id,
                    pregnancyEvent = PregnancyEvent(
                        operativeId = a.id,
                        fatherCallsign = b.callsign,
                        fromAffair = true
                    ),
                    newTrauma = TraumaEntity(
                        operativeId = a.id,
                        title = "Беременность (ранн.)",
                        kind = "PREGNANCY",
                        description = "Выявлена в ходе вылазки. Отец: ${b.callsign} (измена). Повышенный пульс и нагрузка.",
                        statPenaltyText = "-5% к проверкам, нельзя брать лишний вес",
                        checkPenalty = 5,
                        healCost = 420
                    )
                )
            }

            if (isAffair) {
                return GeneratedStoryResult(
                    logType = LogType.STORY_ROMANCE,
                    title = "ТАЙНАЯ ИЗМЕНА",
                    lines = listOf(
                        RadioReplyLine(a.callsign, "Фонарь сам погас, отвянь... У нас тут двадцать минут тишины."),
                        RadioReplyLine(b.callsign, "Ни слова в штаб. И главное — ни слова ${a.partnerCallsign ?: b.partnerCallsign}.")
                    ),
                    systemSummary = "ИСТОРИЯ: ${a.callsign} и ${b.callsign} переступили черту и уединились за спиной у ${a.partnerCallsign ?: b.partnerCallsign} (секс/измена). Мораль - / напряжение ++.",
                    stressDeltaMap = mapOf(a.id to -12, b.id to -12) + (c?.let { mapOf(it.id to 14) } ?: emptyMap()),
                    bondChange = Triple(a.id, b.id, 1),
                    bondTag = "ИЗМЕНА",
                    bondMemory = "Тайная ночь в техотсеке «$sectorTitle»",
                    setAffairPair = a.id to b.id
                )
            }
        }

        // Сценарий: уже пара — страсть / секс / беременность
        if (alreadyPartner && random.nextInt(100) < 55) {
            val pregnant = !a.isPregnant && random.nextInt(100) < 28
            return GeneratedStoryResult(
                logType = LogType.STORY_ROMANCE,
                title = if (pregnant) "БЕРЕМЕННОСТЬ В ОТРЯДЕ" else "БЛИЗОСТЬ НА ПРИВАЛЕ",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Штаб, мы на пятнадцать минут отключим камеру — надо... прогреть скафандр."),
                    RadioReplyLine(b.callsign, "Да заткнись, она и так всё слышит по пульсу... Ладно, не мешайте.")
                ),
                systemSummary = if (pregnant) {
                    "ИСТОРИЯ: После близости с ${b.callsign} медсканер зафиксировал беременность у ${a.callsign}!"
                } else {
                    "ИСТОРИЯ: ${a.callsign} и ${b.callsign} провели ночь в техническом отсеке. Стресс -18, связь крепнет."
                },
                stressDeltaMap = mapOf(a.id to -18, b.id to -18),
                bondChange = Triple(a.id, b.id, 1),
                bondTag = "ПАРА",
                bondMemory = "Близость в мёртвом секторе «$sectorTitle»",
                pregnancyEvent = if (pregnant) PregnancyEvent(a.id, b.callsign, fromAffair = false) else null,
                newTrauma = if (pregnant) {
                    TraumaEntity(
                        operativeId = a.id,
                        title = "Беременность (ранн.)",
                        kind = "PREGNANCY",
                        description = "Отец: ${b.callsign}. Повышает пульс и ограничивает перенос тяжестей.",
                        statPenaltyText = "-4% к проверкам, беречь в бою",
                        checkPenalty = 4,
                        healCost = 420
                    )
                } else null
            )
        }

        // Новая искра, сексуальное напряжение, служебный роман
        val kind = random.nextInt(3)
        return when (kind) {
            0 -> GeneratedStoryResult(
                logType = LogType.STORY_ROMANCE,
                title = "СЕКСУАЛЬНОЕ НАПРЯЖЕНИЕ",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Ты опять смотришь, как я броню застёгиваю? Стой ровно, ремень поправлю."),
                    RadioReplyLine(b.callsign, "С такими темпами у нас не пульс от страха скачет, а кое-что другое.")
                ),
                systemSummary = "ИСТОРИЯ: Между ${a.callsign} и ${b.callsign} вспыхнуло сексуальное напряжение (стресс -10, связь +1).",
                stressDeltaMap = mapOf(a.id to -10, b.id to -10),
                bondChange = Triple(a.id, b.id, 1),
                bondTag = "РОМАН",
                bondMemory = "Искра и флирт в коридоре «$sectorTitle»"
            )
            1 -> GeneratedStoryResult(
                logType = LogType.STORY_ROMANCE,
                title = "НОЧЬ В ТЕХОТСЕКЕ",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Мы просто... не могли уснуть под этот вой вентилятора. Не смотри на меня так."),
                    RadioReplyLine(b.callsign, "А мне плевать на устав. Внизу всё равно завтра можно не проснуться.")
                ),
                systemSummary = "ИСТОРИЯ: ${a.callsign} и ${b.callsign} сошлись по-взрослому (пара образована, стресс -20).",
                stressDeltaMap = mapOf(a.id to -20, b.id to -20),
                bondChange = Triple(a.id, b.id, 2),
                bondTag = "ПАРА",
                bondMemory = "Первая ночь вместе в «$sectorTitle»",
                setPartnerPair = a.id to b.id
            )
            else -> GeneratedStoryResult(
                logType = LogType.STORY_ROMANCE,
                title = "РЕВНОСТЬ И ПОТАСОВКА",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Я слышал, как ты шептался ночью! Думаешь, рация выключена?"),
                    RadioReplyLine(b.callsign, "Убери руки от ствола, идиот, ты сам её достал!")
                ),
                systemSummary = "ИСТОРИЯ: Вспышка ревности переросла в драку между ${a.callsign} и ${b.callsign} (-8 HP, +16 стресса, связь -1).",
                hpDeltaMap = mapOf(a.id to -8, b.id to -8),
                stressDeltaMap = mapOf(a.id to 16, b.id to 16),
                bondChange = Triple(a.id, b.id, -1),
                bondTag = "РЕВНОСТЬ",
                bondMemory = "Подрались из-за ревности в «$sectorTitle»"
            )
        }
    }

    private fun generateMedicalOrEnvEvent(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val target = squad.random(random)
        val sealed = target.isEnvSealed()
        val cond = GameMath.MEDICAL_POOL.random(random)

        if (sealed && cond.kind in setOf("VIRUS", "RAD", "FROSTBITE")) {
            return GeneratedStoryResult(
                logType = LogType.STORY_MEDICAL,
                title = "ЗАЩИТА СКАФАНДРА СРАБОТАЛА",
                lines = listOf(
                    RadioReplyLine(target.callsign, "Фильтры взвыли на красном, но внутри сухо и тепло. Не зря тащили герметик!")
                ),
                systemSummary = "ЭКИПИРОВКА: Гермозащита ${target.callsign} отразила угрозу «${cond.title}»!",
                stressDeltaMap = mapOf(target.id to 4)
            )
        }

        val hpLoss = (8..15).random(random)
        return GeneratedStoryResult(
            logType = LogType.STORY_MEDICAL,
            title = cond.title.uppercase(),
            lines = listOf(
                RadioReplyLine(target.callsign, "Бля... меня накрыло! Кожу жжёт, дышать нечем — проверьте кто-нибудь датчик!"),
            ),
            systemSummary = "МЕДСВОДКА: ${target.callsign} получил «${cond.title}» в «$sectorTitle» (-$hpLoss HP, риск осложнений!).",
            hpDeltaMap = mapOf(target.id to -hpLoss),
            stressDeltaMap = mapOf(target.id to 12),
            newTrauma = TraumaEntity(
                operativeId = target.id,
                title = cond.title,
                kind = cond.kind,
                description = cond.description,
                statPenaltyText = cond.statPenaltyText,
                checkPenalty = cond.checkPenalty,
                healCost = cond.healCost,
                tickHpDamage = cond.tickHpDamage,
                contagious = cond.contagious
            )
        )
    }

    private fun generateAbsurdHiveEvent(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val a = squad.random(random)
        val b = squad.filter { it.id != a.id }.randomOrNull(random)
        val pick = random.nextInt(4)
        return when (pick) {
            0 -> GeneratedStoryResult(
                logType = LogType.STORY_ABSURD,
                title = "ПРОПОВЕДЬ ИЗ ТРУБЫ",
                lines = listOfNotNull(
                    RadioReplyLine(a.callsign, "Из громкоговорителя орёт какой-то дед с нижнего яруса: продаёт «благословенные носки от радиации»."),
                    b?.let { RadioReplyLine(it.callsign, "Подожди... я бы купил пару. Тут ногам хана.") }
                ),
                systemSummary = "АБСУРД: Отряд залип на пиратскую радиопроповедь подулья (стресс -9, +10 CR за сданную рекламу? Нет, -20 CR на носки).",
                stressDeltaMap = squad.associate { it.id to -9 },
                creditsDelta = -20
            )
            1 -> GeneratedStoryResult(
                logType = LogType.STORY_ABSURD,
                title = "КОТ-МУТАНТ В ШЛЮЗЕ",
                lines = listOfNotNull(
                    RadioReplyLine(a.callsign, "Тут жирный лысый кот с тремя ушами. Он жрёт нашу изоленту и мурчит как дизель."),
                    b?.let { RadioReplyLine(it.callsign, "Не стреляй! Это единственный нормальный житель на двести этажей.") }
                ),
                systemSummary = "АБСУРД: Отряд погладил трёхмухого кота подулья. Мораль взлетела (стресс -14, +1 связь).",
                stressDeltaMap = squad.associate { it.id to -14 },
                bondChange = b?.let { Triple(a.id, it.id, 1) },
                bondMemory = "Спасли лысого кота-мутанта в «$sectorTitle»"
            )
            2 -> GeneratedStoryResult(
                logType = LogType.STORY_ABSURD,
                title = "САМОГОН ИЗ АНТИФРИЗА",
                lines = listOfNotNull(
                    RadioReplyLine(a.callsign, "Мы нашли канистру с надписью «СВЯТАЯ ВОДА ЯРУСА-7». Пахнет ацетоном и мечтой."),
                    b?.let { RadioReplyLine(it.callsign, "Один глоток... ух, глаза в стороны разъехались! Но жизнь прекрасна!") }
                ),
                systemSummary = "АБСУРД: Отряд хлебнул сомнительного пойла (-6 HP, стресс -16, -1 патрон уронили в шахту).",
                hpDeltaMap = mapOf(a.id to -6),
                stressDeltaMap = squad.associate { it.id to -16 },
                ammoDelta = -1
            )
            else -> GeneratedStoryResult(
                logType = LogType.STORY_ABSURD,
                title = "АВТОМАТ С ЖЕВАЧКОЙ",
                lines = listOfNotNull(
                    RadioReplyLine(a.callsign, "Посреди мёртвого коллектора стоит рабочий автомат. Просит старую монету за «суп из личинок с сыром»."),
                    b?.let { RadioReplyLine(it.callsign, "Берём три. Всё лучше наших пайков.") }
                ),
                systemSummary = "АБСУРД: Редкий рабочий автомат подулья! Отряд перекусил (+5 HP, стресс -8, -15 CR).",
                hpDeltaMap = squad.associate { it.id to 5 },
                stressDeltaMap = squad.associate { it.id to -8 },
                creditsDelta = -15
            )
        }
    }

    private fun generateRivalOrWindfall(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val a = squad.random(random)
        val rivals = listOf("«Железный Пёс»", "«Чёрная Смена»", "«Синдикат-44»", "«Костяные Крысы»")
        val rival = rivals.random(random)
        return if (random.nextBoolean()) {
            val found = (45..140).random(random)
            GeneratedStoryResult(
                logType = LogType.LOOT,
                title = "ЗАБРОШЕННЫЙ ТАЙНИК",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Нащупал двойное дно за трубой. Чья-то старая заначка, ещё с логотипом прошлого века! +$found CR в мешок.")
                ),
                systemSummary = "НАХОДКА: В «$sectorTitle» обнаружен схрон (+$found CR).",
                creditsDelta = found,
                rivalNews = "СЛУХИ: $rival потерял разведгруппу в соседнем ярусе — цены растут."
            )
        } else {
            GeneratedStoryResult(
                logType = LogType.STORY_RIVAL,
                title = "ЗАСАДА КОНКУРЕНТОВ",
                lines = listOf(
                    RadioReplyLine(a.callsign, "Это не мутанты! Это люди из $rival, они на нашей частоте сидят и срезают наши контракты!")
                ),
                systemSummary = "КОНКУРЕНЦИЯ: Перестрелка с $rival (-6 HP, -3 патрона, +10 стресса).",
                hpDeltaMap = mapOf(a.id to -6),
                stressDeltaMap = squad.associate { it.id to 10 },
                ammoDelta = -3,
                rivalNews = "КОНКУРЕНТЫ: $rival открыто угрожает вашим подрядчикам на нижних ярусах."
            )
        }
    }

    private fun generateMadnessEvent(
        squad: List<OperativeEntity>,
        sectorTitle: String,
        random: Random
    ): GeneratedStoryResult {
        val a = squad.random(random)
        return GeneratedStoryResult(
            logType = LogType.STRESS,
            title = "ПРИСТУП БЕЗУМИЯ",
            lines = listOf(
                RadioReplyLine(a.callsign, "Вы слышите? Миллиарды людей прямо над нами... и ни один не знает, что мы здесь сдыхаем. Ха-ха-ха...")
            ),
            systemSummary = "БЕЗУМИЕ: У ${a.callsign} истерический приступ в «$sectorTitle» (+18 стресса).",
            stressDeltaMap = mapOf(a.id to 18)
        )
    }
}
