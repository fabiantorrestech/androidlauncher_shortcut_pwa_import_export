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
import com.example.shortcutpwahelper.R
import com.example.shortcutpwahelper.databinding.FragmentRestoreBinding
import com.example.shortcutpwahelper.model.RestoreState
import com.example.shortcutpwahelper.restore.RestoreViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class RestoreFragment : Fragment() {

    private var _binding: FragmentRestoreBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RestoreViewModel by viewModels()

    private val openFileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri -> viewModel.loadBackup(uri) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRestoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnLoadBackup.setOnClickListener { launchFilePicker() }

        binding.btnStartRestore.setOnClickListener {
            val isGeneric = binding.rgRestoreMethod.checkedRadioButtonId == R.id.rb_generic
            if (isGeneric) viewModel.startGenericRestore() else viewModel.startDirectRestore()
        }

        binding.rbDirect.isEnabled = viewModel.isDirectInjectAvailable

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.loadedBackup.collect { backup ->
                if (backup != null) {
                    val summary = getString(R.string.restore_loaded, backup.shortcuts.size, backup.sourceLauncher)
                    binding.tvBackupSummary.text = summary
                    binding.tvBackupSummary.visibility = View.VISIBLE
                    binding.cardMethod.visibility = View.VISIBLE
                    binding.btnStartRestore.isEnabled = true
                } else {
                    binding.tvBackupSummary.visibility = View.GONE
                    binding.cardMethod.visibility = View.GONE
                    binding.btnStartRestore.isEnabled = false
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.restoreState.collect { state -> applyRestoreState(state) }
        }

        binding.rgRestoreMethod.setOnCheckedChangeListener { _, checkedId ->
            binding.tvMethodInfo.text = if (checkedId == R.id.rb_generic) {
                getString(R.string.restore_generic_info)
            } else {
                if (viewModel.isDirectInjectAvailable) ""
                else getString(R.string.restore_direct_unavailable)
            }
        }
    }

    private fun applyRestoreState(state: RestoreState) {
        when (state) {
            is RestoreState.Idle -> {
                binding.progressRestore.visibility = View.GONE
                binding.tvRestoreStatus.visibility = View.GONE
                binding.btnStartRestore.isEnabled = viewModel.loadedBackup.value != null
                binding.btnLoadBackup.isEnabled = true
            }
            is RestoreState.Running -> {
                binding.progressRestore.visibility = View.VISIBLE
                binding.progressRestore.max = state.total
                binding.progressRestore.progress = state.current
                binding.tvRestoreStatus.visibility = View.VISIBLE
                binding.tvRestoreStatus.text = getString(R.string.restore_progress, state.current, state.total, state.label)
                binding.btnStartRestore.isEnabled = false
                binding.btnLoadBackup.isEnabled = false
            }
            is RestoreState.Done -> {
                binding.progressRestore.visibility = View.GONE
                binding.tvRestoreStatus.text = getString(R.string.restore_done)
                binding.tvRestoreStatus.visibility = View.VISIBLE
                binding.btnStartRestore.isEnabled = true
                binding.btnLoadBackup.isEnabled = true
                viewModel.resetState()
            }
            is RestoreState.Error -> {
                binding.progressRestore.visibility = View.GONE
                binding.tvRestoreStatus.visibility = View.GONE
                binding.btnStartRestore.isEnabled = true
                binding.btnLoadBackup.isEnabled = true
                Snackbar.make(binding.root, getString(R.string.restore_error, state.message), Snackbar.LENGTH_LONG).show()
                viewModel.resetState()
            }
        }
    }

    private fun launchFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        openFileLauncher.launch(intent)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
