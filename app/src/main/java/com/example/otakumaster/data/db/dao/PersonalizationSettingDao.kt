package com.example.otakumaster.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.otakumaster.data.db.entities.PersonalizationSettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalizationSettingDao {
    @Query("SELECT `value` FROM personalization_settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT `value` FROM personalization_settings WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Upsert
    suspend fun upsert(setting: PersonalizationSettingEntity)

    @Query("SELECT * FROM personalization_settings WHERE `key` IN (:keys)")
    fun observeSettings(keys: List<String>): Flow<List<PersonalizationSettingEntity>>

    @Upsert
    suspend fun upsertAll(settings: List<PersonalizationSettingEntity>)

    @Query("DELETE FROM personalization_settings WHERE `key` = :key")
    suspend fun remove(key: String)

    @Transaction
    suspend fun saveWallpaper(settings: List<PersonalizationSettingEntity>, removeKey: String?) {
        upsertAll(settings)
        if (removeKey != null) remove(removeKey)
    }
}
