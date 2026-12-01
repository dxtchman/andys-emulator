package com.swordfish.lemuroid.app.shared.game.viewmodel

import android.content.Context
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.settings.SettingsManager
import com.swordfish.lemuroid.common.graphics.GraphicsUtils
import com.swordfish.lemuroid.common.graphics.takeScreenshot
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.IncompatibleStateException
import com.swordfish.lemuroid.lib.saves.SaveState
import com.swordfish.lemuroid.lib.saves.SavesManager
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.libretrodroid.GLRetroView
import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import timber.log.Timber
import kotlin.math.roundToInt

class GameViewModelSaves(
    private val appContext: Context,
    private val system: GameSystem,
    private val game: Game,
    private val systemCoreConfig: SystemCoreConfig,
    private val retroGameView: GameViewModelRetroGameView,
    private val settingsManager: SettingsManager,
    private val savesManager: SavesManager,
    private val statesManager: StatesManager,
    private val statesPreviewManager: StatesPreviewManager,
    private val sideEffects: GameViewModelSideEffects,
) {
    private var currentQuickSave: SaveState? = null

    // False while a restored auto-save hasn't been confirmed to actually run. A broken state must
    // never be written back as the next auto-save, or the game would stay broken forever.
    @Volatile
    private var autoSaveTrusted = true

    private val screenshotScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    data class SaveSnapshot(
        val sram: ByteArray,
        val autoSave: SaveState?,
    )

    suspend fun saveSlot(index: Int) {
        getCurrentSaveState()?.let {
            statesManager.setSlotSave(game, it, systemCoreConfig.coreID, index)
            runCatching {
                takeScreenshotPreview(index)
            }
        }
    }

    suspend fun loadSlot(index: Int) {
        try {
            statesManager.getSlotSave(game, systemCoreConfig.coreID, index)?.let {
                val loaded =
                    withContext(Dispatchers.IO) {
                        loadSaveState(it)
                    }

                if (!loaded) {
                    sideEffects.showToast(appContext.getString(R.string.game_toast_load_state_failed))
                }
            }
        } catch (e: Throwable) {
            val errorMessageId =
                when (e) {
                    is IncompatibleStateException -> R.string.error_message_incompatible_state
                    else -> R.string.game_toast_load_state_failed
                }
            sideEffects.showToast(appContext.getString(errorMessageId))
        }
    }

    suspend fun captureSaveSnapshot(useEmulationThread: Boolean): SaveSnapshot? {
        val retroGameView = retroGameView.retroGameView ?: return null
        val sramState = retroGameView.serializeSRAM(useEmulationThread)
        resolveTrustBeforeSaving()
        val autoSaveState =
            if (isAutoSaveEnabled() && autoSaveTrusted) getCurrentSaveState(useEmulationThread) else null
        return SaveSnapshot(sramState, autoSaveState)
    }

    suspend fun writeSaveSnapshot(snapshot: SaveSnapshot?) {
        if (snapshot == null) return
        Timber.i(
            "GameViewModelSaves.write game=%s core=%s writingSram=%s writingAutoSave=%s",
            game.id,
            systemCoreConfig.coreID,
            true,
            snapshot.autoSave != null,
        )
        savesManager.setSaveRAM(game, snapshot.sram)
        snapshot.autoSave?.let { statesManager.setAutoSave(game, systemCoreConfig.coreID, it) }
    }

    // On some cores unserialize fails with no reason. So we need to try multiple times.
    suspend fun restoreAutoSaveAsync(saveState: SaveState) {
        // PPSSPP and Mupen64 initialize some state while rendering the first frame, so we have to wait before restoring
        // the autosave. Do not change thread here. Stick to the GL one to avoid issues with PPSSPP.
        if (!isAutoSaveEnabled()) return

        val guard = AutoSaveGuard(appContext)
        val coreID = systemCoreConfig.coreID

        // The last time this auto-save was loaded, the game never proved it was running (it froze
        // or stayed black and the player gave up). Don't load it again.
        if (guard.shouldSkip(game, coreID)) {
            Timber.w("Skipping auto-save for ${game.title}: it never finished loading last time")
            statesManager.discardAutoSave(game, coreID)
            guard.clear(game, coreID)
            sideEffects.showToast(appContext.getString(R.string.autosave_broken_skipped))
            return
        }

        try {
            retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
            autoSaveTrusted = false
            guard.markPending(game, coreID)
            restoreQuickSave(saveState)
            countFramesSinceRestore()
        } catch (e: Throwable) {
            Timber.e(e, "Error while loading auto-save")
        }

        if (autoSaveTrusted) return

        when (checkGameIsRunning()) {
            RunCheck.OK -> {
                autoSaveTrusted = true
                guard.clear(game, coreID)
            }
            RunCheck.UNKNOWN -> {
                // The player left before we could tell. Keep the marker: if it really was
                // broken, the next launch skips it; a healthy session clears it on its next check.
            }
            RunCheck.BROKEN -> recoverFromBrokenAutoSave(guard)
        }
    }

    private val framesSinceRestore = AtomicInteger(0)

    @Volatile
    private var restoreBroken = false

    private fun countFramesSinceRestore() {
        val view = retroGameView.retroGameView ?: return
        framesSinceRestore.set(0)
        screenshotScope.launch {
            view.getGLRetroEvents()
                .filterIsInstance<GLRetroView.GLRetroEvents.FrameRendered>()
                .collect { framesSinceRestore.incrementAndGet() }
        }
    }

    /**
     * Called right before saving. If the full check hasn't finished yet (the player saved or
     * left quickly) but the game has been running normally since the restore, trust it, so
     * progress is never thrown away just because they were fast.
     */
    private fun resolveTrustBeforeSaving() {
        if (autoSaveTrusted || restoreBroken) return
        if (framesSinceRestore.get() >= TRUST_AFTER_FRAMES) {
            autoSaveTrusted = true
            AutoSaveGuard(appContext).clear(game, systemCoreConfig.coreID)
        }
    }

    private suspend fun recoverFromBrokenAutoSave(guard: AutoSaveGuard) {
        restoreBroken = true
        val coreID = systemCoreConfig.coreID
        Timber.w("Auto-save for ${game.title} left the game black or frozen. Restarting fresh.")
        statesManager.discardAutoSave(game, coreID)

        val view = retroGameView.retroGameView
        // reset() blocks until the emulation thread runs it. If that thread is stuck, give up
        // after a few seconds instead of hanging along with it.
        val resetDone = CompletableDeferred<Unit>()
        if (view != null) {
            Thread {
                runCatching { view.reset() }
                resetDone.complete(Unit)
            }.start()
        }
        val resetWorked = view != null && withTimeoutOrNull(RESET_TIMEOUT_MS) { resetDone.await() } != null

        guard.clear(game, coreID)
        if (resetWorked) {
            restoreBroken = false
            autoSaveTrusted = true
            sideEffects.showToast(appContext.getString(R.string.autosave_broken_restarted))
        } else {
            sideEffects.requestFailureFinish(appContext.getString(R.string.autosave_broken_reopen))
        }
    }

    private enum class RunCheck { OK, BROKEN, UNKNOWN }

    /**
     * Watches the game for a few seconds after an auto-save was restored. It's broken if frames
     * stop coming while the game is on screen, or the picture stays completely black.
     * Time spent in the pause menu or in the background doesn't count.
     */
    private suspend fun checkGameIsRunning(): RunCheck =
        coroutineScope {
            val view = retroGameView.retroGameView ?: return@coroutineScope RunCheck.UNKNOWN
            val frames = AtomicInteger(0)
            val counter =
                launch {
                    view.getGLRetroEvents()
                        .filterIsInstance<GLRetroView.GLRetroEvents.FrameRendered>()
                        .collect { frames.incrementAndGet() }
                }

            try {
                var focusedMs = 0L
                var framesWhileFocused = 0
                var blackChecks = 0
                var waitedMs = 0L

                while (waitedMs < MAX_WAIT_MS) {
                    val before = frames.get()
                    delay(TICK_MS)
                    waitedMs += TICK_MS
                    val focused = withContext(Dispatchers.Main) { view.isAttachedToWindow && view.hasWindowFocus() }
                    if (!focused) continue

                    focusedMs += TICK_MS
                    framesWhileFocused += frames.get() - before

                    if (focusedMs < CHECK_AFTER_MS) continue

                    if (framesWhileFocused < MIN_FRAMES) return@coroutineScope RunCheck.BROKEN

                    // The screenshot is taken on the emulation thread: if it never comes back, that
                    // thread is stuck. Await it in a way that can actually time out.
                    val shot = screenshotScope.async { view.takeScreenshot(SCREENSHOT_SIZE) }
                    val picture = withTimeoutOrNull(SCREENSHOT_TIMEOUT_MS) { shot.await() }
                        ?: return@coroutineScope RunCheck.BROKEN
                    if (!picture.isAllBlack()) return@coroutineScope RunCheck.OK

                    // Black for now. Games fade to black for a moment all the time, so look again.
                    blackChecks++
                    if (blackChecks >= BLACK_CHECKS) return@coroutineScope RunCheck.BROKEN
                    focusedMs = CHECK_AFTER_MS - BLACK_RECHECK_MS
                    framesWhileFocused = MIN_FRAMES
                }
                RunCheck.UNKNOWN
            } finally {
                counter.cancel()
            }
        }

    private fun Bitmap.isAllBlack(): Boolean {
        val stepX = maxOf(1, width / 24)
        val stepY = maxOf(1, height / 24)
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val p = getPixel(x, y)
                val brightest = maxOf((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
                if (brightest > BLACK_THRESHOLD) return false
                x += stepX
            }
            y += stepY
        }
        return true
    }

    private fun getCurrentSaveState(useEmulationThread: Boolean = true): SaveState? {
        val retroGameView = retroGameView.retroGameView ?: return null
        val currentDisk =
            if (system.hasMultiDiskSupport) {
                retroGameView.getCurrentDisk(useEmulationThread)
            } else {
                0
            }
        return SaveState(
            retroGameView.serializeState(useEmulationThread),
            SaveState.Metadata(currentDisk, systemCoreConfig.statesVersion),
        )
    }

    private suspend fun isAutoSaveEnabled(): Boolean {
        return systemCoreConfig.statesSupported && settingsManager.autoSave()
    }

    private suspend fun takeScreenshotPreview(index: Int) {
        val sizeInDp = StatesPreviewManager.PREVIEW_SIZE_DP
        val previewSize = GraphicsUtils.convertDpToPixel(sizeInDp, appContext).roundToInt()
        val preview = retroGameView.retroGameView?.takeScreenshot(previewSize, 3)
        if (preview != null) {
            statesPreviewManager.setPreviewForSlot(game, preview, systemCoreConfig.coreID, index)
        }
    }

    // Now that we wait for the first rendered frame this is probably no longer needed, but we'll keep it just to be sure
    private suspend fun restoreQuickSave(saveState: SaveState) {
        var times = 10

        while (!loadSaveState(saveState) && times > 0) {
            delay(200)
            times--
        }
    }

    private fun loadSaveState(saveState: SaveState): Boolean {
        val retroGameView = retroGameView.retroGameView ?: return false

        if (systemCoreConfig.statesVersion != saveState.metadata.version) {
            throw IncompatibleStateException()
        }

        if (system.hasMultiDiskSupport &&
            retroGameView.getAvailableDisks() > 1 &&
            retroGameView.getCurrentDisk() != saveState.metadata.diskIndex
        ) {
            retroGameView.changeDisk(saveState.metadata.diskIndex)
        }

        return retroGameView.unserializeState(saveState.state)
    }

    fun saveQuickSave() {
        currentQuickSave = getCurrentSaveState()
        sideEffects.showToast(appContext.getString(R.string.game_toast_quick_save_saved))
    }

    fun loadQuickSave() {
        loadSaveState(currentQuickSave ?: return)
        sideEffects.showToast(appContext.getString(R.string.game_toast_quick_save_loaded))
    }

    companion object {
        private const val TICK_MS = 250L
        private const val CHECK_AFTER_MS = 5_000L
        private const val BLACK_RECHECK_MS = 3_000L
        private const val BLACK_CHECKS = 3
        private const val MAX_WAIT_MS = 120_000L
        private const val MIN_FRAMES = 30
        private const val SCREENSHOT_SIZE = 256
        private const val SCREENSHOT_TIMEOUT_MS = 4_000L
        private const val RESET_TIMEOUT_MS = 3_000L
        private const val BLACK_THRESHOLD = 14
        private const val TRUST_AFTER_FRAMES = 300
    }
}
