package com.example.shortcutpwahelper.ui

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.shortcutpwahelper.R
import com.example.shortcutpwahelper.databinding.FragmentHomeBinding
import com.example.shortcutpwahelper.driver.DriverRegistry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import rikka.shizuku.Shizuku

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) refreshShizukuStatus()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        Shizuku.addRequestPermissionResultListener(permissionListener)

        binding.btnGrantShizuku.setOnClickListener { ShizukuHelper.requestPermission() }
        binding.btnGoExport.setOnClickListener { findNavController().navigate(R.id.exportFragment) }
        binding.btnGoRestore.setOnClickListener { findNavController().navigate(R.id.restoreFragment) }
        binding.btnChangeLauncher.setOnClickListener { showLauncherPicker() }

        refreshLauncherInfo()
        refreshShizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
    }

    private fun refreshLauncherInfo() {
        val (driver, pkg) = DriverRegistry.detect(requireContext())
        val displayPkg = pkg ?: DriverRegistry.getDefaultLauncherPackage(requireContext())
        binding.tvLauncherName.text = displayPkg ?: getString(R.string.home_launcher_unknown)
        binding.tvDriverName.text = driver.driverName
    }

    private fun refreshShizukuStatus() {
        val available = ShizukuHelper.isAvailable()
        val granted = ShizukuHelper.isPermissionGranted()
        binding.chipShizukuStatus.text = when {
            !available -> getString(R.string.home_shizuku_not_running)
            !granted -> getString(R.string.home_shizuku_denied)
            else -> getString(R.string.home_shizuku_granted)
        }
        binding.btnGrantShizuku.visibility = if (available && !granted) View.VISIBLE else View.GONE
    }

    private fun showLauncherPicker() {
        val ctx = requireContext()
        val defaultPkg = DriverRegistry.getDefaultLauncherPackage(ctx) ?: "unknown"
        val knownLaunchers = DriverRegistry.getInstalledKnownLaunchers(ctx)
        val currentOverride = DriverRegistry.getOverridePackage(ctx)

        // Build display labels and corresponding package values
        // Index 0 = auto-detect, 1..N = known launchers, last = manual entry sentinel
        val MANUAL_SENTINEL = "__manual__"
        val labels = buildList {
            add(getString(R.string.home_picker_auto_detect, defaultPkg))
            knownLaunchers.forEach { (name, pkg) -> add("$name ($pkg)") }
            add(getString(R.string.home_picker_manual))
        }.toTypedArray()

        val packageValues = buildList {
            add(null) // auto-detect
            knownLaunchers.forEach { (_, pkg) -> add(pkg) }
            add(MANUAL_SENTINEL)
        }

        // Pre-select whichever item matches the current override
        val checkedItem = when {
            currentOverride == null -> 0
            else -> packageValues.indexOfFirst { it == currentOverride }.takeIf { it >= 0 } ?: 0
        }

        var selectedIndex = checkedItem

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.home_picker_title)
            .setSingleChoiceItems(labels, checkedItem) { _, which ->
                selectedIndex = which
            }
            .setPositiveButton(R.string.ok) { _, _ ->
                when (val selected = packageValues[selectedIndex]) {
                    null -> {
                        DriverRegistry.setOverridePackage(ctx, null)
                        refreshLauncherInfo()
                    }
                    MANUAL_SENTINEL -> showManualEntryDialog()
                    else -> {
                        DriverRegistry.setOverridePackage(ctx, selected)
                        refreshLauncherInfo()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showManualEntryDialog() {
        val ctx = requireContext()
        val input = EditText(ctx).apply {
            hint = getString(R.string.home_picker_manual_hint)
            // Pre-fill with current override if it's already a manual (unknown) package
            val current = DriverRegistry.getOverridePackage(ctx)
            if (current != null) setText(current)
            setSingleLine()
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.home_picker_manual_title)
            .setView(input)
            .setPositiveButton(R.string.ok) { _, _ ->
                val pkg = input.text.toString().trim()
                if (pkg.isNotBlank()) {
                    DriverRegistry.setOverridePackage(ctx, pkg)
                    refreshLauncherInfo()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        _binding = null
        super.onDestroyView()
    }
}
