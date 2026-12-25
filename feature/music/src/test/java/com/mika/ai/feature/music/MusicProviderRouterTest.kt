package com.mika.ai.feature.music

import org.junit.Assert.assertTrue
import org.junit.Test

class MusicProviderRouterTest {
    @Test
    fun resolveMoodQuery_mapsBhojpuriAndGamingMoods() {
        assertTrue(MusicProviderRouter.resolveMoodQuery("bhojpuri song play karo").contains("bhojpuri"))
        assertTrue(MusicProviderRouter.resolveMoodQuery("energetic gaming music").contains("phonk"))
    }
}
