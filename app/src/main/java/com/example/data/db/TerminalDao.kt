package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TerminalDao {
    @Query("SELECT * FROM base_state WHERE id = 1")
    fun observeBaseState(): Flow<BaseStateEntity?>

    @Query("SELECT * FROM base_state WHERE id = 1")
    suspend fun getBaseState(): BaseStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBaseState(state: BaseStateEntity)

    @Query("SELECT * FROM operatives ORDER BY statusName ASC, id ASC")
    fun observeAllOperatives(): Flow<List<OperativeEntity>>

    @Query("SELECT * FROM operatives WHERE id IN (:ids)")
    suspend fun getOperativesByIds(ids: List<Long>): List<OperativeEntity>

    @Query("SELECT * FROM operatives WHERE id = :id")
    suspend fun getOperative(id: Long): OperativeEntity?

    @Query("SELECT * FROM operatives")
    suspend fun getAllOperativesOnce(): List<OperativeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperative(operative: OperativeEntity): Long

    @Update
    suspend fun updateOperative(operative: OperativeEntity)

    @Query("SELECT * FROM squads ORDER BY slotIndex ASC, id ASC")
    fun observeSquads(): Flow<List<SquadEntity>>

    @Query("SELECT * FROM squads ORDER BY slotIndex ASC, id ASC")
    suspend fun getAllSquadsOnce(): List<SquadEntity>

    @Query("SELECT * FROM squads WHERE id = :id")
    suspend fun getSquad(id: Long): SquadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSquad(squad: SquadEntity): Long

    @Update
    suspend fun updateSquad(squad: SquadEntity)

    @Query("DELETE FROM squads WHERE id = :id")
    suspend fun deleteSquad(id: Long)

    @Query("SELECT * FROM owned_equipment")
    fun observeOwnedEquipment(): Flow<List<OwnedEquipmentEntity>>

    @Query("SELECT * FROM owned_equipment WHERE equipmentId = :id")
    suspend fun getOwnedEquipment(id: String): OwnedEquipmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnedEquipment(item: OwnedEquipmentEntity)

    @Query("SELECT * FROM equipment_instances ORDER BY enchantLevel DESC, id ASC")
    fun observeEquipmentInstances(): Flow<List<EquipmentInstanceEntity>>

    @Query("SELECT * FROM equipment_instances")
    suspend fun getAllEquipmentInstancesOnce(): List<EquipmentInstanceEntity>

    @Query("SELECT * FROM equipment_instances WHERE id = :id")
    suspend fun getEquipmentInstance(id: Long): EquipmentInstanceEntity?

    @Query("SELECT * FROM equipment_instances WHERE status = 'LOST_BEACON' AND sectorId = :sectorId")
    suspend fun getLostInstancesInSector(sectorId: String): List<EquipmentInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEquipmentInstance(instance: EquipmentInstanceEntity): Long

    @Update
    suspend fun updateEquipmentInstance(instance: EquipmentInstanceEntity)

    @Query("DELETE FROM equipment_instances WHERE id = :id")
    suspend fun deleteEquipmentInstance(id: Long)

    @Query("SELECT * FROM bonds")
    fun observeAllBonds(): Flow<List<BondEntity>>

    @Query("SELECT * FROM bonds")
    suspend fun getAllBondsOnce(): List<BondEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBond(bond: BondEntity): Long

    @Update
    suspend fun updateBond(bond: BondEntity)

    @Query("SELECT * FROM traumas")
    fun observeAllTraumas(): Flow<List<TraumaEntity>>

    @Query("SELECT * FROM traumas WHERE operativeId = :opId")
    suspend fun getTraumasForOperative(opId: Long): List<TraumaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrauma(trauma: TraumaEntity): Long

    @Query("DELETE FROM traumas WHERE id = :traumaId")
    suspend fun deleteTrauma(traumaId: Long)

    @Query("DELETE FROM traumas WHERE operativeId = :opId")
    suspend fun deleteTraumasForOperative(opId: Long)

    @Query("SELECT * FROM gear_items")
    fun observeAllGear(): Flow<List<GearItemEntity>>

    @Query("SELECT * FROM gear_items WHERE gearTypeName = :typeName")
    suspend fun getGear(typeName: String): GearItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGear(item: GearItemEntity)

    @Query("SELECT * FROM relic_weapons ORDER BY id ASC")
    fun observeAllRelics(): Flow<List<RelicWeaponEntity>>

    @Query("SELECT * FROM relic_weapons WHERE id = :id")
    suspend fun getRelic(id: Long): RelicWeaponEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRelic(relic: RelicWeaponEntity): Long

    @Update
    suspend fun updateRelic(relic: RelicWeaponEntity)

    @Query("SELECT * FROM beacons WHERE recovered = 0")
    fun observeActiveBeacons(): Flow<List<BeaconEntity>>

    @Query("SELECT * FROM beacons WHERE sectorId = :sectorId AND recovered = 0")
    suspend fun getActiveBeaconsForSector(sectorId: String): List<BeaconEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBeacon(beacon: BeaconEntity): Long

    @Update
    suspend fun updateBeacon(beacon: BeaconEntity)

    @Query("SELECT * FROM missions ORDER BY id DESC LIMIT 1")
    fun observeLatestMission(): Flow<MissionEntity?>

    @Query("SELECT * FROM missions WHERE id = :id")
    fun observeMission(id: Long): Flow<MissionEntity?>

    @Query("SELECT * FROM missions WHERE id = :id")
    suspend fun getMissionOnce(id: Long): MissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMission(mission: MissionEntity): Long

    @Update
    suspend fun updateMission(mission: MissionEntity)

    @Query("SELECT * FROM mission_nodes WHERE missionId = :missionId ORDER BY indexOrder ASC")
    fun observeNodesForMission(missionId: Long): Flow<List<MissionNodeEntity>>

    @Query("SELECT * FROM mission_nodes WHERE missionId = :missionId ORDER BY indexOrder ASC")
    suspend fun getNodesForMissionOnce(missionId: Long): List<MissionNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<MissionNodeEntity>)

    @Update
    suspend fun updateNode(node: MissionNodeEntity)

    @Query("SELECT * FROM radio_logs WHERE missionId = :missionId ORDER BY id ASC")
    fun observeLogsForMission(missionId: Long): Flow<List<RadioLogEntity>>

    @Query("SELECT * FROM radio_logs WHERE missionId = :missionId ORDER BY id DESC LIMIT :limit")
    suspend fun getRecentLogs(missionId: Long, limit: Int): List<RadioLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: RadioLogEntity): Long

    @Query("SELECT * FROM memorials ORDER BY diedAtEpochMs DESC")
    fun observeMemorials(): Flow<List<MemorialEntity>>

    @Query("SELECT * FROM memorials WHERE relicId = :relicId LIMIT 1")
    suspend fun getMemorialByRelic(relicId: Long): MemorialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemorial(entry: MemorialEntity): Long

    @Update
    suspend fun updateMemorial(entry: MemorialEntity)

    @Query("SELECT * FROM chronicle_entries WHERE operativeId = :opId ORDER BY timestampEpochMs DESC, id DESC LIMIT 40")
    fun observeChronicle(opId: Long): Flow<List<ChronicleEntryEntity>>

    @Query("SELECT COUNT(*) FROM chronicle_entries WHERE operativeId = :opId")
    suspend fun countChronicleForOperative(opId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChronicle(entry: ChronicleEntryEntity): Long

    @Query("SELECT * FROM faction_relations ORDER BY factionId ASC")
    fun observeFactions(): Flow<List<FactionRelationEntity>>

    @Query("SELECT * FROM faction_relations")
    suspend fun getAllFactionsOnce(): List<FactionRelationEntity>

    @Query("SELECT * FROM faction_relations WHERE factionId = :id")
    suspend fun getFaction(id: String): FactionRelationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFaction(faction: FactionRelationEntity)

    @Query("SELECT * FROM barracks_events ORDER BY timestampEpochMs DESC, id DESC LIMIT 35")
    fun observeBarracksEvents(): Flow<List<BarracksEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBarracksEvent(event: BarracksEventEntity): Long
}
