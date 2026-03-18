package com.example.instantspot.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages the persistence of tourist places visited by the user.
 * Built for durability in the "Sector" to ensure rankings and stats are never lost.
 */
class HistoryManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "sector_history"
        private const val KEY_VISITED_IDS = "visited_place_ids"
        private const val KEY_TOTAL_VISITS = "total_visits"

        @Volatile
        private var instance: HistoryManager? = null

        fun getInstance(context: Context): HistoryManager {
            return instance ?: synchronized(this) {
                instance ?: HistoryManager(context.applicationContext).also { instance = it }
            }
        }
    }

    /**
     * Records a new visit if the spot hasn't been visited before.
     * Returns true if it's a first-time visit, false otherwise.
     */
    fun recordVisit(placeId: String): Boolean {
        val visitedIds = getVisitedIds().toMutableSet()
        if (visitedIds.contains(placeId)) return false

        visitedIds.add(placeId)
        prefs.edit()
            .putStringSet(KEY_VISITED_IDS, visitedIds)
            .putInt(KEY_TOTAL_VISITS, visitedIds.size)
            .apply()
        
        return true
    }

    /**
     * Returns the set of all unique place IDs visited.
     */
    fun getVisitedIds(): Set<String> {
        return prefs.getStringSet(KEY_VISITED_IDS, emptySet()) ?: emptySet()
    }

    /**
     * Returns the total count of unique places visited.
     */
    fun getVisitedCount(): Int {
        return prefs.getInt(KEY_TOTAL_VISITS, 0)
    }
}
