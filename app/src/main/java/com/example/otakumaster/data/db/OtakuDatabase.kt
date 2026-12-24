package com.example.otakumaster.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.otakumaster.data.db.dao.AnimeDao
import com.example.otakumaster.data.db.dao.AnimeSeriesDao
import com.example.otakumaster.data.db.dao.AnimeStatusEventDao
import com.example.otakumaster.data.db.dao.AnimeTextEntryDao
import com.example.otakumaster.data.db.dao.AppVersionDao
import com.example.otakumaster.data.db.dao.PersonalizationSettingDao
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.db.entities.AppVersionEntity
import com.example.otakumaster.data.db.entities.PersonalizationSettingEntity

/**
 * OtakuMaster 的 Room 数据库主入口
 * 所有数据表（Entity）都需要在这里注册
 * version 用于数据库结构升级（V1 先固定为 1）
 */
@Database(
    entities = [
        AppVersionEntity::class,        // 版本表
        AnimeEntity::class,             // 番剧主表
        AnimeSeriesEntity::class,       // 系列表
        AnimeStatusEventEntity::class,  // 状态时间线表
        AnimeTextEntryEntity::class,    // 文本表
        PersonalizationSettingEntity::class // 个性化设置
    ],
    version = 7,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        // 5 → 6 沿用下方的手动迁移。6 → 7 仅增加空的个性化设置表。
        AutoMigration(from = 6, to = 7)
    ]
)

@TypeConverters(Converters::class) // tags: List<String> 需要转换器
abstract class OtakuDatabase : RoomDatabase() {
    // 后续会在这里声明 Dao，例如 appVersionDao()
    // 版本信息表 Dao
    abstract fun appVersionDao(): AppVersionDao
    abstract fun animeDao(): AnimeDao
    abstract fun animeSeriesDao(): AnimeSeriesDao
    abstract fun animeStatusEventDao(): AnimeStatusEventDao
    abstract fun animeTextEntryDao(): AnimeTextEntryDao
    abstract fun personalizationSettingDao(): PersonalizationSettingDao

    companion object {
        @Volatile
        private var INSTANCE: OtakuDatabase? = null
        // @Volatile：保证多线程下 INSTANCE 的可见性，防止拿到旧值

        /**
         * V5 -> V6
         *
         * 修复旧版本添加番剧时重复执行两次状态事件写入的问题。
         *
         * 旧版本产生的重复数据中：
         * - id 不同
         * - animeId 相同
         * - status 相同
         * - changedAt 相同
         * - extraJson 相同
         *
         * 每组重复记录只保留一条，其余删除。
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    DELETE FROM anime_status_event
                    WHERE id NOT IN (
                        SELECT MIN(id)
                        FROM anime_status_event
                        GROUP BY animeId, status, changedAt, extraJson
                    )
                    """.trimIndent()
                )
            }
        }

        fun get(context: Context): OtakuDatabase {
            return INSTANCE ?: synchronized(this) {
                // synchronized：保证同一时间只有一个线程创建数据库
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext, // 必须用 applicationContext，避免内存泄漏
                    OtakuDatabase::class.java,
                    "otaku_master.db"
                )
//                    .fallbackToDestructiveMigration()
                    .addMigrations(MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * 关闭并清空 Room 单例。
         *
         * 导入功能会直接替换数据库文件；在替换前必须关闭连接，否则可能出现：
         * - Windows/部分设备上文件被占用导致复制失败
         * - 替换后仍然读到旧连接缓存的数据
         */
        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
