package com.example.data

import com.example.data.db.BarracksEventEntity
import com.example.data.db.BaseStateEntity
import com.example.data.db.BeaconEntity
import com.example.data.db.BondEntity
import com.example.data.db.ChronicleEntryEntity
import com.example.data.db.EquipmentInstanceEntity
import com.example.data.db.FactionRelationEntity
import com.example.data.db.GearItemEntity
import com.example.data.db.MemorialEntity
import com.example.data.db.MissionEntity
import com.example.data.db.MissionNodeEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.OwnedEquipmentEntity
import com.example.data.db.RadioLogEntity
import com.example.data.db.RelicWeaponEntity
import com.example.data.db.SquadEntity
import com.example.data.db.TerminalDao
import com.example.data.db.TraumaEntity
import com.example.data.model.CheckTier
import com.example.data.model.ContractCatalog
import com.example.data.model.ContractTier
import com.example.data.model.EnchantRules
import com.example.data.model.EquipSlot
import com.example.data.model.EquipmentCatalog
import com.example.data.model.EspionageCatalog
import com.example.data.model.FacilityCatalog
import com.example.data.model.GearType
import com.example.data.model.LogSource
import com.example.data.model.LogType
import com.example.data.model.MissionStatus
import com.example.data.model.NodeType
import com.example.data.model.OperativeRole
import com.example.data.model.OperativeStatus
import com.example.data.model.PmcTier
import com.example.data.model.RecruitTier
import com.example.data.model.SimSpeed
import com.example.data.model.StatType
import com.example.data.model.TacticalChoice
import com.example.data.model.TraitCatalog
import com.example.domain.AiOrderOutcome
import com.example.domain.AwayRecapReport
import com.example.domain.BarracksGenerator
import com.example.domain.FactionCatalog
import com.example.domain.GameMath
import com.example.domain.GeneratedBarracksEvent
import com.example.domain.GeneratedStoryResult
import com.example.domain.LocalRadioEngine
import com.example.domain.RadioReplyLine
import com.example.domain.StoryGenerator
import com.example.domain.UpkeepCalculator
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt
import kotlin.random.Random

class GameRepository(private val dao: TerminalDao) {

    val baseState: Flow<BaseStateEntity?> = dao.observeBaseState()
    val squads: Flow<List<SquadEntity>> = dao.observeSquads()
    val operatives: Flow<List<OperativeEntity>> = dao.observeAllOperatives()
    val ownedEquipment: Flow<List<OwnedEquipmentEntity>> = dao.observeOwnedEquipment()
    val equipmentInstances: Flow<List<EquipmentInstanceEntity>> = dao.observeEquipmentInstances()
    val bonds: Flow<List<BondEntity>> = dao.observeAllBonds()
    val traumas: Flow<List<TraumaEntity>> = dao.observeAllTraumas()
    val gear: Flow<List<GearItemEntity>> = dao.observeAllGear()
    val relics: Flow<List<RelicWeaponEntity>> = dao.observeAllRelics()
    val activeBeacons: Flow<List<BeaconEntity>> = dao.observeActiveBeacons()
    val latestMission: Flow<MissionEntity?> = dao.observeLatestMission()
    val memorials: Flow<List<MemorialEntity>> = dao.observeMemorials()
    val factions: Flow<List<FactionRelationEntity>> = dao.observeFactions()
    val barracksEvents: Flow<List<BarracksEventEntity>> = dao.observeBarracksEvents()

    fun observeChronicle(opId: Long): Flow<List<ChronicleEntryEntity>> =
        dao.observeChronicle(opId)

    fun observeNodes(missionId: Long): Flow<List<MissionNodeEntity>> =
        dao.observeNodesForMission(missionId)

    fun observeLogs(missionId: Long): Flow<List<RadioLogEntity>> =
        dao.observeLogsForMission(missionId)

    suspend fun ensureSeeded() {
        if (dao.getBaseState() == null) {
            seedInitialWorld()
        } else {
            backfillInstancesIfNeeded()
            backfillSquadsIfNeeded()
        }
        backfillHiveWorldIfNeeded()
    }

    private suspend fun backfillHiveWorldIfNeeded() {
        val now = System.currentTimeMillis()
        val existingFactions = dao.getAllFactionsOnce()
        if (existingFactions.isEmpty()) {
            FactionCatalog.ALL.forEach { def ->
                dao.upsertFaction(
                    FactionRelationEntity(
                        factionId = def.id,
                        rep = def.defaultRep,
                        lastEvent = def.sectorNote
                    )
                )
            }
        }
        dao.getAllOperativesOnce().forEach { op ->
            if (dao.countChronicleForOperative(op.id) == 0) {
                addChronicle(op.id, "RECRUIT", "Поступил в штат (${op.originLabel}). Начальный позывной: «${op.callsign}».")
            }
        }
        dao.getAllSquadsOnce().forEach { sq ->
            if (sq.maxSlots > 4) {
                dao.updateSquad(sq.copy(maxSlots = 4))
            }
        }
        dao.getAllOperativesOnce().forEach { op ->
            if (op.squadId != null && (op.squadSlotIndex ?: 0) >= 4) {
                dao.updateOperative(op.copy(squadId = null, squadSlotIndex = null))
            }
        }
        dao.getBaseState()?.let { base ->
            if (base.nextUpkeepEpochMs <= 0L) {
                dao.upsertBaseState(
                    base.copy(
                        lastSeenEpochMs = if (base.lastSeenEpochMs <= 0L) now else base.lastSeenEpochMs,
                        nextUpkeepEpochMs = now + UpkeepCalculator.CYCLE_INTERVAL_MS
                    )
                )
            }
        }
    }

    suspend fun addChronicle(opId: Long, category: String, text: String) {
        dao.insertChronicle(
            ChronicleEntryEntity(
                operativeId = opId,
                timestampEpochMs = System.currentTimeMillis(),
                category = category,
                text = text
            )
        )
    }

    suspend fun adjustFactionRep(factionId: String, delta: Int, reason: String) {
        val def = FactionCatalog.byId(factionId)
        val cur = dao.getFaction(factionId) ?: FactionRelationEntity(def.id, def.defaultRep, def.sectorNote)
        val nextRep = (cur.rep + delta).coerceIn(-100, 100)
        dao.upsertFaction(cur.copy(rep = nextRep, lastEvent = reason))
    }

    private suspend fun applyBarracksEvent(ev: GeneratedBarracksEvent): BarracksEventEntity {
        val now = System.currentTimeMillis()
        val entity = BarracksEventEntity(
            timestampEpochMs = now,
            title = ev.title,
            description = ev.description,
            severity = ev.severity
        )
        dao.insertBarracksEvent(entity)
        ev.hpDeltaMap.forEach { (opId, dHp) ->
            dao.getOperative(opId)?.let { op ->
                dao.updateOperative(op.copy(hp = (op.hp + dHp).coerceIn(1, op.maxHp)))
            }
        }
        ev.stressDeltaMap.forEach { (opId, dStr) ->
            dao.getOperative(opId)?.let { op ->
                dao.updateOperative(op.copy(stress = (op.stress + dStr).coerceIn(0, 100)))
            }
        }
        ev.affairPair?.let { (aId, bId) ->
            val a = dao.getOperative(aId)
            val b = dao.getOperative(bId)
            if (a != null && b != null) {
                dao.updateOperative(a.copy(affairWithCallsign = b.callsign))
                dao.updateOperative(b.copy(affairWithCallsign = a.callsign))
            }
        }
        ev.chronicleEntries.forEach { (opId, text) -> addChronicle(opId, "BARRACKS", text) }
        if (ev.creditsDelta != 0) {
            dao.getBaseState()?.let { b ->
                dao.upsertBaseState(b.copy(credits = (b.credits + ev.creditsDelta).coerceAtLeast(0)))
            }
        }
        return entity
    }

    suspend fun triggerRandomBarracksEvent(): BarracksEventEntity? {
        val base = dao.getBaseState() ?: return null
        val living = dao.getAllOperativesOnce().filter { it.statusName != OperativeStatus.DEAD.name }
        val squads = dao.getAllSquadsOnce()
        val ev = BarracksGenerator.generate(living, squads, base.unpaidUpkeepCycles) ?: return null
        return applyBarracksEvent(ev)
    }

    suspend fun processUpkeepIfDue(now: Long = System.currentTimeMillis()): Pair<Int, Int>? {
        val base = dao.getBaseState() ?: return null
        if (base.nextUpkeepEpochMs <= 0L || now < base.nextUpkeepEpochMs) return null
        val living = dao.getAllOperativesOnce().filter { it.statusName != OperativeStatus.DEAD.name }
        val squads = dao.getAllSquadsOnce()
        val breakdown = UpkeepCalculator.calculate(base, living.size, squads.size)
        val cyclesDue = (((now - base.nextUpkeepEpochMs) / UpkeepCalculator.CYCLE_INTERVAL_MS).toInt() + 1).coerceIn(1, 12)
        var credits = base.credits
        var paidTotal = 0
        var unpaid = base.unpaidUpkeepCycles
        repeat(cyclesDue) {
            if (credits >= breakdown.total) {
                credits -= breakdown.total
                paidTotal += breakdown.total
                unpaid = 0
            } else {
                unpaid += 1
            }
        }
        dao.upsertBaseState(
            base.copy(
                credits = credits,
                unpaidUpkeepCycles = unpaid,
                totalUpkeepPaid = base.totalUpkeepPaid + paidTotal,
                nextUpkeepEpochMs = now + UpkeepCalculator.CYCLE_INTERVAL_MS
            )
        )
        if (unpaid > 0) {
            dao.insertBarracksEvent(
                BarracksEventEntity(
                    timestampEpochMs = now,
                    title = "НЕУПЛАТА СОДЕРЖАНИЯ (цикл #$unpaid)",
                    description = "Нужно ${breakdown.total} CR на койки, пайки, фильтры и зарплаты! Бойцы злятся, растёт риск бунта.",
                    severity = "ALERT"
                )
            )
            living.forEach { op ->
                dao.updateOperative(op.copy(stress = (op.stress + 6 + unpaid * 3).coerceAtMost(100)))
            }
        } else if (paidTotal > 0) {
            dao.insertBarracksEvent(
                BarracksEventEntity(
                    timestampEpochMs = now,
                    title = "РАСХОДЫ БАЗЫ ОПЛАЧЕНЫ",
                    description = "Списано $paidTotal CR (койки, свет, пайки, фильтры воздуха и жалование ${living.size} чел.).",
                    severity = "INFO"
                )
            )
        }
        return paidTotal to unpaid
    }

    suspend fun markPlayerSeenNow() {
        val base = dao.getBaseState() ?: return
        dao.upsertBaseState(base.copy(lastSeenEpochMs = System.currentTimeMillis()))
    }

    /**
     * Тамагочи-сводка «пока тебя не было» при возвращении в игру спустя >= 3 минуты.
     */
    suspend fun processOfflineElapsedAndGetRecap(): AwayRecapReport? {
        val base = dao.getBaseState() ?: return null
        val now = System.currentTimeMillis()
        if (base.lastSeenEpochMs <= 0L) {
            dao.upsertBaseState(base.copy(lastSeenEpochMs = now))
            return null
        }
        val elapsedMs = now - base.lastSeenEpochMs
        val elapsedMin = (elapsedMs / 60_000L).toInt()
        if (elapsedMin < 3) {
            dao.upsertBaseState(base.copy(lastSeenEpochMs = now))
            return null
        }

        val wokeUp = mutableListOf<String>()
        val living = dao.getAllOperativesOnce().filter { it.statusName != OperativeStatus.DEAD.name }
        living.forEach { op ->
            if (op.statusName == OperativeStatus.RESTING.name) {
                val drop = elapsedMin * (if (op.hasTrait("enduring")) 8 else if (op.hasTrait("insomniac")) 3 else 6)
                val newFat = (op.fatigue - drop).coerceAtLeast(0)
                val newHp = (op.hp + elapsedMin * 3).coerceAtMost(op.maxHp)
                val newStr = (op.stress - elapsedMin * 2).coerceAtLeast(0)
                val done = newFat <= 12 || now >= op.restUntilEpochMs
                dao.updateOperative(
                    op.copy(
                        fatigue = newFat,
                        hp = newHp,
                        stress = newStr,
                        statusName = if (done) OperativeStatus.READY.name else OperativeStatus.RESTING.name,
                        restUntilEpochMs = if (done) 0L else op.restUntilEpochMs
                    )
                )
                if (done) wokeUp.add(op.callsign)
            } else if (op.fatigue > 0) {
                dao.updateOperative(op.copy(fatigue = (op.fatigue - elapsedMin * 2).coerceAtLeast(0)))
            }
        }

        val upkeepRes = processUpkeepIfDue(now)
        val paid = upkeepRes?.first ?: 0
        val unpaid = upkeepRes?.second ?: (dao.getBaseState()?.unpaidUpkeepCycles ?: 0)

        val headlines = mutableListOf<String>()
        val barracksCount = (elapsedMin / 12).coerceIn(1, 3)
        repeat(barracksCount) {
            triggerRandomBarracksEvent()?.let { ev ->
                headlines.add("${ev.title}: ${ev.description}")
            }
        }

        dao.getBaseState()?.let { fresh ->
            dao.upsertBaseState(fresh.copy(lastSeenEpochMs = now))
        }

        return AwayRecapReport(
            awayMinutes = elapsedMin,
            wokeUpCallsigns = wokeUp,
            upkeepPaid = paid,
            unpaidCycles = unpaid,
            headlines = headlines
        )
    }

    private suspend fun backfillSquadsIfNeeded() {
        val existingSquads = dao.getAllSquadsOnce()
        if (existingSquads.isNotEmpty()) return
        val sqId = dao.insertSquad(SquadEntity(slotIndex = 0, name = "Бригада «Пепел»", maxSlots = 4))
        val living = dao.getAllOperativesOnce().filter { it.statusName != OperativeStatus.DEAD.name }
        living.take(4).forEachIndexed { idx, op ->
            val pKey = when {
                op.portraitKey != "veteran" -> op.portraitKey
                op.roleName == OperativeRole.MEDIC.name -> "medic"
                op.roleName == OperativeRole.ASSAULT.name -> "assault"
                op.roleName == OperativeRole.SCOUT.name -> "scout"
                else -> "veteran"
            }
            val csv = op.traitIdsCsv.ifBlank {
                val extra = TraitCatalog.ALL.firstOrNull { it.isNegative && it.id != op.traitId }?.id ?: "weak_heart"
                "${op.traitId},$extra"
            }
            dao.updateOperative(op.copy(squadId = sqId, squadSlotIndex = idx, portraitKey = pKey, traitIdsCsv = csv))
        }
    }

    private suspend fun backfillInstancesIfNeeded() {
        val existing = dao.getAllEquipmentInstancesOnce()
        if (existing.isNotEmpty()) return
        val ops = dao.getAllOperativesOnce()
        for (op in ops) {
            var upd = op
            if (op.armorItemId != "armor_rags" && op.armorInstanceId == null) {
                val id = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = op.armorItemId, assignedOperativeId = op.id))
                upd = upd.copy(armorInstanceId = id)
            }
            if (op.weaponItemId != "wpn_pipe" && op.weaponInstanceId == null) {
                val id = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = op.weaponItemId, assignedOperativeId = op.id))
                upd = upd.copy(weaponInstanceId = id)
            }
            if (op.toolItemId != "tool_crowbar" && op.toolInstanceId == null) {
                val id = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = op.toolItemId, assignedOperativeId = op.id))
                upd = upd.copy(toolInstanceId = id)
            }
            if (upd != op) dao.updateOperative(upd)
        }
        // Не выдавать дубликаты за уже экипированные стартовые вещи — на склад кладутся только излишки
        val spareTorch = dao.getOwnedEquipment("tool_torch")
        if (spareTorch != null && spareTorch.quantity > 0 && ops.none { it.toolItemId == "tool_torch" }) {
            dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "tool_torch"))
        }
    }

    private suspend fun seedInitialWorld() {
        val now = System.currentTimeMillis()

        // Базовый инвентарь снаряжения на складе
        dao.upsertOwnedEquipment(OwnedEquipmentEntity("armor_overalls", 2))
        dao.upsertOwnedEquipment(OwnedEquipmentEntity("armor_kevlar", 1))
        dao.upsertOwnedEquipment(OwnedEquipmentEntity("wpn_smg", 2))
        dao.upsertOwnedEquipment(OwnedEquipmentEntity("tool_torch", 1))

        val lostRelicId = dao.insertRelic(
            RelicWeaponEntity(
                name = "АКМ-И «Пепел»",
                formerOwnerCallsign = "ВОРОН",
                bonusStatText = "+14% к бою, мораль отряда",
                bonusPercent = 14,
                locationStatus = "LOST_BEACON",
                sectorId = "vent_b4"
            )
        )
        val spareRelicId = dao.insertRelic(
            RelicWeaponEntity(
                name = "Резак «Крот-4»",
                formerOwnerCallsign = "ШТЫК",
                bonusStatText = "+12% к технике и взломам",
                bonusPercent = 12,
                locationStatus = "EQUIPPED",
                sectorId = null
            )
        )

        dao.insertBeacon(
            BeaconEntity(
                sectorId = "vent_b4",
                fallenCallsign = "ВОРОН",
                fallenRole = "ШТР",
                relicId = lostRelicId,
                creditsLoot = 240,
                recovered = false
            )
        )

        val squad1Id = dao.insertSquad(SquadEntity(slotIndex = 0, name = "Бригада «Пепел»", maxSlots = 4))

        val morzhArmor = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "armor_overalls", durability = 92, missionsSurvived = 3))
        val morzhWpn = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "wpn_smg", enchantLevel = 1, durability = 88, missionsSurvived = 3, customName = "ПП «Старый»"))
        val morzhTool = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "tool_torch", durability = 95, missionsSurvived = 2))

        val morzhId = dao.insertOperative(
            OperativeEntity(
                callsign = "МОРЖ",
                fullName = "Виктор Громов",
                roleName = OperativeRole.ENGINEER.name,
                combat = 4, tech = 8, med = 5, recon = 5, will = 6,
                hp = 92, stress = 22, armor = 82, ammo = 14,
                debtCredits = 340,
                motivation = "Выкупить контракт дочери с нижних печей",
                habit = "Крутит латунную гайку на пальце",
                traitId = "smoker",
                traitIdsCsv = "smoker,enduring",
                statusName = OperativeStatus.DEPLOYED.name,
                missionsCompleted = 3,
                equippedRelicId = spareRelicId,
                armorItemId = "armor_overalls",
                weaponItemId = "wpn_smg",
                toolItemId = "tool_torch",
                armorInstanceId = morzhArmor,
                weaponInstanceId = morzhWpn,
                toolInstanceId = morzhTool,
                weaponEnchant = 1,
                armorDurability = 92,
                weaponDurability = 88,
                toolDurability = 95,
                partnerCallsign = "ЛИСА",
                originLabel = "Подулей, ярус 4",
                squadId = squad1Id,
                squadSlotIndex = 0,
                fatigue = 24,
                age = 41,
                heightCm = 181,
                weightKg = 86,
                appearanceNote = "Широкоплечий, прокуренные усы, ожог на кисти",
                callsignOrigin = "Однажды застрял в проруби крио-трубы и вышел оттуда с сосульками на усах",
                portraitKey = "veteran"
            )
        )
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = morzhArmor, defId = "armor_overalls", durability = 92, assignedOperativeId = morzhId, missionsSurvived = 3))
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = morzhWpn, defId = "wpn_smg", enchantLevel = 1, durability = 88, assignedOperativeId = morzhId, missionsSurvived = 3, customName = "ПП «Старый»"))
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = morzhTool, defId = "tool_torch", durability = 95, assignedOperativeId = morzhId, missionsSurvived = 2))

        val lisaArmor = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "armor_overalls", durability = 90, missionsSurvived = 2))
        val lisaTool = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "tool_bioscan", durability = 94, missionsSurvived = 2))
        val lisaId = dao.insertOperative(
            OperativeEntity(
                callsign = "ЛИСА",
                fullName = "Алина Савина",
                roleName = OperativeRole.MEDIC.name,
                combat = 4, tech = 6, med = 8, recon = 6, will = 6,
                hp = 88, stress = 38, armor = 76, ammo = 12,
                debtCredits = 190,
                motivation = "Забрать долг за брата и увидеть небо хоть раз",
                habit = "Проверяет пульс каждые десять минут",
                traitId = "passionate",
                traitIdsCsv = "passionate,busty_notice,insomniac",
                statusName = OperativeStatus.DEPLOYED.name,
                missionsCompleted = 2,
                armorItemId = "armor_overalls",
                weaponItemId = "wpn_pipe",
                toolItemId = "tool_bioscan",
                armorInstanceId = lisaArmor,
                toolInstanceId = lisaTool,
                armorDurability = 90,
                toolDurability = 94,
                partnerCallsign = "МОРЖ",
                originLabel = "Подулей, ярус 2",
                squadId = squad1Id,
                squadSlotIndex = 1,
                fatigue = 28,
                age = 26,
                heightCm = 167,
                weightKg = 61,
                appearanceNote = "Резкий взгляд, заметная фигура, тёмный хвост",
                callsignOrigin = "Выскользнула из оцепления инквизиции по узкому жёлобу, как лиса",
                portraitKey = "medic"
            )
        )
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = lisaArmor, defId = "armor_overalls", durability = 90, assignedOperativeId = lisaId, missionsSurvived = 2))
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = lisaTool, defId = "tool_bioscan", durability = 94, assignedOperativeId = lisaId, missionsSurvived = 2))

        val kabanArmor = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "armor_kevlar", enchantLevel = 2, durability = 86, missionsSurvived = 4))
        val kabanWpn = dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "wpn_smg", durability = 85, missionsSurvived = 3))
        val kabanId = dao.insertOperative(
            OperativeEntity(
                callsign = "КАБАН",
                fullName = "Игорь Дрозд",
                roleName = OperativeRole.ASSAULT.name,
                combat = 8, tech = 3, med = 4, recon = 5, will = 6,
                hp = 96, stress = 29, armor = 90, ammo = 18,
                debtCredits = 520,
                motivation = "Скрывается от инквизиции цехов",
                habit = "Щёлкает затвором перед шлюзами",
                traitId = "debtor",
                traitIdsCsv = "debtor,sharpshooter,boozer",
                statusName = OperativeStatus.DEPLOYED.name,
                missionsCompleted = 4,
                armorItemId = "armor_kevlar",
                weaponItemId = "wpn_smg",
                toolItemId = "tool_crowbar",
                armorInstanceId = kabanArmor,
                weaponInstanceId = kabanWpn,
                armorEnchant = 2,
                armorDurability = 86,
                weaponDurability = 85,
                originLabel = "Шлаковый пояс",
                squadId = squad1Id,
                squadSlotIndex = 2,
                fatigue = 20,
                age = 34,
                heightCm = 188,
                weightKg = 102,
                appearanceNote = "Шрам через бровь, бычья шея, сломанный нос",
                callsignOrigin = "Прёт напролом сквозь баррикады и храпит так, что дрожат лампы",
                portraitKey = "assault"
            )
        )
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = kabanArmor, defId = "armor_kevlar", enchantLevel = 2, durability = 86, assignedOperativeId = kabanId, missionsSurvived = 4))
        dao.updateEquipmentInstance(EquipmentInstanceEntity(id = kabanWpn, defId = "wpn_smg", durability = 85, assignedOperativeId = kabanId, missionsSurvived = 3))

        val tenId = dao.insertOperative(
            OperativeEntity(
                callsign = "ТЕНЬ",
                fullName = "Олег Никулин",
                roleName = OperativeRole.SCOUT.name,
                combat = 5, tech = 5, med = 3, recon = 8, will = 7,
                hp = 78, stress = 46, armor = 65, ammo = 11,
                debtCredits = 110,
                motivation = "Ищет следы пропавшей экспедиции «Омега»",
                habit = "Не выключает запись с диктофона",
                traitId = "paranoid",
                traitIdsCsv = "paranoid,hard_of_hearing,iron_stomach",
                statusName = OperativeStatus.READY.name,
                missionsCompleted = 2,
                armorItemId = "armor_rags",
                weaponItemId = "wpn_pipe",
                toolItemId = "tool_crowbar",
                originLabel = "Дно улья, ярус 0",
                squadId = squad1Id,
                squadSlotIndex = 3,
                fatigue = 12,
                age = 24,
                heightCm = 171,
                weightKg = 64,
                appearanceNote = "Худой, тёмные круги под глазами, капюшон с очками",
                callsignOrigin = "Просидел сутки в вентиляции без звука, даже свои забыли, что он рядом",
                portraitKey = "scout"
            )
        )
        // Один запасной предмет на складе — чтобы Склад сразу ощущался живым
        dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = "armor_overalls", durability = 100))

        dao.insertBond(BondEntity(operativeAId = morzhId, operativeBId = lisaId, level = 2, lastMemory = "Провели ночь вместе в техблоке после шлюза К-1", relationTag = "ПАРА"))
        dao.insertBond(BondEntity(operativeAId = morzhId, operativeBId = kabanId, level = 1, lastMemory = "Делили фильтр воды на переходе"))
        dao.insertBond(BondEntity(operativeAId = lisaId, operativeBId = kabanId, level = 0, lastMemory = "Странное напряжение после пьянки в ангаре", relationTag = "РОМАН"))
        dao.insertBond(BondEntity(operativeAId = kabanId, operativeBId = tenId, level = 1, lastMemory = "Прикрывал отход в темноте"))

        dao.insertTrauma(
            TraumaEntity(
                operativeId = tenId,
                title = "Бессонница",
                kind = "PTSD",
                description = "Просыпается от белого шума рации и чужих шагов.",
                statPenaltyText = "-6% ко всем проверкам",
                checkPenalty = 6,
                healCost = 150
            )
        )

        dao.upsertGear(GearItemEntity(GearType.MEDKIT.name, 2))
        dao.upsertGear(GearItemEntity(GearType.ANTIBIOTIC.name, 1))
        dao.upsertGear(GearItemEntity(GearType.REPAIR_KIT.name, 2))
        dao.upsertGear(GearItemEntity(GearType.FLARE.name, 2))
        dao.upsertGear(GearItemEntity(GearType.STIMPACK.name, 2))
        dao.upsertGear(GearItemEntity(GearType.AMMO_BOX.name, 1))
        dao.upsertGear(GearItemEntity(GearType.DECRYPTOR.name, 1))

        dao.insertMemorial(
            MemorialEntity(
                callsign = "ВОРОН",
                fullName = "Сергей Ковалёв",
                roleCode = "ШТР",
                sectorTitle = "Вентиляция-Б4",
                missionsCount = 7,
                causeOfDeath = "Разрыв гермопереборки и засада",
                lastWords = "«Не лезьте за мной, шлюз заклинило. Берегите Лису...»",
                mournersCsv = "МОРЖ, ЛИСА",
                relicId = lostRelicId,
                relicName = "АКМ-И «Пепел»",
                relicStatus = "LOST",
                diedAtEpochMs = now - 86_400_000L * 2
            )
        )

        val starterContract = ContractCatalog.byId("vent_b4")
        val missionId = dao.insertMission(
            MissionEntity(
                contractId = starterContract.id,
                sectorTitle = starterContract.title,
                frequencyMhz = starterContract.frequencyMhz,
                statusName = MissionStatus.EN_ROUTE.name,
                squadIdsCsv = "$morzhId,$lisaId,$kabanId",
                currentNodeIndex = 1,
                totalNodes = 10,
                lootCredits = 90,
                startedAtEpochMs = now - 18 * 60_000L,
                lastTickEpochMs = now,
                nextEventEpochMs = now + SimSpeed.REALTIME.tickIntervalMs,
                objectiveText = starterContract.objective,
                clientName = starterContract.clientName,
                contractTierLabel = starterContract.tier.label,
                isAutonomous = false
            )
        )
        dao.insertNodes(buildNodesForContract(missionId, "vent_b4", hasBeacon = true).mapIndexed { idx, n -> n.copy(visited = idx <= 1) })

        dao.insertLog(RadioLogEntity(missionId = missionId, timestampEpochMs = now - 130_000L, sender = "СИСТ", text = "ЦЕЛЬ: ${starterContract.objective} ЗАКАЗЧИК: ${starterContract.clientName}. Расчётное время рейса туда и обратно: ~3 часа.", logTypeName = LogType.SYSTEM.name, sourceName = LogSource.SYSTEM.name))
        dao.insertLog(RadioLogEntity(missionId = missionId, timestampEpochMs = now - 92_000L, sender = "МОРЖ", text = "Спустились ниже 4-го яруса. Неба здесь никто триста лет не видел — одна ржавчина и плесень.", logTypeName = LogType.BANTER.name, sourceName = LogSource.LOCAL.name))
        dao.insertLog(RadioLogEntity(missionId = missionId, timestampEpochMs = now - 54_000L, sender = "КАБАН", text = "ЛИСА, ты опять на меня так смотришь? МОРЖ сейчас оборачиваться начнёт.", logTypeName = LogType.STORY_ROMANCE.name, sourceName = LogSource.LOCAL.name))
        dao.insertLog(RadioLogEntity(missionId = missionId, timestampEpochMs = now - 25_000L, sender = "ЛИСА", text = "Закрой рот, работаем. Маяк Ворона где-то впереди.", logTypeName = LogType.BANTER.name, sourceName = LogSource.LOCAL.name))

        dao.upsertBaseState(BaseStateEntity(id = 1, activeMissionId = missionId))
    }

    private fun buildNodesForContract(missionId: Long, contractId: String, hasBeacon: Boolean): List<MissionNodeEntity> {
        val types = listOf(
            NodeType.AIRLOCK to "Выход с базы",
            NodeType.TUNNEL to "Дорога к цели: переходы",
            NodeType.HAZARD to "Дорога к цели: кордон",
            if (hasBeacon) NodeType.BEACON to "Маяк тела" else NodeType.ANOMALY to "Промзона",
            NodeType.HAZARD to "Подступы к сектору",
            NodeType.TARGET to "Цель сектора",
            NodeType.HAZARD to "Отход от цели",
            NodeType.TUNNEL to "Обратный путь: коллектор",
            NodeType.TUNNEL to "Обратный путь: подъём",
            NodeType.EVAC to "Эвак-шлюз базы"
        )
        return types.mapIndexed { idx, (type, label) ->
            MissionNodeEntity(
                missionId = missionId,
                indexOrder = idx,
                nodeTypeName = type.name,
                label = "$label (${contractId.takeLast(2).uppercase()})",
                hasBeacon = hasBeacon && idx == 3,
                visited = idx == 0
            )
        }
    }

    suspend fun toggleHoldOrder(): Boolean? {
        val base = dao.getBaseState() ?: return null
        val next = !base.holdOrderEnabled
        dao.upsertBaseState(base.copy(holdOrderEnabled = next))
        return next
    }

    suspend fun toggleAutoContracts() {
        val base = dao.getBaseState() ?: return
        dao.upsertBaseState(base.copy(autoContractsEnabled = !base.autoContractsEnabled))
    }

    suspend fun selectContract(contractId: String) {
        val base = dao.getBaseState() ?: return
        dao.upsertBaseState(base.copy(selectedContractId = contractId))
    }

    suspend fun createSquad(name: String): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val pmc = PmcTier.forRep(base.reputation)
        val squads = dao.getAllSquadsOnce()
        if (squads.size >= pmc.maxActiveSquads) {
            return "Лимит отрядов для «${pmc.title}»: ${pmc.maxActiveSquads}. Растите репутацию ЧВК!"
        }
        val usedIndices = squads.map { it.slotIndex }.toSet()
        val nextIdx = (0..2).firstOrNull { it !in usedIndices } ?: squads.size
        val cleanName = name.trim().ifBlank { "Отряд-${nextIdx + 1}" }.take(26)
        dao.insertSquad(SquadEntity(slotIndex = nextIdx, name = cleanName, maxSlots = 4))
        return "Создан отряд «$cleanName» (4 слота)"
    }

    suspend fun renameSquad(squadId: Long, newName: String): String {
        val sq = dao.getSquad(squadId) ?: return "Отряд не найден"
        val clean = newName.trim().take(26)
        if (clean.isEmpty()) return "Введите название отряда"
        dao.updateSquad(sq.copy(name = clean))
        return "Отряд переименован в «$clean»"
    }

    suspend fun assignOperativeToSquadSlot(opId: Long, squadId: Long, slotIndex: Int): String {
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        if (op.statusName == OperativeStatus.DEAD.name) return "Боец погиб"
        if (op.statusName == OperativeStatus.DEPLOYED.name) return "Сначала дождитесь возврата с вылазки!"
        val sq = dao.getSquad(squadId) ?: return "Отряд не найден"
        val allOps = dao.getAllOperativesOnce()
        // Освободить слот, если там уже кто-то сидел
        allOps.firstOrNull { it.squadId == squadId && it.squadSlotIndex == slotIndex && it.id != opId }?.let { prev ->
            dao.updateOperative(prev.copy(squadId = null, squadSlotIndex = null))
        }
        dao.updateOperative(op.copy(squadId = squadId, squadSlotIndex = slotIndex.coerceIn(0, 3)))
        return "${op.callsign} назначен в «${sq.name}» (слот ${slotIndex + 1})"
    }

    suspend fun removeOperativeFromSquad(opId: Long): String {
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        if (op.statusName == OperativeStatus.DEPLOYED.name) return "Боец сейчас на вылазке!"
        dao.updateOperative(op.copy(squadId = null, squadSlotIndex = null))
        return "${op.callsign} переведён в резерв штаба"
    }

    suspend fun wakeOperativeFromRest(opId: Long): String {
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        if (op.statusName != OperativeStatus.RESTING.name) return "${op.callsign} не спит"
        dao.updateOperative(
            op.copy(
                statusName = OperativeStatus.READY.name,
                restUntilEpochMs = 0L,
                stress = (op.stress + 14).coerceAtMost(100)
            )
        )
        return "${op.callsign} поднят по тревоге без сна (стресс +14, усталость ${op.fatigue}%)!"
    }

    suspend fun markContractsSeen(ids: List<String>) {
        if (ids.isEmpty()) return
        val base = dao.getBaseState() ?: return
        val updated = (base.seenContracts() + ids).joinToString(",")
        if (updated != base.seenContractIdsCsv) {
            dao.upsertBaseState(base.copy(seenContractIdsCsv = updated))
        }
    }

    /**
     * Реалистичный сон и восстановление усталости на базе (эффект сурового тамагочи).
     */
    suspend fun tickRestAndFatigue() {
        val now = System.currentTimeMillis()
        val ops = dao.getAllOperativesOnce().filter { it.statusName != OperativeStatus.DEAD.name }
        for (op in ops) {
            if (op.statusName == OperativeStatus.RESTING.name) {
                val baseDrop = when {
                    op.hasTrait("enduring") -> 6
                    op.hasTrait("insomniac") -> 2
                    else -> 4
                }
                val newFatigue = (op.fatigue - baseDrop).coerceAtLeast(0)
                val newHp = (op.hp + 2).coerceAtMost(op.maxHp)
                val newStress = (op.stress - 2).coerceAtLeast(0)
                val rested = newFatigue <= 12 && now >= op.restUntilEpochMs
                dao.updateOperative(
                    op.copy(
                        fatigue = newFatigue,
                        hp = newHp,
                        stress = newStress,
                        statusName = if (rested) OperativeStatus.READY.name else OperativeStatus.RESTING.name,
                        restUntilEpochMs = if (rested) 0L else op.restUntilEpochMs
                    )
                )
            } else if (op.statusName == OperativeStatus.READY.name && op.fatigue > 0) {
                dao.updateOperative(op.copy(fatigue = (op.fatigue - 1).coerceAtLeast(0)))
            }
        }
    }

    suspend fun launchMission(
        contractId: String,
        selectedIds: List<Long>,
        isAutonomous: Boolean = false,
        stepIntervalMs: Long = SimSpeed.REALTIME.tickIntervalMs
    ): Long? {
        if (selectedIds.isEmpty()) return null
        val base = dao.getBaseState() ?: return null
        val contract = ContractCatalog.byId(contractId)
        val hasBeacon = dao.getActiveBeaconsForSector(contractId).isNotEmpty()
        val now = System.currentTimeMillis()

        val ops = dao.getOperativesByIds(selectedIds).filter {
            it.statusName == OperativeStatus.READY.name || (!isAutonomous && it.statusName == OperativeStatus.RESTING.name)
        }
        if (ops.isEmpty()) return null
        ops.forEach {
            val forcedStress = if (it.statusName == OperativeStatus.RESTING.name) 14 else 0
            dao.updateOperative(it.copy(statusName = OperativeStatus.DEPLOYED.name, restUntilEpochMs = 0L, stress = (it.stress + forcedStress).coerceAtMost(100)))
        }

        val missionId = dao.insertMission(
            MissionEntity(
                contractId = contractId,
                sectorTitle = contract.title,
                frequencyMhz = contract.frequencyMhz,
                statusName = MissionStatus.EN_ROUTE.name,
                squadIdsCsv = ops.joinToString(",") { it.id.toString() },
                currentNodeIndex = 0,
                totalNodes = 10,
                lootCredits = 0,
                startedAtEpochMs = now,
                lastTickEpochMs = now,
                nextEventEpochMs = now + stepIntervalMs.coerceAtMost(SimSpeed.REALTIME.tickIntervalMs),
                objectiveText = contract.objective,
                clientName = contract.clientName,
                contractTierLabel = contract.tier.label,
                isAutonomous = isAutonomous
            )
        )
        dao.insertNodes(buildNodesForContract(missionId, contractId, hasBeacon))
        val prefix = if (isAutonomous) "АВТО-ВЫХОД (ОТРЯД ОТДОХНУЛ И ВЗЯЛ ЗАКАЗ): " else ""
        dao.insertLog(
            RadioLogEntity(
                missionId = missionId,
                timestampEpochMs = now,
                sender = "СИСТ",
                text = "${prefix}РЕЙС #${base.flightNumber + 1} // ${contract.title.uppercase()} [${contract.tier.label}]. ЦЕЛЬ: ${contract.objective} ОТРЯД: ${ops.joinToString { it.callsign }}." +
                    if (hasBeacon) " [!] МАЯК ТЕЛА АКТИВЕН." else "",
                logTypeName = LogType.SYSTEM.name,
                sourceName = if (isAutonomous) LogSource.AUTO.name else LogSource.SYSTEM.name
            )
        )
        dao.upsertBaseState(
            base.copy(
                flightNumber = base.flightNumber + 1,
                selectedContractId = contractId,
                activeMissionId = missionId
            )
        )
        return missionId
    }

    /**
     * Автономный выход: СТРОГО только уже созданный игроком отряд,
     * без добавления случайных людей, и ТОЛЬКО когда весь состав отдохнул!
     */
    suspend fun maybeLaunchAutonomousMission(): Boolean {
        val base = dao.getBaseState() ?: return false
        if (base.holdOrderEnabled || !base.autoContractsEnabled) return false
        val squads = dao.getAllSquadsOnce()
        val allOps = dao.getAllOperativesOnce()
        for (sq in squads) {
            val members = allOps.filter { it.squadId == sq.id && it.statusName != OperativeStatus.DEAD.name }
            if (members.isEmpty()) continue
            val allRested = members.all { it.statusName == OperativeStatus.READY.name && it.fatigue < 35 && it.hp >= 50 }
            if (!allRested) continue
            val streetContracts = ContractCatalog.ALL.filter { it.tier == ContractTier.STREET }
            val chosen = streetContracts.random()
            return launchMission(chosen.id, members.map { it.id }, isAutonomous = true) != null
        }
        return false
    }

    suspend fun recruitFromTier(tier: RecruitTier): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val pmc = PmcTier.forRep(base.reputation)
        val livingCount = dao.getAllOperativesOnce().count { it.statusName != OperativeStatus.DEAD.name }
        if (livingCount >= pmc.maxRosterCap) {
            return "Лимит личного состава для «${pmc.title}»: ${pmc.maxRosterCap} чел. Повышайте ранг ЧВК!"
        }
        if (base.credits < tier.cost) return "Недостаточно кредитов (нужно ${tier.cost} CR)"
        val existingCallsigns = dao.getAllOperativesOnce().map { it.callsign }.toSet()
        val names = listOf("Максим Орлов", "Дарья Волкова", "Роман Соболев", "Елена Крылова", "Денис Морозов", "Нина Павлова", "Артём Зуев", "Кира Мельник", "Семён Крутов", "Павел Грязнов", "Вера Ткачёва")
        val fullName = names.random()
        val surnameCall = fullName.substringAfter(" ").uppercase()
        val callsign = if (surnameCall !in existingCallsigns) surnameCall else "РЕЗ-${Random.nextInt(10, 99)}"
        val role = OperativeRole.entries.random()
        val rolledTraits = TraitCatalog.rollInitialTraits()
        val primaryTrait = rolledTraits.first()
        val traitCsv = rolledTraits.joinToString(",") { it.id }
        val portrait = when (role) {
            OperativeRole.MEDIC -> "medic"
            OperativeRole.ASSAULT -> "assault"
            OperativeRole.SCOUT -> "scout"
            else -> listOf("veteran", "scout", "assault").random()
        }
        val age = Random.nextInt(19, 49)
        val heightCm = Random.nextInt(158, 194)
        val weightKg = Random.nextInt(52, 108)
        val appearances = listOf(
            "Глубокий шрам через щёку, тяжёлый взгляд",
            "Тощий, жёлтые от табака пальцы",
            "Плотное телосложение, тату цеха №4",
            "Заметный бюст, вечно злая на напарников",
            "Кривой нос, грязная повязка на запястье",
            "Короткий ёжик, дёргающееся веко"
        )

        val (minS, maxS, armorId, wpnId, debtRange, origin) = when (tier) {
            RecruitTier.UNDERHIVE -> RecruitProfile(2, 5, "armor_rags", "wpn_pipe", 420..880, "Дно улья, ярус 0")
            RecruitTier.SECTOR -> RecruitProfile(3, 7, "armor_overalls", "wpn_smg", 180..480, "Жилые блоки, ярус 8")
            RecruitTier.SYNDICATE -> RecruitProfile(5, 9, "armor_kevlar", "wpn_carbine", 90..260, "Корп-резерв, ярус 22")
        }
        fun stat(isMain: Boolean) = if (isMain) (maxS + 1).coerceAtMost(9) else Random.nextInt(minS, maxS + 1)

        val opId = dao.insertOperative(
            OperativeEntity(
                callsign = callsign,
                fullName = fullName,
                roleName = role.name,
                combat = stat(role == OperativeRole.ASSAULT),
                tech = stat(role == OperativeRole.ENGINEER),
                med = stat(role == OperativeRole.MEDIC),
                recon = stat(role == OperativeRole.SCOUT),
                will = stat(role == OperativeRole.COMMS),
                hp = if (tier == RecruitTier.UNDERHIVE) Random.nextInt(65, 92) else 100,
                stress = if (tier == RecruitTier.UNDERHIVE) Random.nextInt(18, 36) else Random.nextInt(6, 18),
                armor = if (tier == RecruitTier.UNDERHIVE) 55 else 88,
                ammo = if (tier == RecruitTier.UNDERHIVE) 8 else 14,
                debtCredits = debtRange.random(),
                motivation = if (tier == RecruitTier.UNDERHIVE) "Готов умереть за миску чистой воды" else "Пытается вырваться в верхний ярус",
                habit = listOf("Напевает старую песню шахтёров", "Дрожит от яркого света", "Дважды пересчитывает патроны", "Шепчет себе под нос").random(),
                traitId = primaryTrait.id,
                traitIdsCsv = traitCsv,
                statusName = OperativeStatus.READY.name,
                armorItemId = armorId,
                weaponItemId = wpnId,
                toolItemId = "tool_crowbar",
                originLabel = origin,
                squadId = null, // Не попадает в отряд без вашего ведома!
                squadSlotIndex = null,
                fatigue = Random.nextInt(8, 22),
                age = age,
                heightCm = heightCm,
                weightKg = weightKg,
                appearanceNote = appearances.random(),
                callsignOrigin = "Пока зовётся по фамилии — настоящий позывной заработает в деле",
                portraitKey = portrait
            )
        )

        // У рекрута со дна улья высокий шанс принести инфекцию или ожог!
        if (tier == RecruitTier.UNDERHIVE && Random.nextInt(100) < 40) {
            val cond = GameMath.MEDICAL_POOL.random()
            dao.insertTrauma(
                TraumaEntity(
                    operativeId = opId,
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
        dao.upsertBaseState(base.copy(credits = base.credits - tier.cost))
        addChronicle(opId, "RECRUIT", "Принят в резерв (${tier.label}) за ${tier.cost} CR. Роль: ${role.title}.")
        return "В резерв принят $fullName ($callsign, ${role.title}). Назначьте в отряд вручную!"
    }

    private data class RecruitProfile(
        val minS: Int, val maxS: Int, val armorId: String, val wpnId: String, val debtRange: IntRange, val origin: String
    )

    suspend fun buyEquipment(equipId: String): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val def = EquipmentCatalog.byId(equipId)
        val pmcRank = PmcTier.forRep(base.reputation).rank
        if (pmcRank < def.minPmcRank) {
            return "ЗАКРЫТО: нужен ранг ЧВК Ур.${def.minPmcRank} (сейчас Ур.$pmcRank) или крафт в Цехе!"
        }
        val factionMap = dao.getAllFactionsOnce().associate { it.factionId to it.rep }
        val mult = FactionCatalog.shopPriceMultiplier(def.tier) { id -> factionMap[id] ?: 0 }
        val finalCost = (def.cost * mult).roundToInt()
        if (base.credits < finalCost) {
            return "Нужно ${EquipmentCatalog.formatCredits(finalCost)} CR${if (mult > 1f) " (наценка враждебной фракции!)" else ""}"
        }
        dao.insertEquipmentInstance(EquipmentInstanceEntity(defId = equipId, durability = 100))
        dao.upsertBaseState(base.copy(credits = base.credits - finalCost))
        val tag = when {
            mult > 1f -> " [наценка +${((mult - 1f) * 100).roundToInt()}%]"
            mult < 1f -> " [скидка -${((1f - mult) * 100).roundToInt()}%]"
            else -> ""
        }
        return "Куплено на склад: ${def.name} за ${EquipmentCatalog.formatCredits(finalCost)} CR$tag"
    }

    suspend fun buyEnchantScroll(kind: String): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val cost = when (kind) {
            "WEAPON" -> EnchantRules.SCROLL_WEAPON_COST
            "ARMOR" -> EnchantRules.SCROLL_ARMOR_COST
            "BLESSED" -> EnchantRules.BLESSED_SCROLL_COST
            else -> return "Неизвестный свиток"
        }
        if (kind == "BLESSED" && PmcTier.forRep(base.reputation).rank < 2 && base.labLevel < 1) {
            return "Благосл. свитки доступны с ранга ЧВК Ур.2 или Лабы Ур.1"
        }
        if (base.credits < cost) return "Нужно ${EquipmentCatalog.formatCredits(cost)} CR"
        val upd = when (kind) {
            "WEAPON" -> base.copy(credits = base.credits - cost, enchantScrollWeapon = base.enchantScrollWeapon + 1)
            "ARMOR" -> base.copy(credits = base.credits - cost, enchantScrollArmor = base.enchantScrollArmor + 1)
            else -> base.copy(credits = base.credits - cost, blessedScrollCount = base.blessedScrollCount + 1)
        }
        dao.upsertBaseState(upd)
        return when (kind) {
            "WEAPON" -> "Куплен свиток заточки оружия"
            "ARMOR" -> "Куплен свиток заточки брони/инстр."
            else -> "Куплен БЛАГОСЛОВЕННЫЙ свиток (защита от слома!)"
        }
    }

    suspend fun equipInstanceOnOperative(instanceId: Long, opId: Long): String {
        val inst = dao.getEquipmentInstance(instanceId) ?: return "Предмет не найден"
        if (inst.status != "INTACT") return "Предмет потерян в секторе на маяке тела!"
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        val def = EquipmentCatalog.byId(inst.defId)

        // Снять старый предмет с этого слота бойца на склад
        val oldInstanceId = when (def.slot) {
            EquipSlot.ARMOR -> op.armorInstanceId
            EquipSlot.WEAPON -> op.weaponInstanceId
            EquipSlot.TOOL -> op.toolInstanceId
        }
        if (oldInstanceId != null && oldInstanceId != inst.id) {
            dao.getEquipmentInstance(oldInstanceId)?.let { old ->
                dao.updateEquipmentInstance(old.copy(assignedOperativeId = null))
            }
        }
        // Если предмет был на другом бойце — аккуратно снять с него на базовый хлам
        if (inst.assignedOperativeId != null && inst.assignedOperativeId != op.id) {
            dao.getOperative(inst.assignedOperativeId)?.let { prev ->
                dao.updateOperative(clearSlotToDefault(prev, def.slot))
            }
        }
        dao.updateEquipmentInstance(inst.copy(assignedOperativeId = op.id))
        val updated = when (def.slot) {
            EquipSlot.ARMOR -> op.copy(armorItemId = inst.defId, armorInstanceId = inst.id, armorEnchant = inst.enchantLevel, armorDurability = inst.durability)
            EquipSlot.WEAPON -> op.copy(weaponItemId = inst.defId, weaponInstanceId = inst.id, weaponEnchant = inst.enchantLevel, weaponDurability = inst.durability)
            EquipSlot.TOOL -> op.copy(toolItemId = inst.defId, toolInstanceId = inst.id, toolEnchant = inst.enchantLevel, toolDurability = inst.durability)
        }
        val cappedAmmo = updated.ammo.coerceAtMost(updated.maxAmmoCap())
        dao.updateOperative(updated.copy(ammo = cappedAmmo))
        return "${op.callsign} взял «${inst.displayName()}» (${"%.1f".format(updated.totalCarryKg())}/${"%.0f".format(updated.maxCarryKg())} кг)"
    }

    suspend fun unequipSlot(opId: Long, slot: EquipSlot): String {
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        val instId = when (slot) {
            EquipSlot.ARMOR -> op.armorInstanceId
            EquipSlot.WEAPON -> op.weaponInstanceId
            EquipSlot.TOOL -> op.toolInstanceId
        } ?: return "На слоте базовый хлам"
        dao.getEquipmentInstance(instId)?.let { inst ->
            dao.updateEquipmentInstance(inst.copy(assignedOperativeId = null))
        }
        val cleared = clearSlotToDefault(op, slot)
        dao.updateOperative(cleared.copy(ammo = cleared.ammo.coerceAtMost(cleared.maxAmmoCap())))
        return "${op.callsign}: ${slot.label.lowercase()} возвращена на склад"
    }

    private fun clearSlotToDefault(op: OperativeEntity, slot: EquipSlot): OperativeEntity = when (slot) {
        EquipSlot.ARMOR -> op.copy(armorItemId = "armor_rags", armorInstanceId = null, armorEnchant = 0, armorDurability = 100)
        EquipSlot.WEAPON -> op.copy(weaponItemId = "wpn_pipe", weaponInstanceId = null, weaponEnchant = 0, weaponDurability = 100)
        EquipSlot.TOOL -> op.copy(toolItemId = "tool_crowbar", toolInstanceId = null, toolEnchant = 0, toolDurability = 100)
    }

    suspend fun equipItemOnOperative(equipId: String, opId: Long): String {
        val freeInst = dao.getAllEquipmentInstancesOnce().firstOrNull {
            it.defId == equipId && it.status == "INTACT" && it.assignedOperativeId == null
        } ?: return "Нет свободного экземпляра на складе"
        return equipInstanceOnOperative(freeInst.id, opId)
    }

    suspend fun repairInstance(instanceId: Long): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val inst = dao.getEquipmentInstance(instanceId) ?: return "Предмет не найден"
        if (inst.durability >= 100) return "Прочность уже 100%"
        val missing = 100 - inst.durability
        val cost = ((missing + 9) / 10) * EnchantRules.REPAIR_CREDITS_PER_10
        if (base.credits < cost) return "Нужно $cost CR"
        dao.updateEquipmentInstance(inst.copy(durability = 100))
        syncInstanceToOwner(inst.copy(durability = 100))
        dao.upsertBaseState(base.copy(credits = base.credits - cost))
        return "Отремонтировано: ${inst.displayName()} (100%)"
    }

    suspend fun salvageInstance(instanceId: Long): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val inst = dao.getEquipmentInstance(instanceId) ?: return "Предмет не найден"
        if (inst.assignedOperativeId != null) return "Сначала снимите предмет с бойца!"
        if (inst.status != "INTACT") return "Предмет потерян в секторе"
        val def = EquipmentCatalog.byId(inst.defId)
        val (scrap, alloy) = EnchantRules.shatterYield(def, inst.enchantLevel)
        dao.deleteEquipmentInstance(inst.id)
        dao.upsertBaseState(base.copy(scrapCount = base.scrapCount + scrap, alloyCount = base.alloyCount + alloy))
        return "Разобрано «${inst.displayName()}»: +$scrap лома, +$alloy сплава"
    }

    /**
     * Заточка в духе Lineage 2:
     * +0..+3 = 100%, дальше риск уничтожения (в лом/сплав) или сброса на +0 благосл. свитком!
     */
    suspend fun enchantInstance(instanceId: Long, useBlessed: Boolean): Pair<Boolean, String> {
        val base = dao.getBaseState() ?: return false to "База не готова"
        val inst = dao.getEquipmentInstance(instanceId) ?: return false to "Предмет не найден"
        if (inst.status != "INTACT") return false to "Предмет потерян в секторе!"
        if (inst.enchantLevel >= EnchantRules.MAX_LEVEL) return false to "Максимум заточки (+${EnchantRules.MAX_LEVEL})!"

        val def = EquipmentCatalog.byId(inst.defId)
        val isWeapon = def.slot == EquipSlot.WEAPON
        val updatedBase = if (useBlessed) {
            if (base.blessedScrollCount <= 0) return false to "Нет благословенных свитков!"
            base.copy(blessedScrollCount = base.blessedScrollCount - 1)
        } else if (isWeapon) {
            if (base.enchantScrollWeapon <= 0) return false to "Нет свитков заточки оружия!"
            base.copy(enchantScrollWeapon = base.enchantScrollWeapon - 1)
        } else {
            if (base.enchantScrollArmor <= 0) return false to "Нет свитков заточки брони/инстр.!"
            base.copy(enchantScrollArmor = base.enchantScrollArmor - 1)
        }

        val chance = EnchantRules.successChancePercent(inst.enchantLevel, base.workshopLevel)
        val roll = Random.nextInt(1, 101)
        val success = roll <= chance

        return if (success) {
            val next = inst.copy(enchantLevel = inst.enchantLevel + 1)
            dao.updateEquipmentInstance(next)
            syncInstanceToOwner(next)
            dao.upsertBaseState(updatedBase)
            inst.assignedOperativeId?.let { ownerId ->
                addChronicle(ownerId, "GEAR", "Успешная заточка снаряжения: ${next.displayName()}!")
            }
            val msg = "★ УСПЕХ! «${next.displayName()}» заточено ($roll/$chance%)!"
            dao.getBaseState()?.activeMissionId?.let { mid ->
                appendLog(mid, "СИСТ", msg, LogType.LOOT, LogSource.SYSTEM)
            }
            true to msg
        } else if (useBlessed) {
            val reset = inst.copy(enchantLevel = 0)
            dao.updateEquipmentInstance(reset)
            syncInstanceToOwner(reset)
            dao.upsertBaseState(updatedBase)
            val msg = "СБОЙ ($roll/$chance%) — благосл. свиток спас «${def.name}», сброс до +0."
            dao.getBaseState()?.activeMissionId?.let { mid ->
                appendLog(mid, "СИСТ", msg, LogType.HAZARD, LogSource.SYSTEM)
            }
            false to msg
        } else {
            val (scrap, alloy) = EnchantRules.shatterYield(def, inst.enchantLevel)
            dao.deleteEquipmentInstance(inst.id)
            if (inst.assignedOperativeId != null) {
                dao.getOperative(inst.assignedOperativeId)?.let { op ->
                    val stressBump = if (inst.enchantLevel >= 3) 14 else 6
                    dao.updateOperative(
                        clearSlotToDefault(op, def.slot).copy(
                            stress = (op.stress + stressBump).coerceAtMost(100)
                        )
                    )
                    addChronicle(op.id, "GEAR", "Потерял «${inst.displayName()}» при провале заточки!")
                }
            }
            dao.upsertBaseState(
                updatedBase.copy(
                    scrapCount = updatedBase.scrapCount + scrap,
                    alloyCount = updatedBase.alloyCount + alloy
                )
            )
            val msg = "✖ СЛОМ! «${inst.displayName()}» разлетелось в пыль ($roll/$chance%)! Выход: +$scrap лома, +$alloy сплава."
            dao.getBaseState()?.activeMissionId?.let { mid ->
                appendLog(mid, "СИСТ", msg, LogType.DEATH, LogSource.SYSTEM)
            }
            false to msg
        }
    }

    private suspend fun syncInstanceToOwner(inst: EquipmentInstanceEntity) {
        val ownerId = inst.assignedOperativeId ?: return
        val op = dao.getOperative(ownerId) ?: return
        val def = EquipmentCatalog.byId(inst.defId)
        val upd = when (def.slot) {
            EquipSlot.ARMOR -> op.copy(armorEnchant = inst.enchantLevel, armorDurability = inst.durability)
            EquipSlot.WEAPON -> op.copy(weaponEnchant = inst.enchantLevel, weaponDurability = inst.durability)
            EquipSlot.TOOL -> op.copy(toolEnchant = inst.enchantLevel, toolDurability = inst.durability)
        }
        dao.updateOperative(upd)
    }

    suspend fun upgradeWorkshop(): String {
        val base = dao.getBaseState() ?: return "База не готова"
        if (base.workshopLevel >= 3) return "Мастерская уже максимального уровня (3)!"
        val next = base.workshopLevel + 1
        val (cr, sc, al) = FacilityCatalog.workshopUpgradeCost(next)
        if (base.credits < cr || base.scrapCount < sc || base.alloyCount < al) {
            return "Нужно: ${EquipmentCatalog.formatCredits(cr)} CR, $sc лома, $al сплава"
        }
        dao.upsertBaseState(
            base.copy(
                workshopLevel = next,
                credits = base.credits - cr,
                scrapCount = base.scrapCount - sc,
                alloyCount = base.alloyCount - al
            )
        )
        return "Мастерская улучшена до Ур.$next: ${FacilityCatalog.workshopTitle(next)}!"
    }

    suspend fun upgradeLab(): String {
        val base = dao.getBaseState() ?: return "База не готова"
        if (base.labLevel >= 3) return "Лаборатория уже максимального уровня (3)!"
        val next = base.labLevel + 1
        val (cr, sc, al) = FacilityCatalog.labUpgradeCost(next)
        if (base.credits < cr || base.scrapCount < sc || base.alloyCount < al) {
            return "Нужно: ${EquipmentCatalog.formatCredits(cr)} CR, $sc лома, $al сплава"
        }
        dao.upsertBaseState(
            base.copy(
                labLevel = next,
                credits = base.credits - cr,
                scrapCount = base.scrapCount - sc,
                alloyCount = base.alloyCount - al
            )
        )
        return "Лаборатория улучшена до Ур.$next: ${FacilityCatalog.labTitle(next)}!"
    }

    suspend fun craftEquipment(defId: String): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val def = EquipmentCatalog.byId(defId)
        if (base.workshopLevel < def.craftWorkshopLv) {
            return "Нужна Оружейная мастерская Ур.${def.craftWorkshopLv}!"
        }
        if (def.craftNeedsBlueprint && def.id !in base.unlockedBlueprints()) {
            return "Нужен чертёж «${def.name}»! Добудьте его через корпоративный шпионаж."
        }
        if (base.credits < def.craftCredits || base.scrapCount < def.craftScrap ||
            base.alloyCount < def.craftAlloy || base.bioCoreCount < def.craftCores
        ) {
            return "Не хватает ресурсов: ${EquipmentCatalog.formatCredits(def.craftCredits)} CR, ${def.craftScrap} лом, ${def.craftAlloy} сплав, ${def.craftCores} ядер"
        }
        dao.insertEquipmentInstance(
            EquipmentInstanceEntity(
                defId = def.id,
                customName = if (def.tier >= 3) "${def.name} [СВОЙ]" else null,
                durability = 100,
                isCrafted = true
            )
        )
        dao.upsertBaseState(
            base.copy(
                credits = base.credits - def.craftCredits,
                scrapCount = base.scrapCount - def.craftScrap,
                alloyCount = base.alloyCount - def.craftAlloy,
                bioCoreCount = base.bioCoreCount - def.craftCores
            )
        )
        return "★ СКРАФЧЕНО: «${def.name}» — добавлено на Склад!"
    }

    /**
     * Корпоративный шпионаж: отправка готового бойца за чертежами Т3–Т5, сплавами и ядрами.
     */
    suspend fun runEspionage(targetId: String, operativeId: Long): String {
        val base = dao.getBaseState() ?: return "База не готова"
        val target = EspionageCatalog.ALL.firstOrNull { it.id == targetId } ?: return "Цель не найдена"
        if (base.labLevel < target.minLabLv) return "Нужна Лаборатория Ур.${target.minLabLv}!"
        if (base.credits < target.costCredits) return "Нужно ${EquipmentCatalog.formatCredits(target.costCredits)} CR на операцию!"
        val op = dao.getOperative(operativeId) ?: return "Боец не найден"
        if (op.statusName != OperativeStatus.READY.name) return "${op.callsign} не готов (${op.statusName})"

        val traumas = dao.getTraumasForOperative(op.id)
        val bonds = dao.getAllBondsOnce()
        val breakdown = GameMath.computeCheck(
            operative = op,
            statType = if (op.tech >= op.recon) StatType.TECH else StatType.RECON,
            squadAliveIds = setOf(op.id),
            bonds = bonds,
            traumas = traumas,
            relic = op.equippedRelicId?.let { dao.getRelic(it) },
            gearUsed = null,
            hasStimsInStock = (dao.getGear(GearType.STIMPACK.name)?.quantity ?: 0) > 0,
            difficulty = target.difficulty,
            isAmbushOrTrap = true
        )
        val (roll, tier) = GameMath.rollOutcome(breakdown.totalChance)
        val paidBase = base.copy(credits = base.credits - target.costCredits)

        return when (tier) {
            CheckTier.CRIT_SUCCESS, CheckTier.SUCCESS -> {
                val scrap = target.scrapReward.random()
                val alloy = target.alloyReward.random()
                val core = if (Random.nextInt(100) < target.coreChance) 1 else 0
                val locked = target.blueprintPool.filter { it !in paidBase.unlockedBlueprints() }
                val newBp = if (tier == CheckTier.CRIT_SUCCESS || Random.nextInt(100) < 62) locked.randomOrNull() else null
                val nextBps = if (newBp != null) (paidBase.unlockedBlueprints() + newBp).joinToString(",") else paidBase.unlockedBlueprintsCsv
                val scrollGain = if (tier == CheckTier.CRIT_SUCCESS) 1 else 0
                dao.upsertBaseState(
                    paidBase.copy(
                        scrapCount = paidBase.scrapCount + scrap,
                        alloyCount = paidBase.alloyCount + alloy,
                        bioCoreCount = paidBase.bioCoreCount + core,
                        enchantScrollWeapon = paidBase.enchantScrollWeapon + scrollGain,
                        unlockedBlueprintsCsv = nextBps,
                        rivalTickerLine = "ШПИОНАЖ: Кто-то вскрыл «${target.faction}» — охрана в бешенстве!"
                    )
                )
                adjustFactionRep(FactionCatalog.factionForEspionage(target.faction), -6, "Подозрение во взломе серверов")
                addChronicle(op.id, "MISSION", "Провёл успешный шпионаж против «${target.faction}»${newBp?.let { " (чертёж: ${EquipmentCatalog.byId(it).name})" } ?: ""}.")
                dao.updateOperative(op.copy(stress = (op.stress + 12).coerceAtMost(100)))
                val bpText = newBp?.let { " ★ ЧЕРТЁЖ: ${EquipmentCatalog.byId(it).name}!" } ?: ""
                "ШПИОНАЖ УСПЕХ ($roll/${breakdown.totalChance}%): ${op.callsign} вынес +$scrap лом, +$alloy сплав${if (core > 0) ", +1 ядро" else ""}$bpText"
            }
            CheckTier.PARTIAL_FAIL -> {
                val scrap = (target.scrapReward.first / 2).coerceAtLeast(3)
                dao.upsertBaseState(
                    paidBase.copy(
                        scrapCount = paidBase.scrapCount + scrap,
                        reputation = (paidBase.reputation - 2).coerceAtLeast(0),
                        rivalTickerLine = "КОНКУРЕНТЫ: «${target.faction}» вычислил шпионов подулья (-2 РЕП)"
                    )
                )
                adjustFactionRep(FactionCatalog.factionForEspionage(target.faction), -14, "Провал шпионажа: ${op.callsign} засветился")
                addChronicle(op.id, "WOUND", "Ранен при срыве шпионажа в «${target.title}».")
                dao.updateOperative(op.copy(hp = (op.hp - 28).coerceAtLeast(1), stress = (op.stress + 26).coerceAtMost(100)))
                "ШПИОНАЖ СОРВАЛСЯ ($roll/${breakdown.totalChance}%): ${op.callsign} ранен (-28 HP), -2 РЕП, +$scrap лома."
            }
            CheckTier.CRIT_FAIL -> {
                dao.upsertBaseState(
                    paidBase.copy(
                        reputation = (paidBase.reputation - 5).coerceAtLeast(0),
                        rivalTickerLine = "ТРЕВОГА: «${target.faction}» открыл огонь по наёмникам (-5 РЕП)!"
                    )
                )
                adjustFactionRep(FactionCatalog.factionForEspionage(target.faction), -25, "Скандал: пойман агент в «${target.title}»")
                if (Random.nextInt(100) < target.deathRiskPercent) {
                    val mockMission = MissionEntity(
                        contractId = "vent_b4", sectorTitle = target.title, frequencyMhz = "151.4",
                        statusName = MissionStatus.FAILED.name, squadIdsCsv = op.id.toString()
                    )
                    handleOperativeDeath(mockMission, op, "Погиб при провале шпионажа в «${target.title}»", "«Сервер сгорел... уходите...»")
                    "✖ КАТАСТРОФА ($roll/${breakdown.totalChance}%): ${op.callsign} УБИТ охраной! Экипировка на маяке Вентиляции-Б4!"
                } else {
                    dao.updateOperative(op.copy(hp = (op.hp - 48).coerceAtLeast(1), stress = (op.stress + 40).coerceAtMost(100)))
                    val med = GameMath.MEDICAL_POOL.random()
                    dao.insertTrauma(TraumaEntity(operativeId = op.id, title = med.title, kind = med.kind, description = med.description, statPenaltyText = med.statPenaltyText, checkPenalty = med.checkPenalty, healCost = med.healCost, tickHpDamage = med.tickHpDamage, contagious = med.contagious))
                    "✖ ПРОВАЛ ШПИОНАЖА ($roll/${breakdown.totalChance}%): ${op.callsign} еле ушёл (-48 HP, «${med.title}»), -5 РЕП!"
                }
            }
        }
    }

    suspend fun buyGear(type: GearType): String {
        val base = dao.getBaseState() ?: return "Ошибка базы"
        if (base.credits < type.unitCost) return "Недостаточно кредитов (${type.unitCost} CR)"
        val existing = dao.getGear(type.name)?.quantity ?: 0
        dao.upsertGear(GearItemEntity(type.name, existing + 1))
        dao.upsertBaseState(base.copy(credits = base.credits - type.unitCost))
        return "Закуплено: ${type.label}"
    }

    suspend fun consumeGear(type: GearType): Boolean {
        val existing = dao.getGear(type.name) ?: return false
        if (existing.quantity <= 0) return false
        dao.upsertGear(existing.copy(quantity = existing.quantity - 1))
        return true
    }

    suspend fun treatOperativeBody(opId: Long): String {
        val base = dao.getBaseState() ?: return "Ошибка базы"
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        val cost = 110
        if (base.credits < cost) return "Нужно $cost CR"
        if (op.statusName == OperativeStatus.DEAD.name) return "Боец погиб"
        val targetAmmo = op.maxAmmoCap().coerceAtLeast(10)
        dao.updateOperative(
            op.copy(
                hp = op.maxHp,
                armor = 95,
                ammo = targetAmmo,
                stress = (op.stress - 15).coerceAtLeast(0),
                statusName = if (op.statusName == OperativeStatus.DEPLOYED.name) op.statusName else OperativeStatus.READY.name
            )
        )
        dao.upsertBaseState(base.copy(credits = base.credits - cost))
        return "${op.callsign}: раны залечены, броня и патроны ($targetAmmo) пополнены"
    }

    suspend fun treatOperativeStress(opId: Long): String {
        val base = dao.getBaseState() ?: return "Ошибка базы"
        val op = dao.getOperative(opId) ?: return "Боец не найден"
        val cost = 95
        if (base.credits < cost) return "Нужно $cost CR"
        if (op.statusName == OperativeStatus.DEAD.name) return "Боец погиб"
        dao.updateOperative(op.copy(stress = (op.stress - 40).coerceAtLeast(0)))
        dao.upsertBaseState(base.copy(credits = base.credits - cost))
        return "${op.callsign}: стресс снижен после психоразгрузки"
    }

    suspend fun healTrauma(trauma: TraumaEntity): String {
        val base = dao.getBaseState() ?: return "Ошибка базы"
        if (base.credits < trauma.healCost) return "Нужно ${trauma.healCost} CR"
        dao.deleteTrauma(trauma.id)
        if (trauma.kind == "PREGNANCY") {
            val op = dao.getOperative(trauma.operativeId)
            if (op != null) dao.updateOperative(op.copy(isPregnant = false, pregnancyProgress = 0))
        }
        dao.upsertBaseState(base.copy(credits = base.credits - trauma.healCost))
        return "Устранено / пройдено: ${trauma.title}"
    }

    suspend fun assignRelic(relicId: Long, operativeId: Long): String {
        val relic = dao.getRelic(relicId) ?: return "Реликвия не найдена"
        if (relic.locationStatus == "LOST_BEACON") return "Реликвия потеряна в секторе!"
        val targetOp = dao.getOperative(operativeId) ?: return "Боец не найден"
        dao.getAllOperativesOnce().filter { it.equippedRelicId == relicId }.forEach {
            dao.updateOperative(it.copy(equippedRelicId = null))
        }
        dao.updateOperative(targetOp.copy(equippedRelicId = relicId))
        dao.updateRelic(relic.copy(locationStatus = "EQUIPPED"))
        dao.getMemorialByRelic(relicId)?.let { mem ->
            dao.updateMemorial(mem.copy(relicStatus = "INHERITED"))
        }
        return "${relic.name} передано бойцу ${targetOp.callsign}"
    }

    suspend fun appendLog(missionId: Long, sender: String, text: String, type: LogType, source: LogSource) {
        dao.insertLog(
            RadioLogEntity(
                missionId = missionId,
                timestampEpochMs = System.currentTimeMillis(),
                sender = sender,
                text = text,
                logTypeName = type.name,
                sourceName = source.name
            )
        )
    }

    suspend fun adjustBondBetween(aId: Long, bId: Long, delta: Int, memory: String, tag: String? = null) {
        if (aId == bId) return
        val all = dao.getAllBondsOnce()
        val existing = all.firstOrNull {
            (it.operativeAId == aId && it.operativeBId == bId) ||
                (it.operativeBId == aId && it.operativeAId == bId)
        }
        if (existing != null) {
            val nextLevel = (existing.level + delta).coerceIn(-3, 3)
            dao.updateBond(
                existing.copy(
                    level = nextLevel,
                    lastMemory = memory.ifBlank { existing.lastMemory },
                    relationTag = tag ?: existing.relationTag
                )
            )
        } else {
            dao.insertBond(
                BondEntity(
                    operativeAId = aId,
                    operativeBId = bId,
                    level = delta.coerceIn(-3, 3),
                    lastMemory = memory.ifBlank { "Совместный выход на частоту" },
                    relationTag = tag ?: ""
                )
            )
        }
    }

    private suspend fun applyStoryResult(mission: MissionEntity, story: GeneratedStoryResult) {
        story.lines.forEach { appendLog(mission.id, it.callsign, it.text, story.logType, LogSource.LOCAL) }
        appendLog(mission.id, "СИСТ", story.systemSummary, story.logType, LogSource.SYSTEM)

        val byId = dao.getOperativesByIds(mission.squadIds()).associateBy { it.id }.toMutableMap()
        for ((id, dHp) in story.hpDeltaMap) {
            val op = byId[id] ?: continue
            val nhp = (op.hp + dHp).coerceIn(1, op.maxHp)
            val upd = op.copy(hp = nhp)
            dao.updateOperative(upd)
            byId[id] = upd
        }
        for ((id, dStr) in story.stressDeltaMap) {
            val op = byId[id] ?: continue
            val nstr = (op.stress + dStr).coerceIn(0, 100)
            val upd = op.copy(stress = nstr)
            dao.updateOperative(upd)
            byId[id] = upd
        }
        if (story.ammoDelta != 0) {
            val lead = byId.values.firstOrNull { it.statusName != OperativeStatus.DEAD.name }
            if (lead != null) dao.updateOperative(lead.copy(ammo = (lead.ammo + story.ammoDelta).coerceIn(0, lead.maxAmmoCap())))
        }
        if (story.creditsDelta != 0) {
            dao.updateMission(mission.copy(lootCredits = (mission.lootCredits + story.creditsDelta).coerceAtLeast(0)))
        }
        story.newTrauma?.let {
            dao.insertTrauma(it)
            addChronicle(it.operativeId, "WOUND", "Получил состояние «${it.title}» (${mission.sectorTitle}).")
        }
        story.bondChange?.let { (a, b, d) ->
            adjustBondBetween(a, b, d, story.bondMemory ?: story.title, story.bondTag)
        }
        story.setPartnerPair?.let { (aId, bId) ->
            val a = byId[aId] ?: dao.getOperative(aId)
            val b = byId[bId] ?: dao.getOperative(bId)
            if (a != null && b != null) {
                dao.updateOperative(a.copy(partnerCallsign = b.callsign))
                dao.updateOperative(b.copy(partnerCallsign = a.callsign))
                addChronicle(a.id, "ROMANCE", "Начал отношения с ${b.callsign} (${mission.sectorTitle}).")
                addChronicle(b.id, "ROMANCE", "Начал отношения с ${a.callsign} (${mission.sectorTitle}).")
            }
        }
        story.setAffairPair?.let { (aId, bId) ->
            val a = byId[aId] ?: dao.getOperative(aId)
            val b = byId[bId] ?: dao.getOperative(bId)
            if (a != null && b != null) {
                dao.updateOperative(a.copy(affairWithCallsign = b.callsign))
                dao.updateOperative(b.copy(affairWithCallsign = a.callsign))
                addChronicle(a.id, "ROMANCE", "Тайная связь / измена с ${b.callsign} (${mission.sectorTitle}).")
                addChronicle(b.id, "ROMANCE", "Тайная связь / измена с ${a.callsign} (${mission.sectorTitle}).")
            }
        }
        story.pregnancyEvent?.let { ev ->
            val op = dao.getOperative(ev.operativeId)
            if (op != null) {
                dao.updateOperative(
                    op.copy(
                        isPregnant = true,
                        pregnancyProgress = 12,
                        pregnancyFatherCallsign = ev.fatherCallsign,
                        pregnancyFromAffair = ev.fromAffair
                    )
                )
                addChronicle(
                    op.id,
                    "ROMANCE",
                    "Выяснилось о беременности (отец: ${ev.fatherCallsign}${if (ev.fromAffair) ", измена!" else ""})."
                )
            }
        }
        story.rivalNews?.let { news ->
            val base = dao.getBaseState()
            if (base != null) dao.upsertBaseState(base.copy(rivalTickerLine = news))
        }
        story.renameCallsign?.let { (opId, newCall, reason) ->
            val target = dao.getOperative(opId)
            if (target != null && target.callsign != newCall) {
                val oldCall = target.callsign
                dao.updateOperative(target.copy(callsign = newCall, callsignOrigin = reason))
                addChronicle(opId, "CALLSIGN", "Сменил позывной: «$oldCall» → «$newCall». $reason")
                dao.getAllOperativesOnce().forEach { other ->
                    var upd = other
                    if (other.partnerCallsign == oldCall) upd = upd.copy(partnerCallsign = newCall)
                    if (other.affairWithCallsign == oldCall) upd = upd.copy(affairWithCallsign = newCall)
                    if (other.pregnancyFatherCallsign == oldCall) upd = upd.copy(pregnancyFatherCallsign = newCall)
                    if (upd != other) dao.updateOperative(upd)
                }
            }
        }
    }

    suspend fun applyAiOrderOutcome(mission: MissionEntity, outcome: AiOrderOutcome, nextIntervalMs: Long) {
        val squad = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        val logSource = if (outcome.sourceIsAi) LogSource.GEMINI else LogSource.LOCAL

        outcome.replies.forEach { reply ->
            appendLog(mission.id, reply.callsign, reply.text, if (outcome.sourceIsAi) LogType.AI_REPLY else LogType.BANTER, logSource)
        }
        appendLog(mission.id, "СИСТ", outcome.outcomeSummary, LogType.SYSTEM, logSource)

        var anyDead = false
        for (op in squad) {
            val newHp = (op.hp + outcome.hpDeltaEach).coerceIn(0, op.maxHp)
            val newStress = (op.stress + outcome.stressDeltaEach).coerceIn(0, 100)
            val newAmmo = (op.ammo + outcome.ammoDelta).coerceIn(0, op.maxAmmoCap())
            val newArmor = (op.armor + outcome.armorDelta).coerceIn(0, 100)
            if (newHp <= 0) {
                anyDead = true
                handleOperativeDeath(mission, op, "Критический исход приказа диспетчера", outcome.replies.lastOrNull()?.text ?: "...")
            } else {
                dao.updateOperative(op.copy(hp = newHp, stress = newStress, ammo = newAmmo, armor = newArmor))
            }
        }

        if (outcome.bondDelta != 0 && squad.size >= 2) {
            adjustBondBetween(squad[0].id, squad[1].id, outcome.bondDelta, outcome.outcomeSummary.take(64))
        }
        if (!outcome.triggerTraumaTitle.isNullOrBlank() && squad.isNotEmpty()) {
            val victim = squad.maxByOrNull { it.stress } ?: squad.first()
            if (victim.hp + outcome.hpDeltaEach > 0) {
                dao.insertTrauma(
                    TraumaEntity(
                        operativeId = victim.id,
                        title = outcome.triggerTraumaTitle,
                        kind = "INJURY",
                        description = "Возникло во время вылазки в «${mission.sectorTitle}».",
                        statPenaltyText = "-7% к проверкам",
                        checkPenalty = 7,
                        healCost = 200
                    )
                )
            }
        }

        val updatedLoot = (mission.lootCredits + outcome.creditsDelta).coerceAtLeast(0)
        val now = System.currentTimeMillis()
        val surviving = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }

        if (surviving.isEmpty() || (anyDead && surviving.isEmpty())) {
            dao.updateMission(
                mission.copy(
                    statusName = MissionStatus.FAILED.name,
                    pendingEventTitle = null, pendingEventDesc = null, pendingChoicesJson = null,
                    lootCredits = updatedLoot, lastTickEpochMs = now
                )
            )
            appendLog(mission.id, "СИСТ", "ВСЕ БИОСИГНАЛЫ ПОТЕРЯНЫ. ВЫЛАЗКА ПРОВАЛЕНА.", LogType.DEATH, LogSource.SYSTEM)
            return
        }

        if (outcome.advanceNode) {
            advanceMissionNode(
                mission.copy(pendingEventTitle = null, pendingEventDesc = null, pendingChoicesJson = null, lootCredits = updatedLoot, lastTickEpochMs = now),
                nextIntervalMs
            )
        } else {
            dao.updateMission(mission.copy(lootCredits = updatedLoot, lastTickEpochMs = now, nextEventEpochMs = now + nextIntervalMs))
        }
    }

    suspend fun resolveTacticalChoice(
        mission: MissionEntity,
        choice: TacticalChoice,
        nextIntervalMs: Long,
        autonomous: Boolean = false
    ): CheckTier? {
        val op = dao.getOperative(choice.operativeId) ?: return null
        val squad = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        val aliveIds = squad.map { it.id }.toSet()

        if (autonomous) {
            appendLog(mission.id, op.callsign, "Штаб молчит — решаю сам: «${choice.label}»!", LogType.DISPATCH, LogSource.AUTO)
        }

        if (choice.gearType != null) consumeGear(choice.gearType)
        val (roll, tier) = GameMath.rollOutcome(choice.chancePercent)

        val nodes = dao.getNodesForMissionOnce(mission.id)
        val currentNode = nodes.getOrNull(mission.currentNodeIndex)

        var lootBonus = 0
        var hpDelta = 0
        var stressDelta = choice.stressCostOnSuccess
        var armorDelta = 0
        var ammoDelta = -choice.ammoCost

        val narrative = when (tier) {
            CheckTier.CRIT_SUCCESS -> {
                lootBonus = 110; stressDelta = -10
                if (squad.size >= 2) {
                    squad.firstOrNull { it.id != op.id }?.let { partner ->
                        adjustBondBetween(op.id, partner.id, 1, "Безупречно прикрыл в «${mission.sectorTitle}»")
                    }
                }
                "КРИТ.УСПЕХ! ${op.callsign} справился безупречно (+$lootBonus CR)."
            }
            CheckTier.SUCCESS -> {
                lootBonus = 55; stressDelta = choice.stressCostOnSuccess - 3
                "УСПЕХ. ${op.callsign} выполнил задачу (+$lootBonus CR)."
            }
            CheckTier.PARTIAL_FAIL -> {
                hpDelta = -16; armorDelta = -14
                stressDelta += if (op.traitId == "paranoid") 20 else 13
                ammoDelta -= 2
                "ЧАСТ. ПРОВАЛ. ${op.callsign} ранен (-16 HP, стресс +$stressDelta)."
            }
            CheckTier.CRIT_FAIL -> {
                hpDelta = -32; armorDelta = -26
                stressDelta += if (op.traitId == "paranoid") 30 else 24
                ammoDelta -= 4
                "КРИТ. ПРОВАЛ! Тяжёлый удар по ${op.callsign} (-32 HP, стресс +$stressDelta)!"
            }
        }

        // Реалистичный шанс инфекции/ожога/обморожения на провале!
        if ((tier == CheckTier.PARTIAL_FAIL || tier == CheckTier.CRIT_FAIL) && !op.isEnvSealed() && Random.nextInt(100) < 42) {
            val med = GameMath.MEDICAL_POOL.random()
            val exists = dao.getTraumasForOperative(op.id).any { it.title == med.title }
            if (!exists) {
                dao.insertTrauma(
                    TraumaEntity(
                        operativeId = op.id, title = med.title, kind = med.kind, description = med.description,
                        statPenaltyText = med.statPenaltyText, checkPenalty = med.checkPenalty,
                        healCost = med.healCost, tickHpDamage = med.tickHpDamage, contagious = med.contagious
                    )
                )
                appendLog(mission.id, "СИСТ", "ОСЛОЖНЕНИЕ: ${op.callsign} подхватил «${med.title}»!", LogType.STORY_MEDICAL, LogSource.SYSTEM)
            }
        }

        if (currentNode?.hasBeacon == true && tier != CheckTier.CRIT_FAIL) {
            val beacons = dao.getActiveBeaconsForSector(mission.contractId)
            for (b in beacons) {
                dao.updateBeacon(b.copy(recovered = true))
                lootBonus += b.creditsLoot
                b.relicId?.let { rid ->
                    val relic = dao.getRelic(rid)
                    if (relic != null) {
                        dao.updateRelic(relic.copy(locationStatus = "STORAGE"))
                        dao.getMemorialByRelic(rid)?.let { mem -> dao.updateMemorial(mem.copy(relicStatus = "RECOVERED")) }
                        appendLog(mission.id, "СИСТ", "РЕЛИКВИЯ ВОЗВРАЩЕНА: «${relic.name}» (${b.fallenCallsign}) +${b.creditsLoot} CR!", LogType.LOOT, LogSource.SYSTEM)
                    }
                }
            }
            val lostGear = dao.getLostInstancesInSector(mission.contractId)
            if (lostGear.isNotEmpty()) {
                lostGear.forEach { inst ->
                    dao.updateEquipmentInstance(inst.copy(status = "INTACT", sectorId = null, assignedOperativeId = null))
                }
                appendLog(
                    mission.id,
                    "СИСТ",
                    "ЭВАКУИРОВАНО СНАРЯЖЕНИЕ С ТЕЛ: ${lostGear.joinToString { it.displayName() }} → на Склад!",
                    LogType.LOOT,
                    LogSource.SYSTEM
                )
            }
        }

        appendLog(mission.id, "СИСТ", narrative, if (tier == CheckTier.CRIT_FAIL || tier == CheckTier.PARTIAL_FAIL) LogType.HAZARD else LogType.LOOT, LogSource.SYSTEM)

        val newHp = (op.hp + hpDelta).coerceIn(0, op.maxHp)
        val rawStress = if (op.traitId == "cold_blood" && stressDelta > 0) (stressDelta * 0.75f).toInt() else stressDelta
        val newStress = (op.stress + rawStress).coerceIn(0, 100)
        val newArmor = (op.armor + armorDelta).coerceIn(0, 100)
        val newAmmo = (op.ammo + ammoDelta).coerceIn(0, op.maxAmmoCap())

        if (newHp <= 0) {
            handleOperativeDeath(mission, op, "Погиб в «${currentNode?.label ?: mission.sectorTitle}»", "«Канал рвётся... передайте штабу...»")
        } else {
            val durLoss = when (tier) {
                CheckTier.CRIT_FAIL -> Random.nextInt(8, 16)
                CheckTier.PARTIAL_FAIL -> Random.nextInt(3, 8)
                else -> 0
            }
            var updOp = op.copy(hp = newHp, stress = newStress, armor = newArmor, ammo = newAmmo)
            if (durLoss > 0) {
                val nArmorDur = (op.armorDurability - durLoss).coerceAtLeast(0)
                val nWpnDur = (op.weaponDurability - durLoss).coerceAtLeast(0)
                op.armorInstanceId?.let { id -> dao.getEquipmentInstance(id)?.let { dao.updateEquipmentInstance(it.copy(durability = nArmorDur)) } }
                op.weaponInstanceId?.let { id -> dao.getEquipmentInstance(id)?.let { dao.updateEquipmentInstance(it.copy(durability = nWpnDur)) } }
                updOp = updOp.copy(armorDurability = nArmorDur, weaponDurability = nWpnDur)
            }
            dao.updateOperative(updOp)
            if (newStress >= 80 && Random.nextInt(100) < 60) {
                val tmpl = GameMath.PTSD_POOL.random()
                val already = dao.getTraumasForOperative(op.id).any { it.title == tmpl.title }
                if (!already) {
                    dao.insertTrauma(
                        TraumaEntity(
                            operativeId = op.id, title = tmpl.title, kind = "PTSD",
                            description = tmpl.description, statPenaltyText = tmpl.statPenaltyText,
                            checkPenalty = tmpl.checkPenalty, healCost = tmpl.healCost
                        )
                    )
                    appendLog(mission.id, "СИСТ", "ПСИХ. СРЫВ: ${op.callsign} — ПТСР «${tmpl.title}»!", LogType.STRESS, LogSource.SYSTEM)
                }
            }
        }

        if (tier == CheckTier.CRIT_FAIL) {
            squad.filter { it.id != op.id && it.id in aliveIds }.forEach { ally ->
                dao.updateOperative(ally.copy(stress = (ally.stress + 12).coerceAtMost(100)))
            }
        }

        val surviving = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        if (surviving.isEmpty()) {
            dao.updateMission(
                mission.copy(
                    statusName = MissionStatus.FAILED.name,
                    pendingEventTitle = null, pendingEventDesc = null, pendingChoicesJson = null,
                    lastTickEpochMs = System.currentTimeMillis()
                )
            )
            appendLog(mission.id, "СИСТ", "ПОТЕРЯН ВЕСЬ ОТРЯД. КОНТРАКТ ПРОВАЛЕН.", LogType.DEATH, LogSource.SYSTEM)
            return tier
        }

        advanceMissionNode(
            mission.copy(
                pendingEventTitle = null, pendingEventDesc = null, pendingChoicesJson = null,
                lootCredits = mission.lootCredits + lootBonus, lastTickEpochMs = System.currentTimeMillis()
            ),
            nextIntervalMs
        )
        return tier
    }

    private suspend fun handleOperativeDeath(mission: MissionEntity, victim: OperativeEntity, cause: String, lastWords: String) {
        val now = System.currentTimeMillis()
        // Все уникальные вещи (броня/ствол/инстр.) остаются на теле в секторе!
        val lostNames = mutableListOf<String>()
        listOfNotNull(victim.armorInstanceId, victim.weaponInstanceId, victim.toolInstanceId).forEach { id ->
            dao.getEquipmentInstance(id)?.let { inst ->
                lostNames.add(inst.displayName())
                dao.updateEquipmentInstance(
                    inst.copy(
                        assignedOperativeId = null,
                        status = "LOST_BEACON",
                        sectorId = mission.contractId,
                        formerOwnerCallsign = victim.callsign
                    )
                )
            }
        }
        dao.updateOperative(
            victim.copy(
                hp = 0, statusName = OperativeStatus.DEAD.name, equippedRelicId = null,
                armorInstanceId = null, weaponInstanceId = null, toolInstanceId = null
            )
        )
        val relic = victim.equippedRelicId?.let { dao.getRelic(it) }
        if (relic != null) dao.updateRelic(relic.copy(locationStatus = "LOST_BEACON", sectorId = mission.contractId))
        if (lostNames.isNotEmpty()) {
            appendLog(mission.id, "СИСТ", "УТЕРЯНО С ТЕЛОМ ${victim.callsign}: ${lostNames.joinToString()}!", LogType.HAZARD, LogSource.SYSTEM)
        }
        dao.insertBeacon(
            BeaconEntity(
                sectorId = mission.contractId,
                fallenCallsign = victim.callsign,
                fallenRole = OperativeRole.fromCode(victim.roleName).code,
                relicId = relic?.id,
                creditsLoot = 160,
                recovered = false
            )
        )
        val survivors = dao.getOperativesByIds(mission.squadIds()).filter { it.id != victim.id && it.statusName != OperativeStatus.DEAD.name }
        val allBonds = dao.getAllBondsOnce()
        val mourners = mutableListOf<String>()
        for (ally in survivors) {
            val bond = allBonds.firstOrNull {
                (it.operativeAId == victim.id && it.operativeBId == ally.id) ||
                    (it.operativeBId == victim.id && it.operativeAId == ally.id)
            }
            val level = (bond?.level ?: 0).coerceAtLeast(0)
            if (level >= 1 || ally.partnerCallsign == victim.callsign) mourners.add(ally.callsign)
            val shock = 20 + level * 10 + if (ally.partnerCallsign == victim.callsign) 18 else 0
            dao.updateOperative(
                ally.copy(
                    stress = (ally.stress + shock).coerceAtMost(100),
                    partnerCallsign = if (ally.partnerCallsign == victim.callsign) null else ally.partnerCallsign
                )
            )
        }
        dao.insertMemorial(
            MemorialEntity(
                callsign = victim.callsign, fullName = victim.fullName,
                roleCode = OperativeRole.fromCode(victim.roleName).code,
                sectorTitle = mission.sectorTitle, missionsCount = victim.missionsCompleted,
                causeOfDeath = cause, lastWords = lastWords,
                mournersCsv = mourners.joinToString(", ").ifBlank { "—" },
                relicId = relic?.id, relicName = relic?.name,
                relicStatus = if (relic != null) "LOST" else "NONE",
                diedAtEpochMs = now
            )
        )
        addChronicle(victim.id, "DEATH", "Погиб в секторе «${mission.sectorTitle}»: $cause")
        appendLog(mission.id, "СИСТ", "✖ ПЛОСКАЯ ЛИНИЯ: ${victim.callsign} ПОГИБ. МАЯК ТЕЛА АКТИВИРОВАН.", LogType.DEATH, LogSource.SYSTEM)
    }

    suspend fun advanceMissionNode(mission: MissionEntity, nextIntervalMs: Long) {
        val now = System.currentTimeMillis()
        val nodes = dao.getNodesForMissionOnce(mission.id)
        val nextIdx = mission.currentNodeIndex + 1

        // Тик болезней, усталости, инфекций и заразных вирусов на каждом переходе
        val squadNow = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        for (op in squadNow) {
            val opTraumas = dao.getTraumasForOperative(op.id)
            val dmg = opTraumas.sumOf { it.tickHpDamage }
            val fatigueAdd = when {
                op.hasTrait("enduring") -> 3
                op.hasTrait("weak_heart") -> 8
                op.isOverweight() -> 7
                else -> 5
            }
            val newHp = if (dmg > 0) (op.hp - dmg).coerceAtLeast(1) else op.hp
            val newPreg = if (op.isPregnant) (op.pregnancyProgress + 4).coerceAtMost(100) else op.pregnancyProgress
            val newFatigue = (op.fatigue + fatigueAdd).coerceAtMost(100)
            dao.updateOperative(op.copy(hp = newHp, pregnancyProgress = newPreg, fatigue = newFatigue))
            // Заразный вирус передаётся незащищённому напарнику!
            val contagious = opTraumas.firstOrNull { it.contagious }
            if (contagious != null && Random.nextInt(100) < 28) {
                val target = squadNow.firstOrNull { it.id != op.id && !it.isEnvSealed() }
                if (target != null) {
                    val hasIt = dao.getTraumasForOperative(target.id).any { it.title == contagious.title }
                    if (!hasIt) {
                        dao.insertTrauma(contagious.copy(id = 0, operativeId = target.id))
                        appendLog(mission.id, "СИСТ", "ЗАРАЖЕНИЕ! ${target.callsign} подхватил «${contagious.title}» от ${op.callsign}!", LogType.STORY_MEDICAL, LogSource.SYSTEM)
                    }
                }
            }
        }

        if (nextIdx >= nodes.size) {
            val contract = ContractCatalog.byId(mission.contractId)
            val squad = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
            val hasDebtor = squad.any { it.hasTrait("debtor") }
            val totalReward = contract.rewardCredits + mission.lootCredits + if (hasDebtor) (mission.lootCredits * 0.15f).toInt() else 0

            squad.forEach { op ->
                listOfNotNull(op.armorInstanceId, op.weaponInstanceId, op.toolInstanceId).forEach { instId ->
                    dao.getEquipmentInstance(instId)?.let { inst ->
                        dao.updateEquipmentInstance(inst.copy(missionsSurvived = inst.missionsSurvived + 1))
                    }
                }
                // Реалистичный отдых/сон после вылазки: чем выше усталость, тем дольше отсыпаются (3–6 мин)!
                val postFatigue = (op.fatigue + Random.nextInt(18, 30)).coerceAtMost(100)
                val restMs = (180_000L + postFatigue * 1_800L).coerceAtMost(420_000L)
                dao.updateOperative(
                    op.copy(
                        statusName = OperativeStatus.RESTING.name,
                        fatigue = postFatigue,
                        restUntilEpochMs = now + restMs,
                        missionsCompleted = op.missionsCompleted + 1,
                        debtCredits = (op.debtCredits - 65).coerceAtLeast(0),
                        stress = (op.stress - 8).coerceAtLeast(0)
                    )
                )
            }
            val base = dao.getBaseState()
            if (base != null) {
                val newRep = base.reputation + contract.repReward
                val rareChance = GameMath.rareContractChancePercent(newRep)
                var unlockedRare = base.rareContractUnlockedId
                val rollRare = Random.nextInt(1, 101)
                var rareMsg = ""
                if (rollRare <= rareChance && unlockedRare == null) {
                    unlockedRare = if (PmcTier.forRep(newRep).rank >= 3) "spire_purge" else "corp_vault"
                    rareMsg = " ★ САРАФАННОЕ РАДИО ($rareChance%): ОТКРЫТ РЕДКИЙ КРУПНЫЙ КОНТРАКТ!"
                }
                val scrapGain = when (contract.tier) {
                    ContractTier.STREET -> Random.nextInt(4, 11)
                    ContractTier.SECTOR -> Random.nextInt(9, 19)
                    ContractTier.CORPORATE -> Random.nextInt(18, 32)
                    ContractTier.ELITE -> Random.nextInt(28, 50)
                }
                val alloyGain = when (contract.tier) {
                    ContractTier.STREET -> if (Random.nextInt(100) < 45) 1 else 0
                    ContractTier.SECTOR -> Random.nextInt(2, 6)
                    ContractTier.CORPORATE -> Random.nextInt(6, 13)
                    ContractTier.ELITE -> Random.nextInt(12, 22)
                }
                val coreGain = when (contract.tier) {
                    ContractTier.SECTOR -> if (Random.nextInt(100) < 25) 1 else 0
                    ContractTier.CORPORATE -> Random.nextInt(1, 3)
                    ContractTier.ELITE -> Random.nextInt(3, 6)
                    else -> 0
                }
                val wScrollGain = if (Random.nextInt(100) < (15 + contract.tier.ordinal * 15)) 1 else 0
                val aScrollGain = if (Random.nextInt(100) < (15 + contract.tier.ordinal * 15)) 1 else 0
                val lootExtras = buildList {
                    add("+$scrapGain лом")
                    if (alloyGain > 0) add("+$alloyGain сплав")
                    if (coreGain > 0) add("+$coreGain ядро")
                    if (wScrollGain > 0) add("+1 св.оруж")
                    if (aScrollGain > 0) add("+1 св.брони")
                }.joinToString(", ")
                dao.upsertBaseState(
                    base.copy(
                        credits = base.credits + totalReward,
                        reputation = newRep,
                        completedContracts = base.completedContracts + 1,
                        rareContractUnlockedId = unlockedRare,
                        scrapCount = base.scrapCount + scrapGain,
                        alloyCount = base.alloyCount + alloyGain,
                        bioCoreCount = base.bioCoreCount + coreGain,
                        enchantScrollWeapon = base.enchantScrollWeapon + wScrollGain,
                        enchantScrollArmor = base.enchantScrollArmor + aScrollGain
                    )
                )
                val fId = FactionCatalog.factionForContract(contract.id)
                adjustFactionRep(fId, (contract.repReward + 2).coerceAtLeast(3), "Выполнен контракт «${contract.title}»")
                dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }.forEach { survivor ->
                    addChronicle(survivor.id, "MISSION", "Вернулся с контракта «${contract.title}» (+$totalReward CR на отряд).")
                }
                appendLog(
                    mission.id,
                    "СИСТ",
                    "ЭВАКУАЦИЯ ЗАВЕРШЕНА! +$totalReward CR, +${contract.repReward} РЕП, $lootExtras.$rareMsg",
                    LogType.LOOT,
                    LogSource.SYSTEM
                )
            }
            dao.updateMission(
                mission.copy(
                    statusName = MissionStatus.COMPLETED.name,
                    pendingEventTitle = null, pendingEventDesc = null, pendingChoicesJson = null,
                    lastTickEpochMs = now
                )
            )
            return
        }

        val targetNode = nodes[nextIdx]
        dao.updateNode(targetNode.copy(visited = true))
        val squad = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        val contract = ContractCatalog.byId(mission.contractId)
        val bonds = dao.getAllBondsOnce()
        val traumas = dao.getAllOperativesOnce().flatMap { dao.getTraumasForOperative(it.id) }
        val relicsMap = dao.getAllOperativesOnce().mapNotNull { it.equippedRelicId }.mapNotNull { id ->
            dao.getRelic(id)?.let { id to it }
        }.toMap()
        val gearList = GearType.entries.mapNotNull { g -> dao.getGear(g.name) }

        val shouldPause = targetNode.hasBeacon ||
            targetNode.nodeTypeName in setOf(NodeType.HAZARD.name, NodeType.ANOMALY.name, NodeType.TARGET.name, NodeType.EVAC.name)

        if (shouldPause && squad.isNotEmpty()) {
            val event = LocalRadioEngine.generateEvent(targetNode, contract.difficultyBase, squad, bonds, traumas, relicsMap, gearList)
            appendLog(mission.id, "СИСТ", "[!] ${event.title} — ${event.description}", LogType.HAZARD, LogSource.SYSTEM)
            dao.updateMission(
                mission.copy(
                    currentNodeIndex = nextIdx,
                    statusName = MissionStatus.AWAITING_ORDER.name,
                    pendingEventTitle = event.title,
                    pendingEventDesc = event.description,
                    pendingChoicesJson = LocalRadioEngine.serializeChoices(event.choices),
                    lastTickEpochMs = now,
                    nextEventEpochMs = now + nextIntervalMs
                )
            )
        } else {
            // Генератор историй RimWorld на переходах (высокий шанс яркой жизненной сцены!)
            val story = if (Random.nextInt(100) < 75) {
                StoryGenerator.generateRandomStory(squad, bonds, mission.sectorTitle)
            } else null
            if (story != null) {
                applyStoryResult(mission, story)
            } else {
                val banter = LocalRadioEngine.generateLocalBanter(squad, bonds, targetNode.label)
                banter.forEach { appendLog(mission.id, it.callsign, it.text, LogType.BANTER, LogSource.LOCAL) }
            }
            squad.filter { it.traitId == "smoker" }.forEach { op ->
                val freshOp = dao.getOperative(op.id) ?: return@forEach
                dao.updateOperative(freshOp.copy(stress = (freshOp.stress - 6).coerceAtLeast(0)))
            }
            val freshMission = dao.getMissionOnce(mission.id) ?: mission
            dao.updateMission(
                freshMission.copy(
                    currentNodeIndex = nextIdx,
                    statusName = MissionStatus.EN_ROUTE.name,
                    lastTickEpochMs = now,
                    nextEventEpochMs = now + nextIntervalMs
                )
            )
        }
    }

    suspend fun getSnapshotForAi(missionId: Long): AiContextSnapshot? {
        val mission = dao.getMissionOnce(missionId) ?: return null
        val squad = dao.getOperativesByIds(mission.squadIds()).filter { it.statusName != OperativeStatus.DEAD.name }
        if (squad.isEmpty()) return null
        val nodes = dao.getNodesForMissionOnce(missionId)
        val nodeLabel = nodes.getOrNull(mission.currentNodeIndex)?.label ?: mission.sectorTitle
        val bonds = dao.getAllBondsOnce()
        val traumas = squad.flatMap { dao.getTraumasForOperative(it.id) }
        val logs = dao.getRecentLogs(missionId, 8)
        return AiContextSnapshot(mission, nodeLabel, squad, bonds, traumas, logs)
    }

    suspend fun logReplies(missionId: Long, lines: List<RadioReplyLine>, type: LogType, source: LogSource) {
        lines.forEach { appendLog(missionId, it.callsign, it.text, type, source) }
    }
}

data class AiContextSnapshot(
    val mission: MissionEntity,
    val nodeLabel: String,
    val aliveSquad: List<OperativeEntity>,
    val bonds: List<BondEntity>,
    val traumas: List<TraumaEntity>,
    val recentLogs: List<RadioLogEntity>
)
