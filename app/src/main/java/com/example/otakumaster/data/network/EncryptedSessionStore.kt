package com.example.otakumaster.data.network

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.otakumaster.data.network.model.Session
import com.google.gson.Gson
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 仅存放在 noBackupFilesDir。文件前 12 字节为每次加密由 Keystore 生成的 IV。 */
internal class EncryptedSessionStore(file: File) : SessionStore {
    private val storage = AtomicFile(file)
    private val gson = Gson()
    private val alias = "otakumaster.session.v1"

    private fun key(): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    override fun read(): Session? {
        if (!storage.baseFile.exists()) return null
        return try {
            val bytes = storage.readFully()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            val json = cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
            gson.fromJson(json, Session::class.java)
        } catch (e: Exception) {
            // 密钥失效、文件损坏等情况回到游客状态，绝不退回明文存储。
            storage.delete()
            null
        }
    }

    override fun write(value: Session?) {
        if (value == null) {
            storage.delete()
            check(!storage.baseFile.exists())
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(gson.toJson(value).encodeToByteArray())
        val output = storage.startWrite()
        try {
            output.write(cipher.iv)
            output.write(encrypted)
            storage.finishWrite(output)
        } catch (e: Exception) {
            storage.failWrite(output)
            throw e
        }
    }
}
