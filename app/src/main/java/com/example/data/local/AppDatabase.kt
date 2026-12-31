package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    CategoryEntity::class,
    NoteEntity::class,
    NotePageEntity::class,
    TagEntity::class,
    NoteTagCrossRef::class,
    NoteLinkEntity::class,
    AiChatMessageEntity::class,
    NoteTapeEntity::class,
    NoteAudioEntity::class,
    StickyNoteEntity::class,
  ],
  version = 8,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun noteDao(): NoteDao
  abstract fun categoryDao(): CategoryDao
  abstract fun tagDao(): TagDao
  abstract fun noteLinkDao(): NoteLinkDao
  abstract fun aiChatDao(): AiChatDao
  abstract fun noteTapeDao(): NoteTapeDao
  abstract fun noteAudioDao(): NoteAudioDao
  abstract fun stickyNoteDao(): StickyNoteDao

  companion object {
    private const val DATABASE_NAME = "noteai_local.db"

    /**
     * Non-destructive migration from Room v1 to v2.
     *
     * Safely preserves all existing Group 1 notes and binary vector ink pages while:
     * 1. Creating `categories`, `tags`, `note_tag_cross_ref`, and `note_links` tables.
     * 2. Rebuilding `notes` to convert `category_id` from nullable TEXT to nullable INTEGER FK
     *    referencing `categories(id)` ON DELETE SET NULL, and adding `cover_color`, `pin_order`,
     *    `ocr_text`, and `audio_path`.
     * 3. Copying `note_pages` into a staging table BEFORE dropping `notes` so FK cascades never
     *    wipe user strokes, then adding `background_pdf_page` and `ai_summary`.
     */
    val MIGRATION_1_2: Migration =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          // 1. Create categories table
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `categories` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `parent_id` INTEGER,
              `name` TEXT NOT NULL,
              `color_hex` TEXT NOT NULL,
              `icon` TEXT NOT NULL,
              `is_pinned` INTEGER NOT NULL,
              `pin_order` INTEGER NOT NULL,
              `created_at` INTEGER NOT NULL,
              FOREIGN KEY(`parent_id`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_categories_parent_id` ON `categories` (`parent_id`)"
          )

          // 2. Stage existing note_pages into new schema BEFORE modifying notes (prevents CASCADE delete)
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_pages_new` (
              `id` TEXT NOT NULL,
              `note_id` TEXT NOT NULL,
              `page_index` INTEGER NOT NULL,
              `ink_batch_blob` BLOB NOT NULL,
              `brush_meta_json` TEXT NOT NULL,
              `background_pdf_page` INTEGER,
              `ai_summary` TEXT NOT NULL,
              `updated_at` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            INSERT INTO `note_pages_new` (
              `id`, `note_id`, `page_index`, `ink_batch_blob`, `brush_meta_json`,
              `background_pdf_page`, `ai_summary`, `updated_at`
            )
            SELECT
              `id`, `note_id`, `page_index`, `ink_batch_blob`, `brush_meta_json`,
              NULL, '', `updated_at`
            FROM `note_pages`
            """.trimIndent()
          )
          db.execSQL("DROP TABLE `note_pages`")

          // 3. Rebuild notes table preserving every Group 1 row and adding v2 columns
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notes_new` (
              `id` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `template_type` TEXT NOT NULL,
              `category_id` INTEGER,
              `cover_color` TEXT NOT NULL,
              `is_pinned` INTEGER NOT NULL,
              `pin_order` INTEGER NOT NULL,
              `ocr_text` TEXT NOT NULL,
              `audio_path` TEXT,
              `sync_status` TEXT NOT NULL,
              `created_at` INTEGER NOT NULL,
              `updated_at` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            INSERT INTO `notes_new` (
              `id`, `title`, `template_type`, `category_id`, `cover_color`,
              `is_pinned`, `pin_order`, `ocr_text`, `audio_path`,
              `sync_status`, `created_at`, `updated_at`
            )
            SELECT
              `id`, `title`, `template_type`, NULL, '#1D3557',
              `is_pinned`, 0, '', NULL,
              `sync_status`, `created_at`, `updated_at`
            FROM `notes`
            """.trimIndent()
          )
          db.execSQL("DROP TABLE `notes`")
          db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notes_category_id` ON `notes` (`category_id`)"
          )

          // 4. Restore note_pages table with preserved strokes and recreate its indices
          db.execSQL("ALTER TABLE `note_pages_new` RENAME TO `note_pages`")
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_pages_note_id` ON `note_pages` (`note_id`)"
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_note_pages_note_id_page_index` ON `note_pages` (`note_id`, `page_index`)"
          )

          // 5. Create tags table & unique name index
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tags` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")

          // 6. Create note_tag_cross_ref table
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_tag_cross_ref` (
              `note_id` TEXT NOT NULL,
              `tag_id` INTEGER NOT NULL,
              PRIMARY KEY(`note_id`, `tag_id`),
              FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
              FOREIGN KEY(`tag_id`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_tag_cross_ref_note_id` ON `note_tag_cross_ref` (`note_id`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_tag_cross_ref_tag_id` ON `note_tag_cross_ref` (`tag_id`)"
          )

          // 7. Create note_links table for internal links & automatic backlinks
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_links` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `source_note_id` TEXT NOT NULL,
              `target_note_id` TEXT NOT NULL,
              `label` TEXT NOT NULL,
              `created_at` INTEGER NOT NULL,
              FOREIGN KEY(`source_note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
              FOREIGN KEY(`target_note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_links_source_note_id` ON `note_links` (`source_note_id`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_links_target_note_id` ON `note_links` (`target_note_id`)"
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_note_links_source_note_id_target_note_id` ON `note_links` (`source_note_id`, `target_note_id`)"
          )
        }
      }

    /**
     * Non-destructive migration from Room v2 to v3.
     * Adds `ai_chat_messages` table with FK to `notes(id)` ON DELETE CASCADE
     * and preserves all existing Group 1 and Group 2 data untouched.
     */
    val MIGRATION_2_3: Migration =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `note_id` TEXT,
              `role` TEXT NOT NULL,
              `content` TEXT NOT NULL,
              `model_used` TEXT NOT NULL,
              `timestamp` INTEGER NOT NULL,
              FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_note_id` ON `ai_chat_messages` (`note_id`)"
          )
        }
      }

    /**
     * Non-destructive migration from Room v3 to v4.
     * Adds `note_tapes`, `note_audio_attachments`, and nullable `notes.pdf_uri_path`
     * (checked via PRAGMA table_info so it stays safe even if already present).
     */
    val MIGRATION_3_4: Migration =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_tapes` (
              `id` TEXT NOT NULL,
              `note_id` TEXT NOT NULL,
              `page_index` INTEGER NOT NULL,
              `left` REAL NOT NULL,
              `top` REAL NOT NULL,
              `right` REAL NOT NULL,
              `bottom` REAL NOT NULL,
              `color_hex` TEXT NOT NULL,
              `is_revealed` INTEGER NOT NULL,
              `created_at` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_tapes_note_id` ON `note_tapes` (`note_id`)"
          )

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_audio_attachments` (
              `id` TEXT NOT NULL,
              `note_id` TEXT NOT NULL,
              `file_path` TEXT NOT NULL,
              `duration_ms` INTEGER NOT NULL,
              `transcript` TEXT NOT NULL,
              `created_at` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_audio_attachments_note_id` ON `note_audio_attachments` (`note_id`)"
          )

          var hasPdfColumn = false
          db.query("PRAGMA table_info(`notes`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
              if (nameIdx >= 0 && cursor.getString(nameIdx) == "pdf_uri_path") {
                hasPdfColumn = true
                break
              }
            }
          }
          if (!hasPdfColumn) {
            db.execSQL("ALTER TABLE `notes` ADD COLUMN `pdf_uri_path` TEXT DEFAULT NULL")
          }
        }
      }

    /**
     * Non-destructive migration from Room v4 to v5.
     * Safely adds `sticky_notes` table plus optional columns on `notes` and `categories`
     * for text body, checklists, attached images, Recycle Bin soft delete, reminders, and locks.
     */
    val MIGRATION_4_5: Migration =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `sticky_notes` (
              `id` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `content` TEXT NOT NULL,
              `checklist_json` TEXT NOT NULL,
              `color_key` TEXT NOT NULL,
              `is_pinned` INTEGER NOT NULL,
              `sort_order` INTEGER NOT NULL,
              `reminder_at` INTEGER,
              `is_trashed` INTEGER NOT NULL,
              `trashed_at` INTEGER,
              `is_widget_pinned` INTEGER NOT NULL,
              `created_at` INTEGER NOT NULL,
              `updated_at` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )

          fun addColumnIfMissing(table: String, column: String, definition: String) {
            var exists = false
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
              val nameIdx = cursor.getColumnIndex("name")
              while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx) == column) {
                  exists = true
                  break
                }
              }
            }
            if (!exists) {
              db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $definition")
            }
          }

          addColumnIfMissing("categories", "is_locked", "INTEGER NOT NULL DEFAULT 0")
          addColumnIfMissing("notes", "body_text", "TEXT NOT NULL DEFAULT ''")
          addColumnIfMissing("notes", "checklist_json", "TEXT NOT NULL DEFAULT '[]'")
          addColumnIfMissing("notes", "image_paths_json", "TEXT NOT NULL DEFAULT '[]'")
          addColumnIfMissing("notes", "is_trashed", "INTEGER NOT NULL DEFAULT 0")
          addColumnIfMissing("notes", "trashed_at", "INTEGER DEFAULT NULL")
          addColumnIfMissing("notes", "reminder_at", "INTEGER DEFAULT NULL")
          addColumnIfMissing("notes", "is_locked", "INTEGER NOT NULL DEFAULT 0")
        }
      }

    /**
     * Non-destructive migration from Room v5 to v6.
     * Adds `is_locked` (default 0) to `sticky_notes` so individual sticky notes can be
     * locked and hidden inside the Secret Vault while preserving all existing data.
     */
    val MIGRATION_5_6: Migration =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          var exists = false
          db.query("PRAGMA table_info(`sticky_notes`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
              if (nameIdx >= 0 && cursor.getString(nameIdx) == "is_locked") {
                exists = true
                break
              }
            }
          }
          if (!exists) {
            db.execSQL("ALTER TABLE `sticky_notes` ADD COLUMN `is_locked` INTEGER NOT NULL DEFAULT 0")
          }
        }
      }

    /**
     * Non-destructive migration from Room v6 to v7.
     * Adds `canvas_meta_json` (default '') to `note_pages` for Canvas Layers,
     * floating Text Boxes, and floating Canvas Images while preserving all existing strokes.
     */
    val MIGRATION_6_7: Migration =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          var exists = false
          db.query("PRAGMA table_info(`note_pages`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
              if (nameIdx >= 0 && cursor.getString(nameIdx) == "canvas_meta_json") {
                exists = true
                break
              }
            }
          }
          if (!exists) {
            db.execSQL("ALTER TABLE `note_pages` ADD COLUMN `canvas_meta_json` TEXT NOT NULL DEFAULT ''")
          }
        }
      }

    /**
     * Non-destructive migration from Room v7 to v8.
     * Adds `note_type`, `parent_note_id`, and `rich_page_json` to `notes`
     * to support the dedicated Mini Notion Rich Page editor and sub-pages
     * while leaving all existing Simple Notes and Ink Canvas notes untouched.
     */
    val MIGRATION_7_8: Migration =
      object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
          fun addColumnIfMissing(column: String, definition: String) {
            var exists = false
            db.query("PRAGMA table_info(`notes`)").use { cursor ->
              val nameIdx = cursor.getColumnIndex("name")
              while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx) == column) {
                  exists = true
                  break
                }
              }
            }
            if (!exists) {
              db.execSQL("ALTER TABLE `notes` ADD COLUMN `$column` $definition")
            }
          }
          addColumnIfMissing("note_type", "TEXT NOT NULL DEFAULT 'STANDARD'")
          addColumnIfMissing("parent_note_id", "TEXT DEFAULT NULL")
          addColumnIfMissing("rich_page_json", "TEXT NOT NULL DEFAULT ''")
        }
      }

    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
              )
              .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
