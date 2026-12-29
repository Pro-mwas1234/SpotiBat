/*
 * SpotiBat (2026) | GPL-3.0 License
 */

package re.muwmix.yuma.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

data class OldSpotiBatImportResult(
    val imported: Int,
    val skipped: Int,
)

/**
 * Copies the songs saved by old SpotiBat (package com.mwask.bat, files named "*.audio" in
 * "offline_audio") into the public Music/SpotiBat folder as playable MP3 files.
 */
object OldSpotiBatImporter {
    private const val OLD_PREFS = "spotibat_offline"
    private const val KEY_TRACKS = "tracks"
    private const val KEY_ROOT = "storage_root"
    private const val OLD_AUDIO_DIR = "offline_audio"
    private const val TARGET_FOLDER = "SpotiBat"
    private const val MIME_MP3 = "audio/mpeg"

    private data class OldTrack(
        val uri: String,
        val title: String,
        val artists: String,
    )

    suspend fun importDownloads(context: Context): OldSpotiBatImportResult =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val dirs = oldAudioDirs(app)
            val tracks = readIndex(app)
            val sources = ArrayList<Pair<File, String>>()

            for (track in tracks) {
                val base = safeName(track.uri)
                val file =
                    dirs.asSequence()
                        .map { File(it, "$base.audio") }
                        .firstOrNull { it.isFile }
                        ?: continue
                val display =
                    buildString {
                        val artist = track.artists.trim()
                        val title = track.title.trim()
                        if (artist.isNotBlank()) append(artist).append(" - ")
                        append(title.ifBlank { base })
                    }
                sources += file to display
            }

            if (sources.isEmpty()) {
                dirs.forEach { dir ->
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && file.name.endsWith(".audio")) {
                            sources += file to file.name.removeSuffix(".audio")
                        }
                    }
                }
            }

            if (sources.isEmpty()) return@withContext OldSpotiBatImportResult(0, 0)

            val existing = existingNames(app)
            val usedNames = HashSet<String>()
            var imported = 0
            var skipped = 0

            for ((file, rawName) in sources) {
                val base = sanitizeFileName(rawName).take(120).ifBlank { "track" }
                var name = "$base.mp3"
                if (name.lowercase() in existing) {
                    skipped++
                    continue
                }
                var counter = 2
                while (name.lowercase() in usedNames) {
                    name = "$base ($counter).mp3"
                    counter++
                }
                val ok = runCatching { copyToMusic(app, file, name) }.getOrDefault(false)
                if (ok) {
                    imported++
                    usedNames += name.lowercase()
                } else {
                    skipped++
                }
            }

            OldSpotiBatImportResult(imported, skipped)
        }

    private fun oldAudioDirs(app: Context): List<File> {
        val roots = ArrayList<File>()
        roots += File(app.filesDir, OLD_AUDIO_DIR)
        val prefs = app.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_ROOT, null)?.takeIf { it.isNotBlank() }?.let { storedRoot ->
            roots += File(File(storedRoot), OLD_AUDIO_DIR)
        }
        app.getExternalFilesDirs(null).filterNotNull().forEach { dir ->
            roots += File(dir, "$TARGET_FOLDER/$OLD_AUDIO_DIR")
            roots += File(dir, OLD_AUDIO_DIR)
        }
        return roots.filter { it.isDirectory }.distinctBy { it.absolutePath }
    }

    private fun readIndex(app: Context): List<OldTrack> {
        val prefs = app.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val tracks = ArrayList<OldTrack>(array.length())
        for (i in 0 until array.length()) {
            val node = array.optJSONObject(i) ?: continue
            val uri = node.optString("uri")
            if (uri.isBlank()) continue
            tracks +=
                OldTrack(
                    uri = uri,
                    title = node.optString("title"),
                    artists = node.optString("artists"),
                )
        }
        return tracks
    }

    private fun safeName(uri: String): String = uri.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun existingNames(app: Context): Set<String> {
        val names = HashSet<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val relativePath = "${Environment.DIRECTORY_MUSIC}/$TARGET_FOLDER/"
            app.contentResolver
                .query(
                    collection,
                    arrayOf(MediaStore.Audio.Media.DISPLAY_NAME),
                    "${MediaStore.Audio.Media.RELATIVE_PATH}=?",
                    arrayOf(relativePath),
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        cursor.getString(0)?.lowercase()?.let(names::add)
                    }
                }
        } else {
            legacyTargetDir(app).listFiles()?.forEach { file ->
                if (file.isFile) names += file.name.lowercase()
            }
        }
        return names
    }

    private fun copyToMusic(app: Context, source: File, displayName: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values =
                ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Audio.Media.MIME_TYPE, MIME_MP3)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$TARGET_FOLDER/")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            val uri = resolver.insert(collection, values) ?: return false
            try {
                val output =
                    resolver.openOutputStream(uri) ?: throw IllegalStateException("No output stream")
                output.use { out -> source.inputStream().use { input -> input.copyTo(out) } }
                val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                return true
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                return false
            }
        } else {
            val targetDir = legacyTargetDir(app)
            if (!targetDir.isDirectory && !targetDir.mkdirs()) return false
            val target = File(targetDir, displayName)
            source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            MediaScannerConnection.scanFile(app, arrayOf(target.absolutePath), arrayOf(MIME_MP3), null)
            return true
        }
    }

    private fun legacyTargetDir(app: Context): File =
        File(app.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: app.filesDir, TARGET_FOLDER)
}
