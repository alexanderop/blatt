package io.github.alexanderop.blatt.app.runtime

import android.app.Application
import android.app.job.*
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import io.github.alexanderop.blatt.app.elm.*
import io.github.alexanderop.blatt.app.state.Library
import io.github.alexanderop.blatt.feature.dictionary.platform.lookup
import java.util.concurrent.Executors
import kotlinx.serialization.json.Json

class Blatt : Application() {
    private val storage by lazy { getSharedPreferences("library", MODE_PRIVATE) }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var running = false
    private var finishJob: ((Boolean) -> Unit)? = null
    private val attempted = mutableSetOf<String>()
    var model by mutableStateOf(Model(Library()))
        private set
    var readError by mutableStateOf(false)
        private set

    override fun onCreate() {
        super.onCreate()
        val saved = storage.getString("v1", null) ?: return
        try {
            model = Model(Json.decodeFromString<Library>(saved))
        } catch (_: IllegalArgumentException) {
            readError = true
            return
        }
        if (model.library.words.any { it.pending }) schedule()
    }

    fun dispatch(msg: Msg) {
        if (readError) return
        val change = update(model, msg, System.currentTimeMillis())
        model = change.model
        for (cmd in change.commands) when (cmd) {
            Cmd.STORE -> storage.edit().putString("v1", Json.encodeToString(model.library)).apply()
            Cmd.LOOKUP -> {
                schedule()
                drain()
            }
        }
    }

    private fun schedule() {
        val jobs = getSystemService(JobScheduler::class.java)
        if (jobs.getPendingJob(1) == null) {
            jobs.schedule(JobInfo.Builder(1, ComponentName(this, LookupJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
        }
    }

    fun startJob(done: (Boolean) -> Unit) {
        finishJob = done
        main.post { drain() }
    }

    fun stopJob() { finishJob = null }

    // One network request at a time. Only the main thread applies replies.
    private fun drain() {
        if (running) return
        val pending = model.library.words.filter { it.pending }
        val word = pending.firstOrNull { it.lookupId !in attempted }
        if (word == null) {
            attempted.clear()
            finishJob?.invoke(pending.isNotEmpty())
            finishJob = null
            return
        }
        attempted.add(word.lookupId)
        running = true
        worker.execute {
            val result = runCatching { lookup(word.term) }.getOrNull()
            main.post {
                if (result != null) dispatch(Msg.Result(word.lookupId, result.first, result.second))
                running = false
                drain()
            }
        }
    }
}

class LookupJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        (application as Blatt).startJob { retry -> jobFinished(params, retry) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        (application as Blatt).stopJob()
        return true
    }
}
