package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BaseStateEntity::class,
        SquadEntity::class,
        OperativeEntity::class,
        OwnedEquipmentEntity::class,
        EquipmentInstanceEntity::class,
        BondEntity::class,
        TraumaEntity::class,
        GearItemEntity::class,
        RelicWeaponEntity::class,
        BeaconEntity::class,
        MissionEntity::class,
        MissionNodeEntity::class,
        RadioLogEntity::class,
        MemorialEntity::class,
        ChronicleEntryEntity::class,
        FactionRelationEntity::class,
        BarracksEventEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): TerminalDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Безопасное сохранение прогресса существующих игроков
                db.execSQL("ALTER TABLE base_state ADD COLUMN reputation INTEGER NOT NULL DEFAULT 4")
                db.execSQL("ALTER TABLE base_state ADD COLUMN completedContracts INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE base_state ADD COLUMN holdOrderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN autoContractsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE base_state ADD COLUMN rareContractUnlockedId TEXT")
                db.execSQL("ALTER TABLE base_state ADD COLUMN rivalTickerLine TEXT NOT NULL DEFAULT 'КОНКУРЕНТЫ: «Железный Пёс» забрал контракт на Ярусе-4'")

                db.execSQL("ALTER TABLE operatives ADD COLUMN armorItemId TEXT NOT NULL DEFAULT 'armor_overalls'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN weaponItemId TEXT NOT NULL DEFAULT 'wpn_smg'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN toolItemId TEXT NOT NULL DEFAULT 'tool_crowbar'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN partnerCallsign TEXT")
                db.execSQL("ALTER TABLE operatives ADD COLUMN affairWithCallsign TEXT")
                db.execSQL("ALTER TABLE operatives ADD COLUMN isPregnant INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN pregnancyProgress INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN pregnancyFatherCallsign TEXT")
                db.execSQL("ALTER TABLE operatives ADD COLUMN pregnancyFromAffair INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN originLabel TEXT NOT NULL DEFAULT 'Подулей, ярус 3'")

                db.execSQL("ALTER TABLE bonds ADD COLUMN relationTag TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE traumas ADD COLUMN tickHpDamage INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE traumas ADD COLUMN contagious INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE missions ADD COLUMN objectiveText TEXT NOT NULL DEFAULT 'Выжить, собрать данные и вернуться живыми.'")
                db.execSQL("ALTER TABLE missions ADD COLUMN clientName TEXT NOT NULL DEFAULT 'Штаб подулья'")
                db.execSQL("ALTER TABLE missions ADD COLUMN contractTierLabel TEXT NOT NULL DEFAULT 'Уличный'")
                db.execSQL("ALTER TABLE missions ADD COLUMN isAutonomous INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS owned_equipment (" +
                        "equipmentId TEXT NOT NULL PRIMARY KEY, " +
                        "quantity INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE base_state ADD COLUMN workshopLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN labLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN scrapCount INTEGER NOT NULL DEFAULT 14")
                db.execSQL("ALTER TABLE base_state ADD COLUMN alloyCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE base_state ADD COLUMN bioCoreCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN enchantScrollWeapon INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE base_state ADD COLUMN enchantScrollArmor INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE base_state ADD COLUMN blessedScrollCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN unlockedBlueprintsCsv TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE operatives ADD COLUMN armorInstanceId INTEGER")
                db.execSQL("ALTER TABLE operatives ADD COLUMN weaponInstanceId INTEGER")
                db.execSQL("ALTER TABLE operatives ADD COLUMN toolInstanceId INTEGER")
                db.execSQL("ALTER TABLE operatives ADD COLUMN armorEnchant INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN weaponEnchant INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN toolEnchant INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN armorDurability INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE operatives ADD COLUMN weaponDurability INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE operatives ADD COLUMN toolDurability INTEGER NOT NULL DEFAULT 100")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS equipment_instances (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "defId TEXT NOT NULL, " +
                        "customName TEXT, " +
                        "enchantLevel INTEGER NOT NULL, " +
                        "durability INTEGER NOT NULL, " +
                        "assignedOperativeId INTEGER, " +
                        "status TEXT NOT NULL, " +
                        "sectorId TEXT, " +
                        "formerOwnerCallsign TEXT, " +
                        "missionsSurvived INTEGER NOT NULL, " +
                        "isCrafted INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS squads (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "slotIndex INTEGER NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "maxSlots INTEGER NOT NULL, " +
                        "createdAtEpochMs INTEGER NOT NULL)"
                )
                db.execSQL("ALTER TABLE base_state ADD COLUMN seenContractIdsCsv TEXT NOT NULL DEFAULT 'vent_b4,dock_k2,reactor_s7,bio_sump'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN squadId INTEGER")
                db.execSQL("ALTER TABLE operatives ADD COLUMN squadSlotIndex INTEGER")
                db.execSQL("ALTER TABLE operatives ADD COLUMN fatigue INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE operatives ADD COLUMN restUntilEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE operatives ADD COLUMN age INTEGER NOT NULL DEFAULT 28")
                db.execSQL("ALTER TABLE operatives ADD COLUMN heightCm INTEGER NOT NULL DEFAULT 176")
                db.execSQL("ALTER TABLE operatives ADD COLUMN weightKg INTEGER NOT NULL DEFAULT 74")
                db.execSQL("ALTER TABLE operatives ADD COLUMN appearanceNote TEXT NOT NULL DEFAULT 'Шрам над бровью, усталый взгляд'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN callsignOrigin TEXT NOT NULL DEFAULT 'Выдан при найме в подулье'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN portraitKey TEXT NOT NULL DEFAULT 'veteran'")
                db.execSQL("ALTER TABLE operatives ADD COLUMN traitIdsCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE base_state ADD COLUMN lastSeenEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN nextUpkeepEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN unpaidUpkeepCycles INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE base_state ADD COLUMN totalUpkeepPaid INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS chronicle_entries (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "operativeId INTEGER NOT NULL, " +
                        "timestampEpochMs INTEGER NOT NULL, " +
                        "category TEXT NOT NULL, " +
                        "text TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS faction_relations (" +
                        "factionId TEXT NOT NULL PRIMARY KEY, " +
                        "rep INTEGER NOT NULL, " +
                        "lastEvent TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS barracks_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "timestampEpochMs INTEGER NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "description TEXT NOT NULL, " +
                        "severity TEXT NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "freq_nine_terminal.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
