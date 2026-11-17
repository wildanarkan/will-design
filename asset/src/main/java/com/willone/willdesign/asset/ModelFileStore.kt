package com.willone.willdesign.asset

import android.content.Context
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** File layout of the model cache: `no_backup/models/<designId>/v<version>.glb` (+ `.part`, `.etag`). */
@Singleton
class ModelFileStore @Inject constructor(@ApplicationContext context: Context) {
    private val root = File(context.noBackupFilesDir, "models")

    fun dir(designId: String) = File(root, sanitize(designId))
    fun finalFile(designId: String, version: Int) = File(dir(designId), "v$version.glb")
    fun partFile(designId: String, version: Int) = File(dir(designId), "v$version.glb.part")
    fun etagFile(designId: String, version: Int) = File(dir(designId), "v$version.glb.etag")

    /** Removes files of other versions (stale content) for a design. */
    fun pruneOtherVersions(designId: String, keepVersion: Int) {
        dir(designId).listFiles()?.forEach { f -> if (!f.name.startsWith("v$keepVersion.")) f.delete() }
    }

    fun deleteAll(designId: String) {
        dir(designId).deleteRecursively()
    }

    fun freeBytes(): Long {
        root.mkdirs()
        return StatFs(root.absolutePath).availableBytes
    }

    private fun sanitize(id: String) = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
