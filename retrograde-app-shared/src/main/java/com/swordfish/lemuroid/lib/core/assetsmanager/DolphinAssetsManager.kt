package com.swordfish.lemuroid.lib.core.assetsmanager

import android.content.SharedPreferences
import com.swordfish.lemuroid.lib.core.CoreUpdater
import com.swordfish.lemuroid.lib.library.CoreID
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Dolphin needs its "Sys" folder (game fixes, fonts, Wii system data) next to the core, at
 * <system>/dolphin-emu/Sys. It's published with the core on this app's own GitHub releases.
 */
class DolphinAssetsManager : CoreID.AssetsManager {
    override suspend fun clearAssets(directoriesManager: DirectoriesManager) {
        withContext(Dispatchers.IO) { getSysDirectory(directoriesManager).deleteRecursively() }
    }

    override suspend fun retrieveAssetsIfNeeded(
        coreUpdaterApi: CoreUpdater.CoreManagerApi,
        directoriesManager: DirectoriesManager,
        sharedPreferences: SharedPreferences,
    ) {
        val sysDirectory = getSysDirectory(directoriesManager)
        val upToDate =
            withContext(Dispatchers.IO) {
                sysDirectory.isDirectory &&
                    sharedPreferences.getString(VERSION_KEY, null) == VERSION
            }
        if (upToDate) return

        try {
            val response = coreUpdaterApi.downloadZip(SYS_URL)
            if (!response.isSuccessful) throw Exception("Download failed: ${response.code()}")

            withContext(Dispatchers.IO) {
                val dolphinDirectory = sysDirectory.parentFile!!
                val temp = File(dolphinDirectory, "Sys.tmp")
                temp.deleteRecursively()
                temp.mkdirs()

                response.body()?.use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        // Entries look like "Sys/GameSettings/GALE01.ini".
                        val relative = entry.name.removePrefix("Sys/").removePrefix("Sys")
                        if (relative.isEmpty() || relative.contains("..")) continue
                        val dest = File(temp, relative)
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            dest.outputStream().use { zip.copyTo(it) }
                        }
                    }
                }

                sysDirectory.deleteRecursively()
                if (!temp.renameTo(sysDirectory)) throw Exception("Couldn't install Dolphin system files")
            }

            sharedPreferences.edit().putString(VERSION_KEY, VERSION).commit()
        } catch (e: Throwable) {
            Timber.e(e, "Failed to download Dolphin system files")
        }
    }

    private suspend fun getSysDirectory(directoriesManager: DirectoriesManager): File =
        withContext(Dispatchers.IO) {
            File(directoriesManager.getSystemDirectory(), "dolphin-emu/Sys")
        }

    companion object {
        private const val VERSION = "1"
        private const val VERSION_KEY = "dolphin_sys_version_key"
        const val RELEASE_URL = "https://github.com/dxtchman/andys-emulator/releases/download/dolphin-core"
        private const val SYS_URL = "$RELEASE_URL/dolphin-sys.zip"
    }
}
