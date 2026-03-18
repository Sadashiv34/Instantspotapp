package com.example.instantspot.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment

class LeaderboardFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val tv = TextView(requireContext())
        tv.text = "Leaderboard Coming Soon"
        tv.setTextColor(0xFFFFFFFF.toInt())
        tv.gravity = android.view.Gravity.CENTER
        tv.textSize = 24f
        return tv
    }
}
