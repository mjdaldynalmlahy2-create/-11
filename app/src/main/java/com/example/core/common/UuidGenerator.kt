package com.example.core.common

import java.security.SecureRandom
import java.util.concurrent.TimeUnit

object UuidGenerator {
    private val random = SecureRandom()
    private const val MAX_CACHE_SIZE = 10_000
    private val TTL_MILLIS = TimeUnit.HOURS.toMillis(24)

    private val cache = object : LinkedHashMap<String, Long>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>): Boolean {
            return size > MAX_CACHE_SIZE
        }
    }

    @Synchronized
    fun nextId(prefix: String = "EXP"): String {
        val now = System.currentTimeMillis()
        cleanupExpired(now)

        repeat(100) {
            val candidate = generateUuidV4(prefix)
            if (!cache.containsKey(candidate)) {
                cache[candidate] = now
                return candidate
            }
        }

        val fallback = "$prefix-${now}-${random.nextInt(999999)}"
        cache[fallback] = now
        return fallback
    }

    @Synchronized
    fun registerExisting(id: String) {
        if (id.isNotBlank()) {
            cache[id] = System.currentTimeMillis()
        }
    }

    @Synchronized
    fun cacheSize(): Int = cache.size

    private fun cleanupExpired(now: Long) {
        val iterator = cache.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value > TTL_MILLIS) {
                iterator.remove()
            }
        }
    }

    private fun generateUuidV4(prefix: String): String {
        val b = ByteArray(16)
        random.nextBytes(b)
        b[6] = ((b[6].toInt() and 0x0f) or 0x40).toByte()
        b[8] = ((b[8].toInt() and 0x3f) or 0x80).toByte()
        val hex = b.joinToString("") { "%02x".format(it) }
        return "$prefix-${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
    }
}
