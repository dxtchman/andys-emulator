package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Opens a game straight into a separate emulator app, for systems that can't run inside Andy's
 * Emulator (Switch, PS2) and as an alternative for GameCube/Wii. The intents mirror ES-DE's
 * Android launch rules, which are known to work with these apps.
 */
class ExternalGameLauncher(private val retrogradeDb: RetrogradeDatabase) {
    enum class Style { DATA_URI_TECH_DISCOVERED, DATA_URI_VIEW, BOOT_PATH_KENJI, BOOT_PATH_NETHER, DOLPHIN_AUTOSTART }

    data class Emulator(
        val name: String,
        val components: List<String>,
        val style: Style,
    )

    data class Installed(val emulator: Emulator, val component: ComponentName)

    /** First installed emulator for this system, in order of preference. */
    fun findInstalled(
        context: Context,
        systemID: SystemID,
    ): Installed? {
        val pm = context.packageManager
        for (emulator in emulatorsFor(systemID)) {
            for (entry in emulator.components) {
                val component = ComponentName.unflattenFromString(entry) ?: continue
                val exists =
                    runCatching { pm.getActivityInfo(component, 0) }.isSuccess
                if (exists) return Installed(emulator, component)
            }
        }
        return null
    }

    fun preferredEmulatorName(systemID: SystemID): String? = emulatorsFor(systemID).firstOrNull()?.name

    @OptIn(DelicateCoroutinesApi::class)
    fun launch(
        activity: Activity,
        game: Game,
        systemID: SystemID,
    ): Boolean {
        val installed = findInstalled(activity, systemID)
        if (installed == null) {
            val name = preferredEmulatorName(systemID) ?: return false
            Toast.makeText(
                activity,
                activity.getString(R.string.external_emulator_missing, name),
                Toast.LENGTH_LONG,
            ).show()
            return false
        }

        val documentUri = Uri.parse(game.fileUri)
        val folderUri = folderScopedUri(documentUri)
        val started =
            start(activity, buildIntent(installed, documentUri, folderUri, grant = true)) ||
                start(activity, buildIntent(installed, documentUri, folderUri, grant = false))

        if (!started) {
            Toast.makeText(
                activity,
                activity.getString(R.string.external_emulator_failed, installed.emulator.name),
                Toast.LENGTH_LONG,
            ).show()
            return false
        }

        GlobalScope.launch(Dispatchers.IO) {
            runCatching {
                retrogradeDb.gameDao().update(game.copy(lastPlayedAt = System.currentTimeMillis()))
            }
        }
        return true
    }

    private fun start(
        activity: Activity,
        intent: Intent,
    ): Boolean =
        try {
            activity.startActivity(intent)
            true
        } catch (e: SecurityException) {
            Timber.w(e, "Launch with permission grant refused, retrying without it")
            false
        } catch (e: Exception) {
            Timber.e(e, "Couldn't open external emulator")
            false
        }

    private fun buildIntent(
        installed: Installed,
        documentUri: Uri,
        folderUri: Uri,
        grant: Boolean,
    ): Intent {
        val intent = Intent().setComponent(installed.component)
        when (installed.emulator.style) {
            // Eden reads the file through the URI we hand it, so pass the one we have access to.
            Style.DATA_URI_TECH_DISCOVERED -> {
                intent.action = "android.nfc.action.TECH_DISCOVERED"
                intent.data = documentUri
            }
            Style.DATA_URI_VIEW -> {
                intent.action = Intent.ACTION_VIEW
                intent.data = folderUri
            }
            Style.BOOT_PATH_KENJI -> {
                intent.action = "org.kenjinx.android.LAUNCH_GAME"
                intent.putExtra("bootPath", folderUri.toString())
            }
            Style.BOOT_PATH_NETHER -> {
                intent.action = Intent.ACTION_MAIN
                intent.putExtra("bootPath", folderUri.toString())
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            Style.DOLPHIN_AUTOSTART -> {
                intent.action = Intent.ACTION_MAIN
                intent.addCategory("android.intent.category.LEANBACK_LAUNCHER")
                intent.putExtra("AutoStartFile", folderUri.toString())
            }
        }
        if (grant) {
            // Also attach the folder-scoped URI as ClipData so it's covered by the grant even when
            // the emulator reads it from an extra.
            val clip = ClipData.newRawUri("game", folderUri)
            if (intent.data != null && intent.data != folderUri) clip.addItem(ClipData.Item(intent.data))
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return intent
    }

    /**
     * The same file, but as a document inside a tree that is its own system folder
     * (content://.../tree/primary:ROMs/ps2/document/primary:ROMs/ps2/game.iso). Emulators that
     * were given access to that folder, like with ES-DE, recognise this form.
     */
    private fun folderScopedUri(documentUri: Uri): Uri =
        runCatching {
            val documentId = DocumentsContract.getDocumentId(documentUri)
            val folderId = documentId.substringBeforeLast('/', documentId)
            val tree = DocumentsContract.buildTreeDocumentUri(documentUri.authority, folderId)
            DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
        }.getOrDefault(documentUri)

    companion object {
        private const val EDEN_ACTIVITY = "org.yuzu.yuzu_emu.activities.EmulationActivity"

        val EDEN =
            Emulator(
                "Eden",
                listOf(
                    "dev.eden.eden_emulator/$EDEN_ACTIVITY",
                    "dev.legacy.eden_emulator/$EDEN_ACTIVITY",
                    "dev.eden.eden_emulator.nightly/$EDEN_ACTIVITY",
                    "dev.legacy.eden_emulator.nightly/$EDEN_ACTIVITY",
                ),
                Style.DATA_URI_TECH_DISCOVERED,
            )

        val KENJI = Emulator("Kenji-NX", listOf("org.kenjinx.android/.MainActivity"), Style.BOOT_PATH_KENJI)

        val ARMSX2 =
            Emulator(
                "ARMSX2",
                listOf(
                    "come.nanodata.armsx2/com.armsx2.MainActivity",
                    "come.nanodata.armsx2/kr.co.iefriends.pcsx2.MainActivity",
                    "com.armsx2/.MainActivity",
                    "com.armsx2.nightly/com.armsx2.MainActivity",
                ),
                Style.DATA_URI_VIEW,
            )

        val NETHERSX2 =
            Emulator(
                "NetherSX2",
                listOf(
                    "xyz.aethersx2.android/.EmulationActivity",
                    "xyz.aethersx2.tturnip/xyz.aethersx2.android.EmulationActivity",
                    "xyz.aethersx2.cturnip/xyz.aethersx2.android.EmulationActivity",
                ),
                Style.BOOT_PATH_NETHER,
            )

        val DOLPHIN =
            Emulator(
                "Dolphin",
                listOf("org.dolphinemu.dolphinemu/.ui.main.TvMainActivity"),
                Style.DOLPHIN_AUTOSTART,
            )

        fun emulatorsFor(systemID: SystemID): List<Emulator> =
            when (systemID) {
                SystemID.SWITCH -> listOf(EDEN, KENJI)
                SystemID.PS2 -> listOf(ARMSX2, NETHERSX2)
                SystemID.GAMECUBE, SystemID.WII -> listOf(DOLPHIN)
                else -> listOf()
            }

        fun isInstalled(
            context: Context,
            packageName: String,
        ): Boolean =
            runCatching { context.packageManager.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES) }.isSuccess
    }
}
