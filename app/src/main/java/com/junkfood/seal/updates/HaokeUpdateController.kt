package com.junkfood.seal.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.util.APP_LOCALE_ZH
import com.junkfood.seal.util.resolveEffectiveAppLocale
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.bouncycastle.util.encoders.Base64

/**
 * Android lifecycle and Compose UI controller for Haoke Signed Client Updates (v1).
 *
 * - Compiles the verified Seal Haoke catalog identity, pinned official Ed25519 public key,
 *   and formal release signing certificate SHA-256 fingerprint.
 * - Executes quiet foreground checks when settled on [Route.HOME] with 1-minute debounce and
 *   up to 2 bounded foreground retries (1m, then 5m), cancelling immediately when backgrounded
 *   or when an overlay opens.
 * - Exposes explicit manual checks from About and Update pages.
 * - Opens only the cryptographically verified `https://haoke.org/software/.../releases/...`
 *   page in the user's external browser; zero APK downloader, zero new permissions,
 *   zero background services, and zero device identifiers or telemetry.
 */
object HaokeUpdateController {

    // Populated strictly from a verified haoke.org catalog record (never a fake placeholder).
    const val SOFTWARE_ID = "17b11b1a2edf635b"
    const val STABLE_APPLICATION_ID = "com.junkfood.seal.haoke"
    const val QA_APPLICATION_ID = "com.junkfood.seal.haoke.debug"
    const val STABLE_CERTIFICATE_SHA256 =
        "19b7b7792e7cdeacf738d02299a7fe3174a7a80f18ae66c4f6d77549fe5a93e0"
    const val PINNED_KEY_ID = "haoke-updates-000ef7a45a5a58d5"
    const val PINNED_PUBLIC_KEY_BASE64 = "+8cSV1C+t+6GipgPi3a2zjZ4T3W/Z+tZDKzzO4tQXOY="
    const val HAOKE_TOOLS_URL = "https://www.haoke.org"

    private const val PREFS_NAME = "haoke_client_updates_v1"
    private const val SETTLE_DELAY_MS = 450L
    private const val RETRY_DELAY_FIRST_MS = 60_000L
    private const val RETRY_DELAY_SECOND_MS = 5L * 60_000L
    private const val MAX_SESSION_RETRIES = 2
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    internal data class PendingPrompt(
        val release: HaokeUpdateRelease,
        val service: HaokeUpdateService,
    )

    private val _pendingPrompt = MutableStateFlow<PendingPrompt?>(null)
    internal val pendingPromptFlow: StateFlow<PendingPrompt?> = _pendingPrompt.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isCheckingFlow: StateFlow<Boolean> = _isChecking.asStateFlow()

    internal data class CheckSummary(
        val automatic: Boolean,
        val status: HaokeUpdateCheckStatus,
        val checkedAt: Long,
    )

    private val _lastCheck = MutableStateFlow<CheckSummary?>(null)
    internal val lastCheck = _lastCheck.asStateFlow()

    private fun recordCheck(automatic: Boolean, status: HaokeUpdateCheckStatus) {
        val source = if (automatic) "automatic" else "manual"
        Log.i("HaokeUpdate", "$source: " + status.name)
        // Resuming within the debounce window must not erase a completed check.
        if (status == HaokeUpdateCheckStatus.SKIPPED || status == HaokeUpdateCheckStatus.CANCELLED) return
        _lastCheck.value = CheckSummary(automatic, status, System.currentTimeMillis())
    }

    @Volatile private var cachedService: HaokeUpdateService? = null
    @Volatile private var foregroundEligible: Boolean = false
    @Volatile private var appResumed: Boolean = false
    private var foregroundGeneration: Long = 0L
    private var retryCountThisVisit: Int = 0
    private var activeAutoJob: Job? = null

    fun onForegroundHomeStateChanged(context: Context, isEligible: Boolean, isResumed: Boolean) {
        appResumed = isResumed
        if (isEligible && isResumed) {
            if (foregroundEligible && activeAutoJob?.isActive == true) return
            foregroundEligible = true
            foregroundGeneration++
            retryCountThisVisit = 0
            scheduleAutomaticCheck(
                appContext = context.applicationContext,
                generation = foregroundGeneration,
                delayMs = SETTLE_DELAY_MS,
            )
        } else {
            foregroundEligible = false
            foregroundGeneration++
            activeAutoJob?.cancel()
            activeAutoJob = null
            cachedService?.cancelAutomatic()
        }
    }

    fun checkManually(context: Context) {
        val appContext = context.applicationContext
        if (SOFTWARE_ID.isBlank()) {
            showToast(appContext, R.string.haoke_update_unregistered, Toast.LENGTH_LONG)
            return
        }
        val service = getOrCreateService(appContext)
        if (service == null) {
            recordCheck(automatic = false, status = HaokeUpdateCheckStatus.UNSUPPORTED)
            showToast(appContext, R.string.haoke_update_unsupported, Toast.LENGTH_LONG)
            return
        }
        showToast(appContext, R.string.haoke_update_checking, Toast.LENGTH_SHORT)
        _isChecking.value = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { service.check(manual = true) }
                recordCheck(automatic = false, status = result.status)
                when (result.status) {
                    HaokeUpdateCheckStatus.AVAILABLE -> {
                        val shown =
                            service.present(
                                result = result,
                                automatic = false,
                                canPresent = { _pendingPrompt.value == null },
                                show = {
                                    _pendingPrompt.value =
                                        PendingPrompt(release = result.release!!, service = service)
                                },
                            )
                        if (!shown && _pendingPrompt.value == null) {
                            showToast(
                                appContext,
                                R.string.haoke_update_unavailable,
                                Toast.LENGTH_LONG,
                            )
                        }
                    }
                    HaokeUpdateCheckStatus.CURRENT ->
                        showToast(appContext, R.string.haoke_update_current, Toast.LENGTH_SHORT)
                    HaokeUpdateCheckStatus.INCOMPATIBLE ->
                        showToast(appContext, R.string.haoke_update_incompatible, Toast.LENGTH_LONG)
                    HaokeUpdateCheckStatus.INVALID ->
                        showToast(appContext, R.string.haoke_update_invalid, Toast.LENGTH_LONG)
                    HaokeUpdateCheckStatus.UNSUPPORTED ->
                        showToast(appContext, R.string.haoke_update_unsupported, Toast.LENGTH_LONG)
                    HaokeUpdateCheckStatus.UNAVAILABLE,
                    HaokeUpdateCheckStatus.CANCELLED,
                    HaokeUpdateCheckStatus.SKIPPED ->
                        showToast(appContext, R.string.haoke_update_unavailable, Toast.LENGTH_LONG)
                }
            } finally {
                _isChecking.value = false
            }
        }
    }

    internal fun dismissPrompt() {
        _pendingPrompt.value = null
    }

    internal fun snoozePrompt(prompt: PendingPrompt) {
        _pendingPrompt.value = null
        scope.launch(Dispatchers.IO) { prompt.service.snooze(prompt.release) }
    }

    internal fun ignorePrompt(prompt: PendingPrompt) {
        _pendingPrompt.value = null
        scope.launch(Dispatchers.IO) { prompt.service.ignore(prompt.release) }
    }

    private fun scheduleAutomaticCheck(appContext: Context, generation: Long, delayMs: Long) {
        activeAutoJob?.cancel()
        if (SOFTWARE_ID.isBlank()) return
        activeAutoJob =
            scope.launch {
                if (delayMs > 0L) delay(delayMs)
                if (generation != foregroundGeneration || !foregroundEligible || !appResumed) {
                    return@launch
                }
                if (_pendingPrompt.value != null) return@launch
                val service = getOrCreateService(appContext)
                if (service == null) {
                    recordCheck(automatic = true, status = HaokeUpdateCheckStatus.UNSUPPORTED)
                    return@launch
                }
                val result = withContext(Dispatchers.IO) { service.check(manual = false) }
                recordCheck(automatic = true, status = result.status)
                if (generation != foregroundGeneration || !foregroundEligible || !appResumed) {
                    return@launch
                }
                when (result.status) {
                    HaokeUpdateCheckStatus.AVAILABLE -> {
                        service.present(
                            result = result,
                            automatic = true,
                            canPresent = {
                                generation == foregroundGeneration &&
                                    foregroundEligible &&
                                    appResumed &&
                                    _pendingPrompt.value == null
                            },
                            show = {
                                _pendingPrompt.value =
                                    PendingPrompt(release = result.release!!, service = service)
                            },
                        )
                    }
                    HaokeUpdateCheckStatus.UNAVAILABLE,
                    HaokeUpdateCheckStatus.INVALID -> {
                        maybeScheduleRetry(appContext, generation, minDelayMs = null)
                    }
                    HaokeUpdateCheckStatus.SKIPPED -> {
                        val retryAfter = result.retryAfterMs
                        if (retryAfter != null && retryAfter > 0L) {
                            maybeScheduleRetry(appContext, generation, minDelayMs = retryAfter)
                        }
                    }
                    HaokeUpdateCheckStatus.CURRENT,
                    HaokeUpdateCheckStatus.INCOMPATIBLE,
                    HaokeUpdateCheckStatus.CANCELLED,
                    HaokeUpdateCheckStatus.UNSUPPORTED -> Unit
                }
            }
    }

    private fun maybeScheduleRetry(appContext: Context, generation: Long, minDelayMs: Long?) {
        if (generation != foregroundGeneration || !foregroundEligible || !appResumed) return
        if (retryCountThisVisit >= MAX_SESSION_RETRIES) return
        val baseDelay =
            if (retryCountThisVisit == 0) RETRY_DELAY_FIRST_MS else RETRY_DELAY_SECOND_MS
        val delayMs = if (minDelayMs != null) maxOf(minDelayMs, 1000L) else baseDelay
        retryCountThisVisit++
        scheduleAutomaticCheck(appContext, generation, delayMs)
    }

    private fun showToast(context: Context, resId: Int, duration: Int) {
        Toast.makeText(context, resId, duration).show()
    }

    private fun getOrCreateService(appContext: Context): HaokeUpdateService? {
        if (SOFTWARE_ID.isBlank()) return null
        cachedService?.let { return it }
        val created = buildService(appContext) ?: return null
        cachedService = created
        return created
    }

    private fun buildService(appContext: Context): HaokeUpdateService? =
        runCatching {
                val identity = readInstalledIdentity(appContext) ?: return null
                val publicKeyBytes = Base64.decode(PINNED_PUBLIC_KEY_BASE64)
                val verifier =
                    HaokeUpdateManifestVerifier(
                        trustedKeys = mapOf(PINNED_KEY_ID to publicKeyBytes),
                        allowedIdentities =
                            setOf(STABLE_APPLICATION_ID to "stable", QA_APPLICATION_ID to "qa"),
                        expectedSoftwareId = SOFTWARE_ID,
                    )
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val store =
                    object : HaokeUpdateStore {
                        override fun read(key: String): String? = prefs.getString(key, null)

                        override fun write(key: String, value: String): Boolean =
                            prefs.edit().putString(key, value).commit()
                    }
                HaokeUpdateService(
                    identity = identity,
                    verifier = verifier,
                    store = store,
                    fetch = { token -> fetchEnvelopeBytes(identity, token) },
                )
            }
            .getOrNull()

    @Suppress("DEPRECATION")
    private fun readInstalledIdentity(context: Context): HaokeUpdateIdentity? {
        val pkgName = context.packageName
        val channel =
            when (pkgName) {
                STABLE_APPLICATION_ID -> "stable"
                QA_APPLICATION_ID -> "qa"
                else -> return null
            }
        val pm = context.packageManager
        val pkgInfo =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            }
        val versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        if (versionCode <= 0L) return null

        val certBytes =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo ?: return null
                val signer =
                    signingInfo.apkContentsSigners?.firstOrNull()
                        ?: signingInfo.signingCertificateHistory?.lastOrNull()
                        ?: return null
                signer.toByteArray()
            } else {
                pkgInfo.signatures?.firstOrNull()?.toByteArray() ?: return null
            }
        val certSha256 =
            MessageDigest.getInstance("SHA-256").digest(certBytes).joinToString("") {
                "%02x".format(it)
            }

        if (channel == "stable" && certSha256 != STABLE_CERTIFICATE_SHA256) {
            return null
        }

        return HaokeUpdateIdentity(
            applicationId = pkgName,
            channel = channel,
            versionCode = versionCode,
            certificateSha256 = certSha256,
            sdk = Build.VERSION.SDK_INT,
            abis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
        )
    }

    private fun fetchEnvelopeBytes(
        identity: HaokeUpdateIdentity,
        token: HaokeUpdateCancellation,
    ): ByteArray {
        if (token.isCancelled) throw IOException("Cancelled")
        val endpoint =
            "https://haoke.org/api/client-updates/v1/${identity.applicationId}/${identity.channel}"
        val connection =
            (URL(endpoint).openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
        token.onCancel = { runCatching { connection.disconnect() } }
        return try {
            if (token.isCancelled) throw IOException("Cancelled")
            val code = connection.responseCode
            val contentType = connection.contentType?.lowercase()?.substringBefore(';')?.trim()
            val contentLength = connection.contentLengthLong
            if (
                code != 200 ||
                    contentType != "application/json" ||
                    contentLength > HaokeUpdateManifestVerifier.MAX_ENVELOPE_BYTES
            ) {
                throw IOException("Update service unavailable")
            }
            val buffer = ByteArray(4096)
            val out = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                while (true) {
                    if (token.isCancelled) throw IOException("Cancelled")
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (out.size() + read > HaokeUpdateManifestVerifier.MAX_ENVELOPE_BYTES) {
                        throw IOException("Envelope size exceeded")
                    }
                    out.write(buffer, 0, read)
                }
            }
            out.toByteArray()
        } finally {
            token.onCancel = null
            runCatching { connection.disconnect() }
        }
    }
}

/**
 * Observes foreground lifecycle + route eligibility and renders the Style B update dialog
 * whenever a cryptographically verified compatible release is ready to present.
 */
@Composable
fun HaokeUpdateHost(currentRoute: String?, hasOverlay: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val pendingPrompt by HaokeUpdateController.pendingPromptFlow.collectAsStateWithLifecycle()

    val isEligible = currentRoute == Route.HOME && !hasOverlay
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    LaunchedEffect(isEligible, isResumed) {
        HaokeUpdateController.onForegroundHomeStateChanged(
            context = context,
            isEligible = isEligible,
            isResumed = isResumed,
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                HaokeUpdateController.onForegroundHomeStateChanged(
                    context = context,
                    isEligible = false,
                    isResumed = false,
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            HaokeUpdateController.onForegroundHomeStateChanged(
                context = context,
                isEligible = false,
                isResumed = false,
            )
        }
    }

    val prompt = pendingPrompt ?: return
    val release = prompt.release
    val palette = LocalDeepSeaPalette.current
    val preferZh = resolveEffectiveAppLocale() == APP_LOCALE_ZH
    val notes = release.localizedNotes(preferZh)

    SealDialog(
        onDismissRequest = { HaokeUpdateController.dismissPrompt() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = palette.accentPrimary,
            )
        },
        title = {
            Text(text = stringResource(R.string.haoke_update_dialog_title, release.versionName))
        },
        text = {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.haoke_update_dialog_body,
                            release.versionName,
                            notes,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    HaokeUpdateController.dismissPrompt()
                    val opened =
                        runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                            .isSuccess
                    if (!opened) {
                        Toast.makeText(context, R.string.haoke_tools_link_failed, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            ) {
                Text(stringResource(R.string.haoke_update_action_view))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { HaokeUpdateController.ignorePrompt(prompt) }) {
                    Text(stringResource(R.string.haoke_update_action_ignore))
                }
                TextButton(onClick = { HaokeUpdateController.snoozePrompt(prompt) }) {
                    Text(stringResource(R.string.haoke_update_action_later))
                }
            }
        },
    )
}
