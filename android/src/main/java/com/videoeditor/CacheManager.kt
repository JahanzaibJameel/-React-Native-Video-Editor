package com.videoeditor

import android.content.Context
import android.util.Log
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

object CacheManager {
    
    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private var maxCacheSize = 100 * 1024 * 1024 // 100MB
    private var currentCacheSize = 0L
    
    init {
        // Schedule periodic cleanup
        executor.scheduleAtFixedRate({
            cleanupExpiredEntries()
        }, 5, 5, TimeUnit.MINUTES)
    }
    
    fun put(key: String, data: ByteArray, ttlMs: Long = 30 * 60 * 1000) { // 30 minutes default
        val entry = CacheEntry(data, System.currentTimeMillis() + ttlMs)
        cache[key] = entry
        
        // Update cache size
        synchronized(this) {
            currentCacheSize += data.size
        }
        
        // Check if we need to evict entries
        if (currentCacheSize > maxCacheSize) {
            evictLRUEntries()
        }
    }
    
    fun get(key: String): ByteArray? {
        val entry = cache[key] ?: return null
        
        if (entry.isExpired()) {
            cache.remove(key)
            return null
        }
        
        entry.lastAccessed = System.currentTimeMillis()
        return entry.data
    }
    
    fun remove(key: String): ByteArray? {
        val entry = cache.remove(key)
        if (entry != null) {
            synchronized(this) {
                currentCacheSize -= entry.data.size
            }
        }
        return entry?.data
    }
    
    fun clearAllCaches() {
        cache.clear()
        synchronized(this) {
            currentCacheSize = 0L
        }
    }
    
    fun clearNonEssentialCaches() {
        val currentTime = System.currentTimeMillis()
        val keysToRemove = mutableListOf<String>()
        
        cache.forEach { (key, entry) ->
            // Keep only recent and frequently accessed entries
            if (entry.isExpired() || 
                (currentTime - entry.lastAccessed > 10 * 60 * 1000)) { // 10 minutes
                keysToRemove.add(key)
            }
        }
        
        keysToRemove.forEach { key ->
            remove(key)
        }
    }
    
    fun getCacheStats(): CacheStats {
        return CacheStats(
            entryCount = cache.size,
            totalSize = currentCacheSize,
            maxSize = maxCacheSize
        )
    }
    
    private fun cleanupExpiredEntries() {
        val currentTime = System.currentTimeMillis()
        val expiredKeys = mutableListOf<String>()
        
        cache.forEach { (key, entry) ->
            if (entry.isExpired(currentTime)) {
                expiredKeys.add(key)
            }
        }
        
        expiredKeys.forEach { key ->
            remove(key)
        }
        
        if (expiredKeys.isNotEmpty()) {
            Log.d(TAG, "Cleaned up ${expiredKeys.size} expired cache entries")
        }
    }
    
    private fun evictLRUEntries() {
        val entriesByAccessTime = cache.entries
            .sortedBy { it.value.lastAccessed }
        
        var bytesToFree = currentCacheSize - (maxCacheSize * 0.8).toLong() // Free up to 80%
        
        for ((key, entry) in entriesByAccessTime) {
            if (bytesToFree <= 0) break
            
            remove(key)
            bytesToFree -= entry.data.size
        }
        
        Log.d(TAG, "Evicted LRU entries to free ${maxCacheSize * 0.8 - currentCacheSize + bytesToFree} bytes")
    }
    
    fun setMaxCacheSize(size: Long) {
        maxCacheSize = size
        if (currentCacheSize > maxCacheSize) {
            evictLRUEntries()
        }
    }
    
    private const val TAG = "CacheManager"
}

data class CacheEntry(
    val data: ByteArray,
    val expirationTime: Long,
    var lastAccessed: Long = System.currentTimeMillis()
) {
    fun isExpired(currentTime: Long = System.currentTimeMillis()): Boolean {
        return currentTime > expirationTime
    }
}

data class CacheStats(
    val entryCount: Int,
    val totalSize: Long,
    val maxSize: Long
)
