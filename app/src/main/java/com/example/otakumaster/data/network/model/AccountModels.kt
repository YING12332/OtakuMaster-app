package com.example.otakumaster.data.network.model

internal class Credentials(val username: String, val password: String)
internal class PasswordChange(val currentPassword: String, val newPassword: String)
internal class Deactivation(val password: String)

internal data class Profile(
    val uid: String,
    val username: String,
    val level: String,
    // 区分服务器明确返回 false 与字段缺失，入库前统一校验。
    val canContribute: Boolean?,
    val mustChangePassword: Boolean?,
    val createdAt: Long,
    val avatarVersion: String?
)

// 避免 data class 自动生成包含凭证的 toString。
internal class Session(val accessToken: String, val expiresAt: Long, val user: Profile)

internal class ClientConfig(
    val registrationEnabled: Boolean,
    val maxBackupBytes: Long,
    val maxCoverBytes: Long,
    val coverMime: String,
    val coverWidth: Int,
    val coverHeight: Int,
    val readFormatVersions: List<Int>,
    val writeFormatVersion: Int
)
