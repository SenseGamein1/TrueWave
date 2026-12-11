package com.truewave.callerid.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.truewave.callerid.data.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SpamShieldTileService : TileService() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val settings = settingsRepository.current()
            renderTile(settings.masterSpamShieldEnabled, settings.strictFocusMode)
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            var newShield = true
            var focus = false
            settingsRepository.update { cur ->
                newShield = !cur.masterSpamShieldEnabled
                focus = cur.strictFocusMode
                cur.copy(masterSpamShieldEnabled = newShield)
            }
            renderTile(newShield, focus)
        }
    }

    private fun renderTile(shieldOn: Boolean, focusMode: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (shieldOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "TrueWave Shield"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !shieldOn -> "Paused"
                focusMode -> "Strict Focus"
                else -> "Active"
            }
        }
        tile.updateTile()
    }
}
