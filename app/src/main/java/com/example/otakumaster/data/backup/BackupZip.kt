package com.example.otakumaster.data.backup

import android.util.Log
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 负责把需要的内容写入 zip（.otaku_backup 本质就是 zip）。
 *
 * 目标结构（固定，不套根目录）：
 * manifest.json
 * db/otaku_master.db
 */
object BackupZip {
    const val MAX_DB = 256L * 1024 * 1024
    private const val MAX_MANIFEST = 256 * 1024

    private const val TAG = "BackupZip"

    /** zip 内数据库文件固定路径：导入时无需猜测文件名，兼容性更强。 */
    private const val ZIP_DB_PATH = "db/otaku_master.db"

    /** zip 内 manifest 固定路径。 */
    private const val ZIP_MANIFEST_PATH = "manifest.json"

    /**
     * 从备份文件中读取 manifest.json 内容。
     *
     * 业务失败场景：
     * - 备份文件不是合法 zip
     * - 缺少 manifest.json
     */
    fun readManifestJson(backupFile: File): String {
        try {
            Log.d(TAG, "read manifest start file=${backupFile.absolutePath} size=${backupFile.length()}")
            ZipFile(backupFile).use { zip ->
                val names = mutableSetOf<String>()
                for (item in zip.entries()) {
                    val valid = when (item.name) {
                        ZIP_MANIFEST_PATH -> item.size in 1L..MAX_MANIFEST.toLong()
                        ZIP_DB_PATH -> item.size in 1L..MAX_DB
                        "db/" -> item.size == 0L
                        else -> false
                    }
                    if (!valid || !names.add(item.name)) throw BackupCorruptedException("存档包含异常或重复文件")
                }
                if (ZIP_DB_PATH !in names) throw BackupCorruptedException("存档缺少数据库")
                val entry = zip.getEntry(ZIP_MANIFEST_PATH)
                    ?: throw BackupCorruptedException("备份文件损坏：缺少 $ZIP_MANIFEST_PATH")

                zip.getInputStream(entry).use { input ->
                    val bytes = input.readNBytes(MAX_MANIFEST + 1)
                    if (bytes.size > MAX_MANIFEST) throw BackupCorruptedException("存档清单过大")
                    Log.d(TAG, "read manifest success bytes=${bytes.size}")
                    return bytes.toString(Charsets.UTF_8)
                }
            }
        } catch (e: BackupException) {
            Log.e(TAG, "read manifest business failed", e)
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "read manifest failed", e)
            throw BackupCorruptedException("备份文件损坏：无法读取 manifest.json", e)
        }
    }

    /**
     * 从备份文件中解压数据库到指定目标文件。
     *
     * @param dstFile 目标文件（通常是 cacheDir 下的临时文件）
     */
    fun extractDbToFile(backupFile: File, dstFile: File, expectedSize: Long) {
        try {
            Log.d(TAG, "extract db start file=${backupFile.absolutePath} dst=${dstFile.absolutePath}")
            if (dstFile.exists()) dstFile.delete()
            dstFile.parentFile?.mkdirs()

            ZipFile(backupFile).use { zip ->
                val entry = zip.getEntry(ZIP_DB_PATH)
                    ?: throw BackupCorruptedException("备份文件损坏：缺少 $ZIP_DB_PATH")

                if (expectedSize !in 1L..MAX_DB || entry.size != expectedSize || expectedSize > dstFile.parentFile!!.usableSpace) {
                    throw BackupVerificationFailedException("存档大小异常或可用空间不足")
                }
                zip.getInputStream(entry).use { input ->
                    FileOutputStream(dstFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var remaining = expectedSize
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            remaining -= n
                            if (remaining < 0) throw BackupVerificationFailedException("存档数据超出声明大小")
                            output.write(buffer, 0, n)
                        }
                        output.fd.sync()
                    }
                }
            }
            Log.d(TAG, "extract db success dstSize=${dstFile.length()}")
        } catch (e: BackupException) {
            Log.e(TAG, "extract db business failed", e)
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "extract db failed", e)
            throw BackupCorruptedException("备份文件损坏：无法解压数据库文件", e)
        }
    }

    /** 保留旧版及未知清单字段，数据库解包大小和摘要需与原存档一致。 */
    internal fun copyWithTitle(source: LocalArchive, target: File, name: String) {
        val json = org.json.JSONObject(readManifestJson(source.file)).put("displayName", name)
        val db = File.createTempFile("rename-", ".tmp", target.parentFile)
        try {
            val entry = source.manifest.files.single()
            extractDbToFile(source.file, db, entry.size)
            if (!BackupRepository.sha256Hex(db).equals(entry.sha256, true))
                throw BackupVerificationFailedException("存档内容已变化，请重新检查")
            writeBackupZip(target, json.toString(), db)
        } finally {
            db.delete()
        }
    }

    /**
     * 写入备份压缩包。
     *
     * @param tmpFile 临时输出文件（建议 *.tmp），写完后由上层 rename 成正式文件
     * @param manifestJson manifest.json 的内容（UTF-8）
     * @param dbFile 要打包的数据库文件（otaku_master.db）
     */
    fun writeBackupZip(
        tmpFile: File,
        manifestJson: String,
        dbFile: File
    ) {
        if (dbFile.length() !in 1L..MAX_DB || manifestJson.toByteArray().size > MAX_MANIFEST)
            throw BackupCorruptedException("存档内容超过大小上限")
        if (tmpFile.exists()) tmpFile.delete()
        tmpFile.parentFile?.mkdirs()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpFile))).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifestJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(ZIP_DB_PATH))
            FileInputStream(dbFile).use { input ->
                input.copyTo(zip)
            }
            zip.closeEntry()
        }
        Log.d(TAG, "write zip success tmpSize=${tmpFile.length()}")
    }
}

