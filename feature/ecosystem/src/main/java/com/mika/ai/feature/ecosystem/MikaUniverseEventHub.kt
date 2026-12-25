package com.mika.ai.feature.ecosystem

import com.mika.ai.os.MikaEventBus
import com.mika.ai.os.MikaUniverseEvent

object MikaUniverseEventHub {
    const val TOTAL_OFFICIAL_MODULES = 13

    fun broadcastSkinChange(skinId: String) = MikaEventBus.emit(MikaUniverseEvent.ThemeSkinChanged(skinId))
    fun broadcastFocusChange(profileId: String) = MikaEventBus.emit(MikaUniverseEvent.FocusModeChanged(profileId))
}
