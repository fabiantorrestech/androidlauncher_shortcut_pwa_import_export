package com.example.shortcutpwahelper.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.shortcutpwahelper.R
import com.example.shortcutpwahelper.databinding.FragmentMoreBinding

class MoreFragment : Fragment() {

    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.cardDeveloperSdk.setOnClickListener {
            findNavController().navigate(R.id.action_more_to_developerSdk)
        }
        binding.cardSettings.setOnClickListener {
            findNavController().navigate(R.id.action_more_to_settings)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
