package com.example.otakumaster.data.network

import com.example.otakumaster.data.network.model.Profile
import java.io.File
import java.io.IOException
import java.security.MessageDigest

internal const val MAX_AVATAR_BYTES = 512 * 1024

internal class Avatar(val uid: String, val version: String, val bytes: ByteArray) {
    fun matches(profile: Profile?) = profile?.uid == uid &&
        profile.avatarVersion == version && profile.mustChangePassword == false
}

internal fun ByteArray.avatarHash(): String =
    MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

/** 私有目录只保留当前账号的一个版本。文件名不直接使用服务端标识。 */
internal class AvatarCache(private val directory: File) {
    private fun file(uid: String, version: String) =
        File(directory, (uid + ":" + version).encodeToByteArray().avatarHash() + ".webp")

    fun clear() {
        directory.listFiles()?.filter { it.extension == "webp" }?.forEach { it.delete() }
    }

    fun read(user: Profile): Avatar? {
        val version = user.avatarVersion ?: return null
        val source = file(user.uid, version)
        if (source.length() !in 1L..MAX_AVATAR_BYTES.toLong()) return null
        return try {
            val bytes = source.readBytes()
            if (bytes.avatarHash() == version) Avatar(user.uid, version, bytes) else null
        } catch (_: IOException) { null }
    }

    fun save(avatar: Avatar) {
        clear()
        try {
            directory.mkdirs()
            file(avatar.uid, avatar.version).writeBytes(avatar.bytes)
        } catch (_: IOException) {
            // 缓存不可写时仍可展示本次下载，之后按版本重新获取。
        }
    }
}
