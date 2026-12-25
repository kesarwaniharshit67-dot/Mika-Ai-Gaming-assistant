package com.mika.ai.core.memory

import org.junit.Assert.assertEquals
import org.junit.Test

class MemorySearchEngineTest {
    @Test
    fun detectDuplicateIds_findsNearDuplicateFacts() {
        val dupes = MemorySearchEngine.detectDuplicateIds(listOf(
            StructuredMemory(1L, "Games", "I play BGMI 4 finger claw"),
            StructuredMemory(2L, "Games", "i play bgmi 4 finger claw!")
        ))
        assertEquals(setOf(2L), dupes)
    }
}
