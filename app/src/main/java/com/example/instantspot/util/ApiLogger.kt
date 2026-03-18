package com.example.instantspot.util

import android.util.Log

/**
 * CTO Observability Helper: Tracks every API call and its justification.
 */
object ApiLogger {
    private const val TAG = "CTO_API_AUDIT"
    
    data class ApiCall(
        val type: String,
        val reason: String,
        val timestamp: Long = System.currentTimeMillis()
    )

    private val _history = mutableListOf<ApiCall>()
    val history: List<ApiCall> get() = _history

    var totalEstimatedCost = 0.0

    fun log(type: String, reason: String) {
        val call = ApiCall(type, reason)
        _history.add(call)
        
        // Approximate pricing for estimation logic
        val cost = when (type.lowercase()) {
            "places" -> 0.03
            "routes" -> 0.05
            "roads"  -> 0.01
            else     -> 0.00
        }
        totalEstimatedCost += cost
        
        Log.i(TAG, "[$type] Call triggered by: $reason (Est. Cost: $$cost)")
    }

    fun getSummary(): String {
        val total = _history.size
        val places = _history.count { it.type.lowercase() == "places" }
        val routes = _history.count { it.type.lowercase() == "routes" }
        val roads  = _history.count { it.type.lowercase() == "roads" }
        
        return "Total Calls: $total\nPlaces: $places | Routes: $routes | Roads: $roads\nEst. Total: $%.2f".format(totalEstimatedCost)
    }
}
