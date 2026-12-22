package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.EquipmentCatalog
import com.example.data.model.EquipSlot

@Entity(tableName = "base_state")
data class BaseStateEntity(
    @PrimaryKey val id: Int = 1,
    val stationName: String = "ПОДУЛЕЙ-09 «ГЕЛИОС»",
    val credits: Int = 920,
    val flightNumber: Int = 4,
    val selectedContractId: String = "vent_b4",
    val activeMissionId: Long? = null,
    val reputation: Int = 4,
    val completedContracts: Int = 1,
    val holdOrderEnabled: Boolean = false,
    val autoContractsEnabled: Boolean = true,
    val rareContractUnlockedId: String? = null,
    val rivalTickerLine: String = "КОНКУРЕНТЫ: «Железный Пёс» забрал контракт на Ярусе-4 (-12% цен в доке)",
    val workshopLevel: Int = 0,
    val labLevel: Int = 0,
    val scrapCount: Int = 14,
    val alloyCount: Int = 3,
    val bioCoreCount: Int = 0,
    val enchantScrollWeapon: Int = 2,
    val enchantScrollArmor: Int = 2,
    val blessedScrollCount: Int = 0,
    val unlockedBlueprintsCsv: String = "",
    val seenContractIdsCsv: String = "vent_b4,dock_k2,reactor_s7,bio_sump",
    val lastSeenEpochMs: Long = 0L,
    val nextUpkeepEpochMs: Long = 0L,
    val unpaidUpkeepCycles: Int = 0,
    val totalUpkeepPaid: Int = 0
) {
    fun unlockedBlueprints(): Set<String> =
        unlockedBlueprintsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun seenContracts(): Set<String> =
        seenContractIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "squads")
data class SquadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slotIndex: Int, // 0, 1, 2
    val name: String,
    val maxSlots: Int = 4,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "operatives")
data class OperativeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callsign: String,
    val fullName: String,
    val roleName: String,
    val combat: Int,
    val tech: Int,
    val med: Int,
    val recon: Int,
    val will: Int,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val stress: Int = 12,
    val armor: Int = 85,
    val ammo: Int = 16,
    val debtCredits: Int = 250,
    val motivation: String,
    val habit: String,
    val traitId: String,
    val statusName: String = "READY",
    val missionsCompleted: Int = 0,
    val recoveryTicksRemaining: Int = 0,
    val equippedRelicId: Long? = null,
    val recruitCost: Int = 280,
    val armorItemId: String = "armor_overalls",
    val weaponItemId: String = "wpn_smg",
    val toolItemId: String = "tool_crowbar",
    val armorInstanceId: Long? = null,
    val weaponInstanceId: Long? = null,
    val toolInstanceId: Long? = null,
    val armorEnchant: Int = 0,
    val weaponEnchant: Int = 0,
    val toolEnchant: Int = 0,
    val armorDurability: Int = 100,
    val weaponDurability: Int = 100,
    val toolDurability: Int = 100,
    val partnerCallsign: String? = null,
    val affairWithCallsign: String? = null,
    val isPregnant: Boolean = false,
    val pregnancyProgress: Int = 0, // 0..100
    val pregnancyFatherCallsign: String? = null,
    val pregnancyFromAffair: Boolean = false,
    val originLabel: String = "Подулей, ярус 3",
    val squadId: Long? = null,
    val squadSlotIndex: Int? = null,
    val fatigue: Int = 10, // 0..100 реальная усталость и потребность во сне
    val restUntilEpochMs: Long = 0L,
    val age: Int = 28,
    val heightCm: Int = 176,
    val weightKg: Int = 74,
    val appearanceNote: String = "Шрам над бровью, усталый взгляд",
    val callsignOrigin: String = "Выдан при найме в подулье",
    val portraitKey: String = "veteran",
    val traitIdsCsv: String = ""
) {
    fun allTraitIds(): List<String> {
        val parsed = traitIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return if (parsed.isNotEmpty()) parsed else listOf(traitId)
    }

    fun hasTrait(id: String): Boolean = id == traitId || id in allTraitIds()
    fun statValue(type: com.example.data.model.StatType): Int = when (type) {
        com.example.data.model.StatType.COMBAT -> combat
        com.example.data.model.StatType.TECH -> tech
        com.example.data.model.StatType.MED -> med
        com.example.data.model.StatType.RECON -> recon
        com.example.data.model.StatType.WILL -> will
    }

    fun maxCarryKg(): Float {
        val armorEq = EquipmentCatalog.byId(armorItemId)
        return 14f + combat * 2f + armorEq.carryBonusKg
    }

    fun maxAmmoCap(): Int {
        val armorEq = EquipmentCatalog.byId(armorItemId)
        val wpnEq = EquipmentCatalog.byId(weaponItemId)
        return 8 + combat * 2 + armorEq.ammoCapBonus + wpnEq.ammoCapBonus
    }

    fun totalCarryKg(): Float {
        val armorEq = EquipmentCatalog.byId(armorItemId)
        val wpnEq = EquipmentCatalog.byId(weaponItemId)
        val toolEq = EquipmentCatalog.byId(toolItemId)
        val ammoWeight = ammo * 0.12f
        return armorEq.weightKg + wpnEq.weightKg + toolEq.weightKg + ammoWeight
    }

    fun isOverweight(): Boolean = totalCarryKg() > maxCarryKg()
    fun isEnvSealed(): Boolean = EquipmentCatalog.byId(armorItemId).envSealed

    fun equipTotalBonus(): Int {
        val a = EquipmentCatalog.byId(armorItemId)
        val w = EquipmentCatalog.byId(weaponItemId)
        val t = EquipmentCatalog.byId(toolItemId)
        return com.example.data.model.EnchantRules.totalBonus(a, armorEnchant, armorDurability) +
            com.example.data.model.EnchantRules.totalBonus(w, weaponEnchant, weaponDurability) +
            com.example.data.model.EnchantRules.totalBonus(t, toolEnchant, toolDurability)
    }
}

@Entity(tableName = "owned_equipment")
data class OwnedEquipmentEntity(
    @PrimaryKey val equipmentId: String,
    val quantity: Int
)

/**
 * Уникальный экземпляр брони/оружия/инструмента (как в L2):
 * со своей заточкой (+0..+16), прочностью, историей владельцев и статусом потери на маяке!
 */
@Entity(tableName = "equipment_instances")
data class EquipmentInstanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val defId: String,
    val customName: String? = null,
    val enchantLevel: Int = 0,
    val durability: Int = 100,
    val assignedOperativeId: Long? = null,
    val status: String = "INTACT", // "INTACT", "LOST_BEACON"
    val sectorId: String? = null,
    val formerOwnerCallsign: String? = null,
    val missionsSurvived: Int = 0,
    val isCrafted: Boolean = false
) {
    fun displayName(): String {
        val base = customName?.takeIf { it.isNotBlank() } ?: EquipmentCatalog.byId(defId).name
        return if (enchantLevel > 0) "+$enchantLevel $base" else base
    }
}

@Entity(tableName = "bonds")
data class BondEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operativeAId: Long,
    val operativeBId: Long,
    val level: Int, // -3..+3
    val lastMemory: String,
    val relationTag: String = "" // "РОМАН", "ИЗМЕНА", "РЕВНОСТЬ", "ПАРА", "СОПЕРНИКИ"
)

@Entity(tableName = "traumas")
data class TraumaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operativeId: Long,
    val title: String,
    val kind: String, // "PTSD", "INJURY", "INFECTION", "BURN", "FROSTBITE", "VIRUS", "RAD", "PREGNANCY"
    val description: String,
    val statPenaltyText: String,
    val stressModifier: Int = 0,
    val checkPenalty: Int = 5,
    val healCost: Int = 180,
    val tickHpDamage: Int = 0,
    val contagious: Boolean = false
)

@Entity(tableName = "gear_items")
data class GearItemEntity(
    @PrimaryKey val gearTypeName: String,
    val quantity: Int
)

@Entity(tableName = "relic_weapons")
data class RelicWeaponEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val formerOwnerCallsign: String,
    val bonusStatText: String,
    val bonusPercent: Int,
    val locationStatus: String,
    val sectorId: String? = null
)

@Entity(tableName = "beacons")
data class BeaconEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sectorId: String,
    val fallenCallsign: String,
    val fallenRole: String,
    val relicId: Long?,
    val creditsLoot: Int,
    val recovered: Boolean = false
)

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractId: String,
    val sectorTitle: String,
    val frequencyMhz: String,
    val statusName: String,
    val squadIdsCsv: String,
    val currentNodeIndex: Int = 0,
    val totalNodes: Int = 10,
    val pendingEventTitle: String? = null,
    val pendingEventDesc: String? = null,
    val pendingChoicesJson: String? = null,
    val lootCredits: Int = 0,
    val startedAtEpochMs: Long = System.currentTimeMillis(),
    val lastTickEpochMs: Long = System.currentTimeMillis(),
    val nextEventEpochMs: Long = System.currentTimeMillis() + 18 * 60_000L,
    val aiStatusMessage: String? = null,
    val objectiveText: String = "Выжить, собрать данные и вернуться живыми.",
    val clientName: String = "Штаб подулья",
    val contractTierLabel: String = "Уличный",
    val isAutonomous: Boolean = false
) {
    fun squadIds(): List<Long> =
        squadIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
}

@Entity(tableName = "mission_nodes")
data class MissionNodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val indexOrder: Int,
    val nodeTypeName: String,
    val label: String,
    val hasBeacon: Boolean = false,
    val visited: Boolean = false
)

@Entity(tableName = "radio_logs")
data class RadioLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val timestampEpochMs: Long,
    val sender: String,
    val text: String,
    val logTypeName: String,
    val sourceName: String
)

@Entity(tableName = "memorials")
data class MemorialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callsign: String,
    val fullName: String,
    val roleCode: String,
    val sectorTitle: String,
    val missionsCount: Int,
    val causeOfDeath: String,
    val lastWords: String,
    val mournersCsv: String,
    val relicId: Long?,
    val relicName: String?,
    val relicStatus: String,
    val diedAtEpochMs: Long
)

@Entity(tableName = "chronicle_entries")
data class ChronicleEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operativeId: Long,
    val timestampEpochMs: Long,
    val category: String, // RECRUIT, MISSION, ROMANCE, CALLSIGN, WOUND, GEAR, BARRACKS, DEATH
    val text: String
)

@Entity(tableName = "faction_relations")
data class FactionRelationEntity(
    @PrimaryKey val factionId: String,
    val rep: Int = 0, // -100..+100
    val lastEvent: String = "Отношения нейтральны"
)

@Entity(tableName = "barracks_events")
data class BarracksEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampEpochMs: Long,
    val title: String,
    val description: String,
    val severity: String = "INFO" // INFO, ROMANCE, WARN, ALERT
)
