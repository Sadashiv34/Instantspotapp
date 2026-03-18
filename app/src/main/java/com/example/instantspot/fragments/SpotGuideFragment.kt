package com.example.instantspot.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.instantspot.R

class SpotGuideFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_spot_guide, container, false)

        view.findViewById<View>(R.id.btnCloseGuide).setOnClickListener {
            (requireActivity() as? com.example.instantspot.MainActivity)?.closePanel()
        }

        return view
    }
}