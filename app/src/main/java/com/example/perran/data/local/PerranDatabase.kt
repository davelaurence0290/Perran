package com.example.perran.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.dao.NodeGroupDao
import com.example.perran.data.local.dao.SavedResultDao
import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.Converters
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.NodeGroupEntity
import com.example.perran.data.local.entity.NodeGroupMemberEntity
import com.example.perran.data.local.entity.SavedResultEntity
import com.example.perran.data.local.entity.SavedResultParticipantEntity
import com.example.perran.data.local.entity.UserSettingsEntity

/**
 * Main Room Database for Perran local storage.
 */
@Database(
    entities = [
        NodeEntity::class,
        UserSettingsEntity::class,
        NodeGroupEntity::class,
        NodeGroupMemberEntity::class,
        SavedResultEntity::class,
        SavedResultParticipantEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class PerranDatabase : RoomDatabase() {

    abstract fun nodeDao(): NodeDao
    abstract fun nodeGroupDao(): NodeGroupDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun savedResultDao(): SavedResultDao

    companion object {
        private const val DATABASE_NAME = "perran_database"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `node_groups` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtEpoch` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `node_group_members` (
                        `groupId` TEXT NOT NULL,
                        `nodeId` TEXT NOT NULL,
                        `addedAtEpoch` INTEGER NOT NULL,
                        PRIMARY KEY(`groupId`, `nodeId`),
                        FOREIGN KEY(`groupId`) REFERENCES `node_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`nodeId`) REFERENCES `nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_node_group_members_groupId` ON `node_group_members` (`groupId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_node_group_members_nodeId` ON `node_group_members` (`nodeId`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `nodes` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_results` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `modeId` TEXT NOT NULL,
                        `groupSize` INTEGER NOT NULL,
                        `assignmentCount` INTEGER NOT NULL,
                        `createdAtEpoch` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_result_participants` (
                        `resultId` TEXT NOT NULL,
                        `assignmentIndex` INTEGER NOT NULL,
                        `assignmentType` TEXT NOT NULL,
                        `groupNumber` INTEGER NOT NULL,
                        `memberOrder` INTEGER NOT NULL,
                        `nodeId` TEXT NOT NULL,
                        `nodeNameSnapshot` TEXT NOT NULL,
                        PRIMARY KEY(`resultId`, `assignmentIndex`, `memberOrder`),
                        FOREIGN KEY(`resultId`) REFERENCES `saved_results`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`nodeId`) REFERENCES `nodes`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_result_participants_resultId` ON `saved_result_participants` (`resultId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_result_participants_nodeId` ON `saved_result_participants` (`nodeId`)"
                )
            }
        }

        @Volatile
        private var instance: PerranDatabase? = null

        fun getInstance(context: Context): PerranDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PerranDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
