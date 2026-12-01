package com.swordfish.lemuroid.app.shared.game.viewmodel

import android.content.Context
import com.swordfish.lemuroid.lib.library.CoreID
import com.swordfish.lemuroid.lib.library.db.entity.Game

/**
 * Remembers that an auto-save is being loaded until the game proves it runs. If the app is closed
 * or killed while the game is black or frozen, the marker survives and the next launch skips that
 * auto-save instead of getting stuck on it again.
 */
class AutoSaveGuard(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isPending(game: Game, coreID: CoreID): Boolean = prefs.getBoolean(key(game, coreID), false)

    // commit() rather than apply(): this has to be on disk before a possibly fatal state load.
    fun markPending(game: Game, coreID: CoreID) {
        prefs.edit().putBoolean(key(game, coreID), true).commit()
    }

    fun clear(game: Game, coreID: CoreID) {
        prefs.edit().remove(key(game, coreID)).commit()
    }

    private fun key(game: Game, coreID: CoreID) = "pending_${coreID.coreName}_${game.fileName.hashCode()}"

    companion object {
        private const val PREFS = "autosave_guard"
    }
}
