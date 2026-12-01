package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

@Database(
    entities = [
        TaskEntity::class,
        TaskStepEntity::class,
        TaskCategoryEntity::class,
        TaskTagEntity::class,
        TaskTagCrossRef::class,
        ReminderEntity::class,
        NoteEntity::class,
        IdeaEntity::class,
        VocabularyEntity::class,
        ShoppingItemEntity::class,
        ExpenseEntity::class,
        FocusSessionEntity::class,
        ActionReceiptEntity::class,
        ExecutionLockEntity::class,
        SyncOutboxEntity::class,
        ConversationTurnEntity::class,
        UserMemoryEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class MaxDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun taskCategoryDao(): TaskCategoryDao
    abstract fun taskTagDao(): TaskTagDao
    abstract fun reminderDao(): ReminderDao
    abstract fun noteDao(): NoteDao
    abstract fun ideaDao(): IdeaDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun focusDao(): FocusDao
    abstract fun actionReceiptDao(): ActionReceiptDao
    abstract fun governanceDao(): GovernanceDao
    abstract fun conversationDao(): ConversationDao
    abstract fun userMemoryDao(): UserMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: MaxDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversation_turns` (
                        `id` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `speaker` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        `createdAtUtc` INTEGER NOT NULL,
                        `updatedAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_memories` (
                        `id` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `fact` TEXT NOT NULL,
                        `evidenceSummary` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `reinforcementCount` INTEGER NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        `createdAtUtc` INTEGER NOT NULL,
                        `updatedAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `completedAtUtc` INTEGER")
                db.execSQL("UPDATE `tasks` SET `completedAtUtc` = `updatedAtUtc` WHERE `status` = 'DONE' AND `completedAtUtc` IS NULL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_categories` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_categories_name` ON `task_categories` (`name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_tags` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_tags_name` ON `task_tags` (`name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_tag_cross_ref` (
                        `taskId` TEXT NOT NULL,
                        `tagId` TEXT NOT NULL,
                        PRIMARY KEY(`taskId`, `tagId`),
                        FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tagId`) REFERENCES `task_tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_tag_cross_ref_taskId` ON `task_tag_cross_ref` (`taskId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_tag_cross_ref_tagId` ON `task_tag_cross_ref` (`tagId`)")

                val now = System.currentTimeMillis()
                DefaultTaskCategories.presets.forEach { cat ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO `task_categories` (`id`, `name`, `colorHex`, `iconKey`, `isDefault`, `sortOrder`, `createdAtUtc`) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any>(cat.id, cat.name, cat.colorHex, cat.iconKey, 1, cat.sortOrder, now)
                    )
                }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_deleted_status_priority_createdAtUtc` ON `tasks` (`deleted`, `status`, `priority`, `createdAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_deleted_category` ON `tasks` (`deleted`, `category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_deleted_state_triggerAtUtc` ON `reminders` (`deleted`, `state`, `triggerAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_deleted_updatedAtUtc` ON `notes` (`deleted`, `updatedAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ideas_deleted_createdAtUtc` ON `ideas` (`deleted`, `createdAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_deleted_bought_createdAtUtc` ON `shopping_items` (`deleted`, `bought`, `createdAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_deleted_occurredAtUtc` ON `expenses` (`deleted`, `occurredAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_turns_deleted_createdAtUtc` ON `conversation_turns` (`deleted`, `createdAtUtc`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_turns_sessionId` ON `conversation_turns` (`sessionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_user_memories_deleted_pinned_updatedAtUtc` ON `user_memories` (`deleted`, `pinned`, `updatedAtUtc`)")
            }
        }

        fun getInstance(context: Context): MaxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val ioExecutor = Dispatchers.IO.asExecutor()
                    Room.databaseBuilder(
                        context.applicationContext,
                        MaxDatabase::class.java,
                        "max_command_center.db"
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                        .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                        .setQueryExecutor(ioExecutor)
                        .setTransactionExecutor(ioExecutor)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
