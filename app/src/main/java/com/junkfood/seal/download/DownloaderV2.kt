package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ShortVideoResolver
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.component1
import kotlin.collections.component2
import kotlin.collections.set
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"

private const val BACKUP_DEBOUNCE_MS = 1500L
private const val UI_PROGRESS_THROTTLE_MS = 250L
private const val UI_PROGRESS_MIN_PCT_INTERVAL_MS = 150L
private const val NOTIFY_PROGRESS_THROTTLE_MS = 1000L
private const val ERROR_MESSAGE_MAX_LEN = 2000

private fun makeError(
    throwable: Throwable,
    action: Task.RestartableAction,
): Error {
    val rawMessage =
        throwable.message?.takeIf { it.isNotBlank() }
            ?: throwable.cause?.message?.takeIf { it.isNotBlank() }
            ?: throwable.toString()
    return Error(
        throwable = throwable,
        action = action,
        errorMessage = rawMessage.trim().take(ERROR_MESSAGE_MAX_LEN).ifBlank { null },
    )
}

private fun buildBackupSignature(map: Map<Task, Task.State>): String =
    map.entries
        .sortedBy { it.key.id }
        .joinToString(separator = "\n") { (task, state) ->
            val ds = state.downloadState
            val dsSig =
                when (ds) {
                    is Running -> "Running:${ds.action::class.simpleName}"
                    is FetchingInfo -> "FetchingInfo:${ds.action::class.simpleName}"
                    is Canceled -> "Canceled:${ds.action::class.simpleName}:${ds.progress?.let { (it * 100).toInt() }}"
                    is Error -> "Error:${ds.action::class.simpleName}:${ds.errorMessage.orEmpty()}"
                    is Completed -> "Completed:${ds.filePath.orEmpty()}"
                    Idle -> "Idle"
                    ReadyWithInfo -> "ReadyWithInfo"
                }
            val vs = state.viewState
            "${task.id}|$dsSig|${state.videoInfo != null}|${vs.title}|${vs.uploader}|${vs.url}|${vs.extractorKey}|${vs.thumbnailUrl.orEmpty()}|${vs.duration}|${vs.fileSizeApprox}|${vs.videoFormats?.size ?: -1}|${vs.audioOnlyFormats?.size ?: -1}"
        }

private fun downloadErrorTextId(throwable: Throwable): Int {
    val msg = throwable.message.orEmpty()
    return when {
        msg.contains("LOW_STORAGE", ignoreCase = true) ||
            msg.contains("No space left", ignoreCase = true) ||
            msg.contains("ENOSPC", ignoreCase = true) -> R.string.diag_low_storage_title
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager() &&
            msg.contains("Permission denied", ignoreCase = true) ->
            R.string.download_error_permission_denied
        else -> R.string.download_error_msg
    }
}

interface DownloaderV2 {
    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun restart(task: Task)

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    fun remove(task: Task): Boolean

    fun retryAllRestartable(): Int

    fun clearCompleted(): Int

    fun cancelAllActive(): Int

    fun clearAll(): Int

    fun schedulePending()
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean {
        return false
    }

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean {
        return true
    }

    override fun retryAllRestartable(): Int = 0

    override fun clearCompleted(): Int = 0

    override fun cancelAllActive(): Int = 0

    override fun clearAll(): Int = 0

    override fun schedulePending() {}
}

/**
 * TODO:
 *     - Notification
 *     - Custom commands
 *     - States for ViewModels
 */
@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val snapshotFlow = snapshotFlow { taskStateMap.toMap() }
    private val lastUiProgressEmitMs = ConcurrentHashMap<String, Long>()
    private val lastUiProgressPct = ConcurrentHashMap<String, Int>()
    private val lastNotifyProgressMs = ConcurrentHashMap<String, Long>()

    private fun clearProgressThrottle(taskId: String) {
        lastUiProgressEmitMs.remove(taskId)
        lastUiProgressPct.remove(taskId)
        lastNotifyProgressMs.remove(taskId)
    }

    init {
        scope.launch(Dispatchers.Default) {
            snapshotFlow
                .onEach { doYourWork() }
                .map { it.countRunning() }
                .distinctUntilChanged()
                .collect { if (it > 0) App.startService() else App.stopService() }
        }

        scope.launch(Dispatchers.IO) {
            // don't write before we read
            enqueueFromBackup()

            snapshotFlow
                .map { map -> map.filter { it.value.downloadState !is Completed } }
                .distinctUntilChangedBy { map -> buildBackupSignature(map) }
                .debounce(BACKUP_DEBOUNCE_MS)
                .collect { PreferenceUtil.encodeTaskListBackup(it) }
        }
    }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val hasInfo = state.videoInfo != null
                    val downloadState =
                        when (preState) {
                            is FetchingInfo,
                            Idle -> {
                                Canceled(action = FetchInfo)
                            }
                            is Running -> {
                                Canceled(
                                    action = if (hasInfo) Download else FetchInfo,
                                    progress = preState.progress,
                                )
                            }

                            ReadyWithInfo -> {
                                Canceled(
                                    action = if (hasInfo) Download else FetchInfo,
                                    progress = null,
                                )
                            }
                            else -> {
                                preState
                            }
                        }
                    state.copy(downloadState = downloadState)
                }
        taskList.forEach(::enqueue)
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    private fun cellularDisabledMessage(): String =
        App.context.getString(R.string.download_disabled_with_cellular)

    private fun Task.restartActionFor(state: DownloadState): Task.RestartableAction =
        if (type is TypeInfo.CustomCommand) FetchInfo
        else if (state == ReadyWithInfo || state is Running) Download else FetchInfo

    override fun enqueue(task: Task) {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = cellularDisabledMessage()
            taskStateMap +=
                task to
                    Task.State(
                        downloadState =
                            makeError(throwable = IllegalStateException(message), action = FetchInfo),
                        videoInfo = null,
                        viewState = Task.ViewState(url = task.url, title = task.url),
                    )
            ToastUtil.makeToastSuspend(message)
            return
        }
        taskStateMap +=
            task to Task.State(Idle, null, Task.ViewState(url = task.url, title = task.url))
    }

    override fun enqueue(task: Task, state: Task.State) {
        if (
            !PreferenceUtil.isNetworkAvailableForDownload() &&
                (state.downloadState == Idle || state.downloadState == ReadyWithInfo)
        ) {
            val message = cellularDisabledMessage()
            taskStateMap +=
                task to
                    state.copy(
                        downloadState =
                            makeError(
                                throwable = IllegalStateException(message),
                                action = task.restartActionFor(state.downloadState),
                            )
                    )
            ToastUtil.makeToastSuspend(message)
            return
        }
        taskStateMap += task to state
    }

    /**
     * Stops any active execution for [task] before removing it from the queue map.
     *
     * @return true if the task was removed
     */
    override fun remove(task: Task): Boolean {
        val current = taskStateMap[task] ?: return false
        if (current.downloadState is DownloadState.Cancelable) {
            task.cancelImpl()
        }
        clearProgressThrottle(task.id)
        return taskStateMap.remove(task) != null
    }

    override fun cancel(task: Task): Boolean = task.cancelImpl()

    override fun restart(task: Task) {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            ToastUtil.makeToastSuspend(cellularDisabledMessage())
            return
        }
        task.restartImpl()
    }

    override fun retryAllRestartable(): Int {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            ToastUtil.makeToastSuspend(cellularDisabledMessage())
            return 0
        }
        val targets =
            taskStateMap.entries
                .filter { it.value.downloadState is DownloadState.Restartable }
                .map { it.key }
        targets.forEach { it.restartImpl() }
        return targets.size
    }

    override fun clearCompleted(): Int {
        val targets =
            taskStateMap.entries
                .filter { it.value.downloadState is Completed }
                .map { it.key }
        targets.forEach {
            clearProgressThrottle(it.id)
            taskStateMap.remove(it)
        }
        return targets.size
    }

    override fun cancelAllActive(): Int {
        val targets =
            taskStateMap.entries
                .filter { (_, state) ->
                    val ds = state.downloadState
                    ds is DownloadState.Cancelable || ds == Idle || ds == ReadyWithInfo
                }
                .map { it.key }
        targets.forEach { it.cancelImpl() }
        return targets.size
    }

    override fun clearAll(): Int {
        val targets = taskStateMap.keys.toList()
        targets.forEach { task ->
            val ds = taskStateMap[task]?.downloadState
            if (ds is DownloadState.Cancelable) {
                task.cancelImpl()
            }
            clearProgressThrottle(task.id)
            NotificationUtil.cancelNotification(task.notificationId)
            taskStateMap.remove(task)
        }
        return targets.size
    }

    override fun schedulePending() {
        scope.launch(Dispatchers.Default) { doYourWork() }
    }

    private fun Task.stateOrNull(): Task.State? = taskStateMap[this]

    private fun Task.updateStateIfPresent(transform: (Task.State) -> Task.State): Boolean {
        val prevState = taskStateMap[this] ?: return false
        taskStateMap[this] = transform(prevState)
        return true
    }

    private var Task.downloadState: DownloadState
        get() = taskStateMap[this]?.downloadState ?: Canceled(action = FetchInfo)
        set(value) {
            updateStateIfPresent { it.copy(downloadState = value) }
        }

    private val Task.infoOrNull: VideoInfo?
        get() = taskStateMap[this]?.videoInfo

    private val Task.titleOrUrl: String
        get() = taskStateMap[this]?.viewState?.title ?: url

    private val Task.notificationId: Int
        get() = id.hashCode()

    /** Processes pending tasks, prioritizing downloads. */
    @Synchronized
    private fun doYourWork() {
        val maxConcurrency = PreferenceUtil.getMaxConcurrentDownloads()
        val runningCount = taskStateMap.countRunning()
        if (runningCount >= maxConcurrency) return

        val pendingEntries =
            taskStateMap.entries
                .filter { (_, state) ->
                    state.downloadState == ReadyWithInfo || state.downloadState == Idle
                }
                .sortedBy { (_, state) -> state.downloadState }
        if (pendingEntries.isEmpty()) return

        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = cellularDisabledMessage()
            pendingEntries.forEach { (task, state) ->
                task.downloadState =
                    makeError(
                        throwable = IllegalStateException(message),
                        action = task.restartActionFor(state.downloadState),
                    )
            }
            return
        }

        val availableSlots = maxConcurrency - runningCount
        pendingEntries.take(availableSlots).forEach { (task, state) ->
            when (state.downloadState) {
                Idle -> task.prepare()
                ReadyWithInfo -> task.download()
                else -> {}
            }
        }
    }

    private fun Task.prepare() {
        check(downloadState == Idle)
        if (type is TypeInfo.CustomCommand) {
            execute()
        } else {
            fetchInfo()
        }
    }

    private fun Task.fetchInfo() {
        check(downloadState == Idle)
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        val job =
            scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                DownloadUtil.fetchVideoInfoFromUrl(
                        url = url,
                        playlistIndex = playlistIndex,
                        preferences = preferences,
                        taskKey = id,
                    )
                    .onSuccess { fetchedInfo ->
                        updateStateIfPresent {
                            it.copy(
                                videoInfo = fetchedInfo,
                                downloadState = ReadyWithInfo,
                                viewState = Task.ViewState.fromVideoInfo(fetchedInfo),
                            )
                        }
                    }
                    .onFailure { throwable ->
                        if (
                            throwable is YoutubeDL.CanceledException ||
                                throwable is CancellationException
                        ) {
                            return@onFailure
                        }
                        if (stateOrNull() == null) return@onFailure
                        task.downloadState = makeError(throwable = throwable, action = FetchInfo)
                        NotificationUtil.notifyError(
                            title = titleOrUrl,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
            }
        if (updateStateIfPresent { it.copy(downloadState = FetchingInfo(job = job, taskId = id)) }) {
            job.start()
        } else {
            job.cancel()
        }
    }

    private fun Task.download() {
        if (type is TypeInfo.CustomCommand) {
            downloadState = Idle
            execute()
            return
        }
        val videoInfo = infoOrNull
        check(downloadState == ReadyWithInfo && videoInfo != null)
        val job =
            scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                DownloadUtil.downloadVideo(
                        videoInfo = videoInfo,
                        taskId = id,
                        downloadPreferences = preferences,
                        progressCallback = { progressPercentage, _, text ->
                            val currentState = stateOrNull() ?: return@downloadVideo
                            val preState = currentState.downloadState
                            if (preState is Running) {
                                val nowMs = SystemClock.elapsedRealtime()
                                val pctInt = progressPercentage.toInt().coerceIn(-1, 100)
                                val prevUiMs = lastUiProgressEmitMs[id] ?: 0L
                                val prevPct = lastUiProgressPct[id] ?: Int.MIN_VALUE
                                val shouldEmitUi =
                                    pctInt >= 100 ||
                                        nowMs - prevUiMs >= UI_PROGRESS_THROTTLE_MS ||
                                        (pctInt != prevPct &&
                                            nowMs - prevUiMs >= UI_PROGRESS_MIN_PCT_INTERVAL_MS)
                                if (shouldEmitUi) {
                                    lastUiProgressEmitMs[id] = nowMs
                                    lastUiProgressPct[id] = pctInt
                                    val progress = progressPercentage / 100f
                                    downloadState =
                                        preState.copy(progress = progress, progressText = text)
                                }
                                val prevNotifyMs = lastNotifyProgressMs[id] ?: 0L
                                if (
                                    pctInt >= 100 ||
                                        nowMs - prevNotifyMs >= NOTIFY_PROGRESS_THROTTLE_MS
                                ) {
                                    lastNotifyProgressMs[id] = nowMs
                                    NotificationUtil.notifyProgress(
                                        notificationId = notificationId,
                                        progress = pctInt.coerceAtLeast(0),
                                        text = text,
                                        title = currentState.viewState.title,
                                        taskId = id,
                                    )
                                }
                            }
                        },
                    )
                    .onSuccess { pathList ->
                        clearProgressThrottle(id)
                        val title = titleOrUrl
                        downloadState = Completed(pathList.firstOrNull())

                        val text =
                            App.context.getString(
                                if (pathList.isEmpty()) R.string.status_completed
                                else R.string.download_finish_notification
                            )
                        FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                            NotificationUtil.finishNotification(
                                notificationId,
                                title = title,
                                text = text,
                                intent =
                                    if (this != null)
                                        PendingIntent.getActivity(
                                            appContext,
                                            notificationId,
                                            this,
                                            PendingIntent.FLAG_IMMUTABLE or
                                                PendingIntent.FLAG_UPDATE_CURRENT,
                                        )
                                    else null,
                            )
                        }
                    }
                    .onFailure { throwable ->
                        if (
                            throwable is YoutubeDL.CanceledException ||
                                throwable is CancellationException
                        ) {
                            return@onFailure
                        }
                        if (stateOrNull() == null) return@onFailure
                        clearProgressThrottle(id)
                        downloadState = makeError(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = titleOrUrl,
                            textId = downloadErrorTextId(throwable),
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
            }
        if (updateStateIfPresent { it.copy(downloadState = Running(job = job, taskId = id)) }) {
            job.start()
        } else {
            job.cancel()
        }
    }

    private fun Task.cancelImpl(): Boolean {
        val currentState = stateOrNull() ?: return false
        when (val preState = currentState.downloadState) {
            is DownloadState.Cancelable -> {
                YoutubeDL.destroyProcessById(preState.taskId)
                ShortVideoResolver.cancel(preState.taskId)
                preState.job.cancel()
                clearProgressThrottle(preState.taskId)
                val progress = if (preState is Running) preState.progress else null
                NotificationUtil.cancelNotification(notificationId)
                val cancelAction =
                    if (type is TypeInfo.CustomCommand) FetchInfo else preState.action
                downloadState =
                    DownloadState.Canceled(action = cancelAction, progress = progress)
                return true
            }
            Idle -> {
                downloadState = DownloadState.Canceled(action = FetchInfo)
            }
            ReadyWithInfo -> {
                downloadState = DownloadState.Canceled(action = restartActionFor(ReadyWithInfo))
            }

            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.restartImpl() {
        val currentState = stateOrNull() ?: return
        when (val preState = currentState.downloadState) {
            is DownloadState.Restartable -> {
                downloadState =
                    if (type is TypeInfo.CustomCommand) {
                        Idle
                    } else {
                        when (preState.action) {
                            Download -> if (infoOrNull != null) ReadyWithInfo else Idle
                            FetchInfo -> Idle
                        }
                    }
            }
            else -> {
                return
            }
        }
    }

    /**
     * Execute a custom command task
     *
     * @see Task.TypeInfo.CustomCommand
     */
    private fun Task.execute() {
        check(downloadState == Idle)
        check(type is TypeInfo.CustomCommand)
        val template = type.template
        val job =
            scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val currentState = stateOrNull() ?: return@executeCustomCommandTask
                        val preState = currentState.downloadState
                        if (preState is Running) {
                            val nowMs = SystemClock.elapsedRealtime()
                            val pctInt = progressPercentage.toInt().coerceIn(-1, 100)
                            val prevUiMs = lastUiProgressEmitMs[id] ?: 0L
                            val prevPct = lastUiProgressPct[id] ?: Int.MIN_VALUE
                            val shouldEmitUi =
                                pctInt >= 100 ||
                                    nowMs - prevUiMs >= UI_PROGRESS_THROTTLE_MS ||
                                    (pctInt != prevPct &&
                                        nowMs - prevUiMs >= UI_PROGRESS_MIN_PCT_INTERVAL_MS)
                            if (shouldEmitUi) {
                                lastUiProgressEmitMs[id] = nowMs
                                lastUiProgressPct[id] = pctInt
                                val progress = progressPercentage / 100f
                                downloadState = preState.copy(progress = progress, progressText = text)
                            }
                            val prevNotifyMs = lastNotifyProgressMs[id] ?: 0L
                            if (
                                pctInt >= 100 ||
                                    nowMs - prevNotifyMs >= NOTIFY_PROGRESS_THROTTLE_MS
                            ) {
                                lastNotifyProgressMs[id] = nowMs
                                NotificationUtil.makeNotificationForCustomCommand(
                                    notificationId = notificationId,
                                    taskId = id,
                                    progress = pctInt,
                                    templateName = template.name,
                                    taskUrl = url,
                                    text = text,
                                )
                            }
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        if (stateOrNull() == null) return@onFailure
                        clearProgressThrottle(id)
                        downloadState = makeError(throwable = throwable, action = FetchInfo)
                        NotificationUtil.notifyError(
                            title = titleOrUrl,
                            textId = downloadErrorTextId(throwable),
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
                    .onSuccess {
                        clearProgressThrottle(id)
                        val title = titleOrUrl
                        downloadState = Completed(null)

                        val text = App.context.getString(R.string.status_completed)

                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = title,
                            text = text,
                            intent = null,
                        )
                    }
            }
        if (updateStateIfPresent { it.copy(downloadState = Running(job = job, taskId = id)) }) {
            job.start()
        } else {
            job.cancel()
        }
    }
}
