package com.mika.ai.core.memory

data class StructuredMemory(
    val id: Long,
    val category: String,
    val fact: String,
    val importance: Int = 5,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null
)

object MemorySearchEngine {
    fun detectDuplicateIds(items: List<StructuredMemory>): Set<Long> {
        val seen = mutableMapOf<String, Long>()
        val dupes = mutableSetOf<Long>()
        for (m in items) {
            val key = m.fact.lowercase().replace(Regex("""[^a-z0-9 ]"""), "").trim().take(24)
            if (key.isBlank()) continue
            if (seen.containsKey(key)) dupes.add(m.id) else seen[key] = m.id
        }
        return dupes
    }

    fun rankActive(items: List<StructuredMemory>, nowMs: Long = System.currentTimeMillis()): List<StructuredMemory> {
        return items
            .filter { it.expiresAt == null || it.expiresAt > nowMs }
            .sortedWith(compareByDescending<StructuredMemory> { it.importance }.thenByDescending { it.createdAt })
    }
}
