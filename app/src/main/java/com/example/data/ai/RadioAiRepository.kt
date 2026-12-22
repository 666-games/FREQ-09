package com.example.data.ai

import android.util.Log
import com.example.data.db.BondEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.RadioLogEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.EquipmentCatalog
import com.example.data.model.OperativeRole
import com.example.data.model.TraitCatalog
import com.example.domain.AiOrderOutcome
import com.example.domain.RadioReplyLine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "RadioAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand",
    "resource exhausted", "resource_exhausted",
    "quota", "rate limit", "too many requests", "deadline exceeded"
)

sealed interface AiResult<out T> {
    data class Success<T>(val value: T) : AiResult<T>
    data class Failure(val message: String, val isTransient: Boolean) : AiResult<Nothing>
}

class RadioAiRepository {

    private val systemPrompt = content {
        text(
            "Ты — генератор историй в духе RimWorld и мрачный сценарный движок терминала «Частота-9». " +
                "Сеттинг: гигантский город-планета (сотни миллиардов людей, стиль Warhammer 40,000), " +
                "нижние ярусы никогда не видят неба, грязь, конкуренция мелких ЧВК, болезни, ожоги, обморожения, " +
                "вирусы и долги. " +
                "Пиши СТРОГО на живом русском языке: резко, жизненно, как реальные уставшие люди по шипящей рации. " +
                "Учитывай роли, броню (от тряпок до экзоскелетов), вес/перегруз, болезни, романы, ревность, " +
                "измены, интимную близость (взрослый подтекст без порнографических описаний) и беременность. " +
                "Если диспетчер отдаёт безумный или абсурдный приказ — бойцы обязаны отреагировать в характере " +
                "(мат/сарказм в меру, шок, смех, спор, попытка выполнить) с честными игровыми последствиями."
        )
    }

    private val orderResponseSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "callsign" to Schema.string(description = "Позывной бойца из отряда"),
                        "text" to Schema.string(description = "Короткая живая реплика (до 190 символов)")
                    )
                )
            ),
            "outcomeSummary" to Schema.string(description = "Краткая сводка события для терминала (до 180 символов)"),
            "hpDeltaEach" to Schema.integer(description = "Изменение HP каждого бойца от -18 до +12"),
            "stressDeltaEach" to Schema.integer(description = "Изменение стресса от -18 до +22"),
            "ammoDelta" to Schema.integer(description = "Изменение патронов от -6 до +4"),
            "armorDelta" to Schema.integer(description = "Изменение брони от -15 до +8"),
            "bondDelta" to Schema.integer(description = "Изменение отношений от -1 до +1"),
            "creditsDelta" to Schema.integer(description = "Лут/убыток кредитов от -50 до +180"),
            "advanceNode" to Schema.boolean(description = "Продвинуть ли отряд дальше"),
            "triggerTraumaTitle" to Schema.string(description = "Болезнь/ожог/инфекция/ПТСР или пустая строка")
        ),
        optionalProperties = listOf("triggerTraumaTitle")
    )

    private val linesResponseSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "callsign" to Schema.string(description = "Позывной бойца"),
                        "text" to Schema.string(description = "Короткая реплика (до 180 символов)")
                    )
                )
            )
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val orderPrimaryModel by lazy { buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, orderResponseSchema) }
    private val orderFallbackModel by lazy { buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, orderResponseSchema) }
    private val linesPrimaryModel by lazy { buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, linesResponseSchema) }
    private val linesFallbackModel by lazy { buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, linesResponseSchema) }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun runJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        val streamCall: suspend (GenerativeModel) -> String = { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamCall(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamCall(fallback) }
    }

    private fun buildSquadContext(
        sectorTitle: String,
        objective: String,
        nodeLabel: String,
        pendingTitle: String?,
        pendingDesc: String?,
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        recentLogs: List<RadioLogEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("СЕКТОР: $sectorTitle | ЦЕЛЬ ЗАДАНИЯ: $objective | ТОЧКА: $nodeLabel")
        if (pendingTitle != null) sb.appendLine("АКТИВНАЯ ПРОБЛЕМА: $pendingTitle — $pendingDesc")
        sb.appendLine("СОСТАВ ОТРЯДА:")
        aliveSquad.forEach { op ->
            val role = OperativeRole.fromCode(op.roleName)
            val trait = TraitCatalog.byId(op.traitId)
            val armor = EquipmentCatalog.byId(op.armorItemId).name
            val wpn = EquipmentCatalog.byId(op.weaponItemId).name
            val opTraumas = traumas.filter { it.operativeId == op.id }.joinToString { it.title }
            val extra = buildList {
                if (op.partnerCallsign != null) add("Пара=${op.partnerCallsign}")
                if (op.affairWithCallsign != null) add("Измена с=${op.affairWithCallsign}")
                if (op.isPregnant) add("Беременна (отец=${op.pregnancyFatherCallsign ?: "?"}${if (op.pregnancyFromAffair) ", ИЗМЕНА" else ""})")
                if (op.isOverweight()) add("ПЕРЕГРУЗ")
                if (opTraumas.isNotBlank()) add("Состояния=[$opTraumas]")
            }.joinToString(", ")
            sb.appendLine(
                "- ${op.callsign} (${role.title}): HP=${op.hp}%, STR=${op.stress}%, " +
                    "Экип=[$armor / $wpn], Вес=${"%.1f".format(op.totalCarryKg())}/${"%.0f".format(op.maxCarryKg())}кг, " +
                    "Патр=${op.ammo}/${op.maxAmmoCap()}, Черта=«${trait.title}» (${trait.dialogueHint}), " +
                    "Долг=${op.debtCredits}CR${if (extra.isNotEmpty()) ", $extra" else ""}"
            )
        }
        val aliveIds = aliveSquad.map { it.id }.toSet()
        val relevantBonds = bonds.filter { it.operativeAId in aliveIds && it.operativeBId in aliveIds }
        if (relevantBonds.isNotEmpty()) {
            val byId = aliveSquad.associateBy { it.id }
            sb.appendLine("ОТНОШЕНИЯ:")
            relevantBonds.forEach { b ->
                val a = byId[b.operativeAId]?.callsign ?: return@forEach
                val c = byId[b.operativeBId]?.callsign ?: return@forEach
                sb.appendLine("- $a <-> $c: [${b.level}] ${b.relationTag} (${b.lastMemory})")
            }
        }
        if (recentLogs.isNotEmpty()) {
            sb.appendLine("ПОСЛЕДНИЙ ЭФИР:")
            recentLogs.reversed().takeLast(6).forEach { sb.appendLine("${it.sender}: ${it.text}") }
        }
        return sb.toString()
    }

    suspend fun processCustomOrder(
        orderText: String,
        sectorTitle: String,
        objective: String,
        nodeLabel: String,
        pendingTitle: String?,
        pendingDesc: String?,
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        recentLogs: List<RadioLogEntity>
    ): AiResult<AiOrderOutcome> = try {
        val ctx = buildSquadContext(sectorTitle, objective, nodeLabel, pendingTitle, pendingDesc, aliveSquad, bonds, traumas, recentLogs)
        val prompt = """
            $ctx

            ПРИКАЗ ДИСПЕТЧЕРА ПО РАЦИИ: «$orderText»

            Создай живую сцену (как генератор историй RimWorld) в ответ на приказ!
            Могут проявиться абсурд, страсть, ревность, травма, заражение или внезапная находка.
            Позывные строго из отряда: ${aliveSquad.joinToString { it.callsign }}.
        """.trimIndent()

        val jsonStr = runJsonWithFallback(orderPrimaryModel, orderFallbackModel, prompt)
        if (jsonStr.isBlank()) return AiResult.Failure("Пустой ответ от канала AI", true)
        val json = JSONObject(jsonStr)
        val replies = parseReplies(jsonStr, aliveSquad)
        val trauma = json.optString("triggerTraumaTitle", "").trim().takeIf { it.isNotEmpty() }
        AiResult.Success(
            AiOrderOutcome(
                replies = replies.ifEmpty { listOf(RadioReplyLine(aliveSquad.first().callsign, "Приказ принял.")) },
                outcomeSummary = json.optString("outcomeSummary", "Приказ диспетчера выполнен."),
                hpDeltaEach = json.optInt("hpDeltaEach", 0).coerceIn(-18, 12),
                stressDeltaEach = json.optInt("stressDeltaEach", 0).coerceIn(-18, 22),
                ammoDelta = json.optInt("ammoDelta", 0).coerceIn(-6, 4),
                armorDelta = json.optInt("armorDelta", 0).coerceIn(-15, 8),
                bondDelta = json.optInt("bondDelta", 0).coerceIn(-1, 1),
                creditsDelta = json.optInt("creditsDelta", 0).coerceIn(-50, 180),
                advanceNode = json.optBoolean("advanceNode", false),
                triggerTraumaTitle = trauma,
                sourceIsAi = true
            )
        )
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI order timed out", e)
        AiResult.Failure("Таймаут канала AI", true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI order failed", e)
        AiResult.Failure(formatFriendlyError(e), isTransientFailure(e))
    }

    suspend fun generateSquadBanter(
        sectorTitle: String,
        objective: String,
        nodeLabel: String,
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        recentLogs: List<RadioLogEntity>
    ): AiResult<List<RadioReplyLine>> = try {
        val ctx = buildSquadContext(sectorTitle, objective, nodeLabel, null, null, aliveSquad, bonds, traumas, recentLogs)
        val prompt = """
            $ctx

            Сгенерируй 2 короткие живые реплики события/диалога на ходу: город-планета, болезни, перегруз,
            личная драма, флирт/напряжение или чёрный юмор подулья.
            Позывные строго из отряда: ${aliveSquad.joinToString { it.callsign }}.
        """.trimIndent()
        val jsonStr = runJsonWithFallback(linesPrimaryModel, linesFallbackModel, prompt)
        if (jsonStr.isBlank()) AiResult.Failure("Пустой ответ AI", true)
        else AiResult.Success(parseReplies(jsonStr, aliveSquad))
    } catch (e: TimeoutCancellationException) {
        AiResult.Failure("Таймаут AI-канала", true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AiResult.Failure(formatFriendlyError(e), isTransientFailure(e))
    }

    suspend fun generateStatusReport(
        sectorTitle: String,
        objective: String,
        nodeLabel: String,
        pendingTitle: String?,
        pendingDesc: String?,
        aliveSquad: List<OperativeEntity>,
        bonds: List<BondEntity>,
        traumas: List<TraumaEntity>,
        recentLogs: List<RadioLogEntity>
    ): AiResult<List<RadioReplyLine>> = try {
        val ctx = buildSquadContext(sectorTitle, objective, nodeLabel, pendingTitle, pendingDesc, aliveSquad, bonds, traumas, recentLogs)
        val prompt = """
            $ctx

            Диспетчер запросил отчёт по рации. Сгенерируй 2 коротких доклада о выполнении цели,
            самочувствии, болезнях, весе рюкзаков, настроении и отношениях между людьми.
            Позывные строго из отряда: ${aliveSquad.joinToString { it.callsign }}.
        """.trimIndent()
        val jsonStr = runJsonWithFallback(linesPrimaryModel, linesFallbackModel, prompt)
        if (jsonStr.isBlank()) AiResult.Failure("Пустой ответ AI", true)
        else AiResult.Success(parseReplies(jsonStr, aliveSquad))
    } catch (e: TimeoutCancellationException) {
        AiResult.Failure("Таймаут AI-канала", true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AiResult.Failure(formatFriendlyError(e), isTransientFailure(e))
    }

    private fun formatFriendlyError(e: Exception): String {
        val raw = e.message.orEmpty().ifBlank { e.localizedMessage.orEmpty() }
        val low = raw.lowercase()
        return when {
            "app check" in low || "403" in low ->
                "Проверка App Check не пройдена (HTTP 403). Установите свежий релизный APK из GitHub Releases и проверьте интернет/VPN."
            "unable to resolve host" in low || "network" in low || "connect" in low ->
                "Нет соединения с сервером ИИ. Проверьте интернет или VPN."
            "quota" in low || "429" in low || "resource exhausted" in low ->
                "Временно превышен лимит запросов к ИИ. Попробуйте через минуту."
            raw.isNotBlank() -> raw.take(180)
            else -> "Ошибка соединения с каналом AI."
        }
    }

    suspend fun pingConnection(): AiResult<String> = try {
        val jsonStr = runJsonWithFallback(
            linesPrimaryModel,
            linesFallbackModel,
            "Ответь одной короткой репликой по рации от позывного «ЭФИР»: связь установлена."
        )
        if (jsonStr.isBlank()) AiResult.Failure("Пустой ответ от ИИ-канала", true)
        else AiResult.Success("Связь с Gemini AI активна!")
    } catch (e: TimeoutCancellationException) {
        AiResult.Failure("Таймаут ответа от ИИ (проверьте интернет).", true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI ping failed", e)
        AiResult.Failure(formatFriendlyError(e), isTransientFailure(e))
    }

    private fun parseReplies(jsonStr: String, aliveSquad: List<OperativeEntity>): List<RadioReplyLine> {
        val json = JSONObject(jsonStr)
        val arr = json.getJSONArray("replies")
        val valid = aliveSquad.map { it.callsign }.toSet()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.getJSONObject(i)
            val cs = obj.optString("callsign").ifBlank { aliveSquad.first().callsign }
            val safeCs = if (cs in valid) cs else aliveSquad.first().callsign
            val txt = obj.optString("text").trim()
            if (txt.isEmpty()) null else RadioReplyLine(safeCs, txt)
        }
    }
}
