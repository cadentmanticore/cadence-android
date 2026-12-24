package com.cadentelite.cadence.downloads

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.model.fnv64
import com.cadentelite.cadence.playback.resolver.PlaybackResolution
import com.cadentelite.cadence.settings.CadenceJson
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.Request

/** Offline copies, only from providers that permit it: your own servers and the Internet Archive. */
class Downloads(context: Context) {
    private val app = context.applicationContext
    private val folder = File(app.filesDir, "downloads").apply { mkdirs() }
    private val index = File(folder, "index.json")
    private val state = MutableStateFlow(read())
    val tracks: StateFlow<List<Track>> = state

    fun allowed(track: Track) = track.source in setOf(TrackSourceIds.SUBSONIC, TrackSourceIds.JELLYFIN, TrackSourceIds.INTERNET_ARCHIVE)

    fun file(track: Track) = File(folder, "%016x.audio".format(fnv64(track.mediaId)))

    fun localUri(track: Track): String? = file(track).takeIf { it.isFile }?.let { android.net.Uri.fromFile(it).toString() }

    private fun read(): List<Track> = runCatching { CadenceJson.decodeFromString<List<Track>>(index.readText()) }.getOrDefault(emptyList())

    @Synchronized
    private fun write(list: List<Track>) {
        index.writeText(CadenceJson.encodeToString(list))
        state.value = list
    }

    @Synchronized
    fun add(track: Track) = write(state.value.filter { it.mediaId != track.mediaId } + track)

    @Synchronized
    fun remove(track: Track) {
        file(track).delete()
        write(state.value.filter { it.mediaId != track.mediaId })
    }

    fun clear() {
        folder.listFiles()?.forEach { it.delete() }
        state.value = emptyList()
    }

    fun size(): Long = folder.listFiles()?.sumOf { it.length() } ?: 0L

    fun enqueue(track: Track) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf("track" to CadenceJson.encodeToString(track)))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork("download-${track.mediaId}", ExistingWorkPolicy.KEEP, request)
    }
}

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val container = (applicationContext as CadenceApp).container
        val track = runCatching { CadenceJson.decodeFromString<Track>(inputData.getString("track")!!) }.getOrNull()
            ?: return@withContext Result.failure()
        if (!container.downloads.allowed(track)) return@withContext Result.failure()
        val url = (container.resolver.resolve(track) as? PlaybackResolution.Resolved)?.uri ?: return@withContext Result.failure()
        val target = container.downloads.file(track)
        val partial = File(target.path + ".part")
        try {
            container.http.newBuilder().callTimeout(java.time.Duration.ofMinutes(9)).build()
                .newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@withContext Result.failure()
                    partial.outputStream().use { out -> response.body!!.byteStream().copyTo(out) }
                }
            if (!partial.renameTo(target)) return@withContext Result.failure()
            container.downloads.add(track)
            Result.success()
        } catch (_: java.io.IOException) {
            partial.delete()
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
