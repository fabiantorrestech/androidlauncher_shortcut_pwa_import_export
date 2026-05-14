package com.example.shortcutpwahelper.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shortcutpwahelper.R
import com.example.shortcutpwahelper.databinding.FragmentExportBinding
import com.example.shortcutpwahelper.export.ExportViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ExportFragment : Fragment() {

    private var _binding: FragmentExportBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ExportViewModel by viewModels()

    private val adapter = ShortcutAdapter { id, selected ->
        viewModel.toggleSelection(id, selected)
    }

    private val saveFileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri -> viewModel.export(uri) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentExportBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvShortcuts.layoutManager = LinearLayoutManager(requireContext())
        binding.rvShortcuts.adapter = adapter

        binding.btnScan.setOnClickListener { viewModel.scan() }

        binding.btnSelectAll.setOnClickListener {
            if (binding.btnSelectAll.text == getString(R.string.export_select_all)) {
                viewModel.selectAll()
                binding.btnSelectAll.text = getString(R.string.export_deselect_all)
            } else {
                viewModel.deselectAll()
                binding.btnSelectAll.text = getString(R.string.export_select_all)
            }
        }

        binding.btnExport.setOnClickListener { launchFilePicker() }

        viewLifecycleOwner.lifecycleScope.launch {
            combine(viewModel.state, viewModel.deselectedIds) { state, deselected -> state to deselected }
                .collect { (state, deselected) ->
                    adapter.setDeselectedIds(deselected)
                    applyState(state)
                }
        }
    }

    private fun applyState(state: ExportViewModel.UiState) {
        when (state) {
            is ExportViewModel.UiState.Idle -> {
                binding.progressScan.visibility = View.GONE
                binding.tvEmpty.visibility = View.VISIBLE
                binding.rvShortcuts.visibility = View.GONE
                binding.btnExport.isEnabled = false
                binding.tvFoundCount.visibility = View.GONE
                binding.btnSelectAll.visibility = View.GONE
            }
            is ExportViewModel.UiState.Scanning -> {
                binding.progressScan.visibility = View.VISIBLE
                binding.tvEmpty.visibility = View.GONE
                binding.btnScan.isEnabled = false
            }
            is ExportViewModel.UiState.Loaded -> {
                binding.progressScan.visibility = View.GONE
                binding.btnScan.isEnabled = true
                if (state.shortcuts.isEmpty()) {
                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.rvShortcuts.visibility = View.GONE
                    binding.btnExport.isEnabled = false
                    binding.tvFoundCount.visibility = View.GONE
                    binding.btnSelectAll.visibility = View.GONE
                } else {
                    binding.tvEmpty.visibility = View.GONE
                    binding.rvShortcuts.visibility = View.VISIBLE
                    binding.btnExport.isEnabled = true
                    binding.tvFoundCount.text = getString(R.string.export_found, state.shortcuts.size)
                    binding.tvFoundCount.visibility = View.VISIBLE
                    binding.btnSelectAll.visibility = View.VISIBLE
                    adapter.submitList(state.shortcuts)
                }
            }
            is ExportViewModel.UiState.Exporting -> {
                binding.progressScan.visibility = View.VISIBLE
                binding.btnExport.isEnabled = false
            }
            is ExportViewModel.UiState.ExportSuccess -> {
                binding.progressScan.visibility = View.GONE
                binding.btnExport.isEnabled = true
                Snackbar.make(binding.root, R.string.export_success, Snackbar.LENGTH_SHORT).show()
            }
            is ExportViewModel.UiState.Error -> {
                binding.progressScan.visibility = View.GONE
                binding.btnScan.isEnabled = true
                binding.btnExport.isEnabled = true
                Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun launchFilePicker() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, getString(R.string.export_file_name))
        }
        saveFileLauncher.launch(intent)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
