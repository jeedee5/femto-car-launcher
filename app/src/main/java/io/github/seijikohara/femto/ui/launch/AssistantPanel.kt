package io.github.seijikohara.femto.ui.launch

import android.Manifest
import android.app.Instrumentation
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import io.github.seijikohara.femto.data.common.getPackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fork addition: opens the default assistant's compact panel (Gemini / Google Assistant at the bottom of the screen)
 * instead of a full-screen activity.
 *
 * No public API lets an app open that panel; the system opens it for the assist key. So the launcher injects
 * `KEYCODE_ASSIST` into its own focused window (allowed without `INJECT_EVENTS`), and the window manager's key policy
 * turns it into the assist action before dispatch. Whether a firmware honours that is only visible afterwards: when
 * the launcher still holds window focus after [PANEL_WAIT_MS], nothing opened and the caller's fallback runs.
 *
 * The HengCheng firmware clears the default assistant at every boot, so [ensureDefaultAssistant] puts the Google app
 * back. That write needs `WRITE_SECURE_SETTINGS`, granted once over adb (see ANDROID10.md); without it the restore is
 * skipped and the panel only opens while the setting happens to be set.
 */
internal class AssistantPanel(
    private val activity: ComponentActivity,
) {
    /** True when the Google app is the default assistant, restoring it first when it was cleared and we may. */
    fun ensureDefaultAssistant(): Boolean {
        val resolver = activity.contentResolver
        return when {
            Settings.Secure.getString(resolver, VOICE_INTERACTION_SERVICE) == GOOGLE_VOICE_INTERACTION_SERVICE -> true
            !googleAppInstalled() -> false
            activity.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) !=
                PackageManager.PERMISSION_GRANTED -> false
            else ->
                runCatching {
                    Settings.Secure.putString(resolver, VOICE_INTERACTION_SERVICE, GOOGLE_VOICE_INTERACTION_SERVICE)
                    Settings.Secure.putString(resolver, ASSISTANT, GOOGLE_VOICE_INTERACTION_SERVICE)
                }.isSuccess
        }
    }

    /** Opens the panel, or runs [onFallback] when no default assistant is set or the panel did not appear. */
    fun open(onFallback: () -> Unit) {
        activity.lifecycleScope.launch {
            val alreadySet =
                withContext(Dispatchers.IO) {
                    Settings.Secure.getString(activity.contentResolver, VOICE_INTERACTION_SERVICE) ==
                        GOOGLE_VOICE_INTERACTION_SERVICE
                }
            val ready = alreadySet || withContext(Dispatchers.IO) { ensureDefaultAssistant() }
            if (!ready) {
                onFallback()
                return@launch
            }
            // A just-restored setting makes the system bind the assistant service first; give it a moment.
            if (!alreadySet) delay(SERVICE_BIND_WAIT_MS)
            // Off the main thread: the sync injection waits for the main thread to dispatch the event. A
            // SecurityException can still arrive after the policy acted, so focus decides, not this result.
            val _ =
                withContext(Dispatchers.Default) {
                    runCatching { Instrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_ASSIST) }
                }
            delay(PANEL_WAIT_MS)
            if (activity.hasWindowFocus()) onFallback()
        }
    }

    private fun googleAppInstalled(): Boolean =
        runCatching { activity.packageManager.getPackageInfoCompat(GOOGLE_PACKAGE, 0) }.isSuccess
}

private const val GOOGLE_PACKAGE = "com.google.android.googlequicksearchbox"
private const val GOOGLE_VOICE_INTERACTION_SERVICE =
    "$GOOGLE_PACKAGE/com.google.android.voiceinteraction.GsaVoiceInteractionService"

// Hidden Settings.Secure keys; the shell's `settings put secure` writes the same rows.
private const val VOICE_INTERACTION_SERVICE = "voice_interaction_service"
private const val ASSISTANT = "assistant"

private const val SERVICE_BIND_WAIT_MS = 800L
private const val PANEL_WAIT_MS = 700L
