package com.tvtube.app

import android.util.Log
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class SponsorSegment(
    val uuid: String,
    val category: String,
    val startTime: Double,
    val endTime: Double
)

/**
 * Fetches and caches community-submitted segments (sponsor, intro, outro, selfpromo, etc.)
 * from the SponsorBlock API without blocking video playback.
 */
class SponsorBlockManager {
    private val cache = ConcurrentHashMap<String, List<SponsorSegment>>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val executor = Executors.newSingleThreadExecutor()

    fun fetchSegmentsIfNeeded(videoId: String, onLoaded: () -> Unit) {
        if (videoId.isBlank() || cache.containsKey(videoId) || !inFlight.add(videoId)) {
            return
        }
        executor.execute {
            try {
                val segments = requestSegments(videoId)
                cache[videoId] = segments
                Log.i(TAG, "Cached ${segments.size} SponsorBlock segment(s) for $videoId")
            } catch (e: Exception) {
                Log.w(TAG, "SponsorBlock lookup failed for $videoId: ${e.message}")
                cache.putIfAbsent(videoId, emptyList())
            } finally {
                inFlight.remove(videoId)
                onLoaded()
            }
        }
    }

    fun findActiveSegment(
        videoId: String,
        positionSeconds: Double,
        skippedUuids: Set<String>,
        enabledCategories: Set<String>
    ): SponsorSegment? {
        if (videoId.isBlank() || positionSeconds < 0.0 || enabledCategories.isEmpty()) return null
        val segments = cache[videoId] ?: return null
        for (segment in segments) {
            if (segment.uuid in skippedUuids) continue
            if (segment.category !in enabledCategories) continue
            if (positionSeconds >= segment.startTime && positionSeconds < (segment.endTime - END_EPSILON_SECONDS)) {
                return segment
            }
        }
        return null
    }

    private fun requestSegments(videoId: String): List<SponsorSegment> {
        val encodedVideoId = URLEncoder.encode(videoId, "UTF-8")
        val categoriesJson =
            """["sponsor","selfpromo","exclusive_access","interaction","intro","outro","preview","filler","music_offtopic"]"""
        val encodedCategories = URLEncoder.encode(categoriesJson, "UTF-8")
        val endpoint = "$API_BASE_URL?videoID=$encodedVideoId&categories=$encodedCategories"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "tvTube-Lite/1.0.0")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                emptyList()
            } else if (code != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "SponsorBlock API HTTP $code for $videoId")
                emptyList()
            } else {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                parseSegments(body)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseSegments(jsonBody: String): List<SponsorSegment> {
        val arr = JSONArray(jsonBody)
        val result = ArrayList<SponsorSegment>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val seg = obj.optJSONArray("segment") ?: continue
            if (seg.length() < 2) continue
            val start = seg.optDouble(0, -1.0)
            val end = seg.optDouble(1, -1.0)
            if (start < 0.0 || end <= start) continue
            val uuid = obj.optString("UUID").ifBlank { "$i-$start-$end" }
            val category = obj.optString("category", "sponsor")
            result.add(SponsorSegment(uuid, category, start, end))
        }
        return result
    }

    fun shutdown() {
        executor.shutdownNow()
    }

    companion object {
        private const val TAG = "tvTubeSponsorBlock"
        private const val API_BASE_URL = "https://sponsor.ajay.app/api/skipSegments"
        private const val TIMEOUT_MS = 5000
        private const val END_EPSILON_SECONDS = 0.5

        fun skipButtonLabel(category: String): String = when (category) {
            "intro" -> "Skip Intro"
            "outro" -> "Skip Outro"
            "selfpromo" -> "Skip Self-Promo"
            "exclusive_access" -> "Skip Exclusive"
            "interaction" -> "Skip Interaction"
            "preview" -> "Skip Preview"
            "filler" -> "Skip Filler"
            "music_offtopic" -> "Skip Off-Topic"
            else -> "Skip Sponsor"
        }
    }
}
