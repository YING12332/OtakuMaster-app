package com.example.otakumaster.data.backup

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.otakumaster.data.db.OtakuDatabase
import java.io.File
import java.util.UUID

/** 清单只从白名单列构建。外来清单在恢复时也要过滤，不能直接替换本地库。 */
internal object AnimeListSnapshot {
    fun export(context: Context, database: OtakuDatabase, target: File) {
        clean(context, target) { out ->
            database.runInTransaction {
                copyRows({ database.openHelper.readableDatabase.query(it) }, out, false)
            }
        }
    }

    fun restore(context: Context, source: File, target: File?, database: OtakuDatabase) {
        SQLiteDatabase.openDatabase(source.path, null, SQLiteDatabase.OPEN_READONLY).use { input ->
            val read: (String) -> Cursor = { input.rawQuery(it, null) }
            if (target == null) {
                database.runInTransaction { copyRows(read, database.openHelper.writableDatabase, true) }
            } else clean(context, target) { copyRows(read, it, false) }
        }
    }

    private fun clean(context: Context, target: File, write: (SupportSQLiteDatabase) -> Unit) {
        val name = "list-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        val room = Room.databaseBuilder(context, OtakuDatabase::class.java, name)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()
        try {
            try {
                room.runInTransaction { write(room.openHelper.writableDatabase) }
            } finally {
                room.close()
            }
            file.copyTo(target, overwrite = true)
        } finally {
            SQLiteDatabase.deleteDatabase(file)
        }
    }

    private fun copyRows(query: (String) -> Cursor, out: SupportSQLiteDatabase, merge: Boolean) {
        val series = mutableMapOf<String, String>()
        val names = mutableMapOf<String, String>()
        val ids = mutableSetOf<String>()
        val titles = mutableSetOf<String>()
        if (merge) {
            out.query("SELECT id,name,isDeleted FROM anime_series").use {
                while (it.moveToNext()) {
                    val id = it.getString(0)
                    if (it.getInt(2) == 0) {
                        series[id] = id
                        names[it.getString(1).trim()] = id
                    } else series[id] = ""
                }
            }
            out.query("SELECT id,title,isDeleted FROM anime").use {
                while (it.moveToNext()) {
                    ids += it.getString(0)
                    if (it.getInt(2) == 0) titles += it.getString(1).trim()
                }
            }
        }
        query("SELECT id,name FROM anime_series WHERE isDeleted=0").use {
            while (it.moveToNext()) {
                val id = it.getString(0)
                val name = it.getString(1)
                if (id in series) continue
                val existing = names[name.trim()]
                if (existing == null) {
                    out.execSQL("INSERT INTO anime_series(id,name,isDeleted,deletedAt,extraJson,createdAt) VALUES(?,?,0,NULL,'{}',0)",
                        arrayOf(id,name))
                    if (merge) names[name.trim()] = id
                }
                series[id] = existing ?: id
            }
        }
        query("SELECT id,title,description,tags,seriesId FROM anime WHERE isDeleted=0").use {
            while (it.moveToNext()) {
                val id = it.getString(0)
                val title = it.getString(1)
                if (merge && (!ids.add(id) || !titles.add(title.trim()))) continue
                val parent = it.getString(4)?.let(series::get)?.takeIf(String::isNotEmpty)
                out.execSQL("""INSERT INTO anime(id,title,description,currentStatus,tags,seriesId,createdAt,isDeleted,deletedAt,extraJson,episode)
                    VALUES(?,?,?,'plan',?,?,0,0,NULL,'{}',0)""",
                    arrayOf(id, title, it.getString(2), it.getString(3), parent))
            }
        }
    }
}
