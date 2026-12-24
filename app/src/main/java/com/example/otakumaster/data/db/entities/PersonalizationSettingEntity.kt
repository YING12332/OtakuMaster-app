package com.example.otakumaster.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 每个设置项占一行。键和值使用稳定的字符串，与显示文案无关。 */
@Entity(tableName = "personalization_settings")
data class PersonalizationSettingEntity(
    @PrimaryKey val key: String,
    val value: String
)
