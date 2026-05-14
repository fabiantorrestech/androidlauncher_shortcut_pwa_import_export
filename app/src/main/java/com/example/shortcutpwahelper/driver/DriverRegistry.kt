package com.example.shortcutpwahelper.driver

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.preference.PreferenceManager

object DriverRegistry {

    private val drivers: List<LauncherDriver> = listOf(
        CcLauncherDriver,
        SamsungDriver,
        AospDriver,
        LegacyDriver
    )

    private const val PREF_LAUNCHER_OVERRIDE = "pref_launcher_override_package"

    /**
     * Detects the best matching driver for the current device.
     * Checks user override first, then the system default home app,
     * then any installed known launcher, then falls back to LegacyDriver.
     */
    fun detect(context: Context): Pair<LauncherDriver, String?> {
        // User override takes highest priority
        val overridePkg = getOverridePackage(context)
        if (overridePkg != null) {
            return (findDriverForPackage(overridePkg) ?: LegacyDriver) to overridePkg
        }

        val defaultPkg = getDefaultLauncherPackage(context)

        // Try exact match against the default launcher
        if (defaultPkg != null) {
            for (driver in drivers) {
                if (defaultPkg in driver.supportedPackages) return driver to defaultPkg
            }
        }

        // Fall back: check all installed launchers in driver priority order
        val pm = context.packageManager
        for (driver in drivers) {
            for (pkg in driver.supportedPackages) {
                if (isInstalled(pm, pkg)) return driver to pkg
            }
        }

        return LegacyDriver to defaultPkg
    }

    /** Returns the user-set launcher package override, or null if none is set. */
    fun getOverridePackage(context: Context): String? =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(PREF_LAUNCHER_OVERRIDE, null)
            .takeIf { !it.isNullOrBlank() }

    /** Saves a launcher package override. Pass null to clear the override (revert to auto-detect). */
    fun setOverridePackage(context: Context, pkg: String?) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().apply {
            if (pkg == null) remove(PREF_LAUNCHER_OVERRIDE) else putString(PREF_LAUNCHER_OVERRIDE, pkg)
        }.apply()
    }

    /**
     * Returns (driverName, packageName) for every known launcher that is currently installed.
     * Used to populate the launcher picker dialog.
     */
    fun getInstalledKnownLaunchers(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        return drivers
            .filter { it !== LegacyDriver }
            .flatMap { driver -> driver.supportedPackages.map { pkg -> driver.driverName to pkg } }
            .filter { (_, pkg) -> isInstalled(pm, pkg) }
    }

    /** Returns the package name of the current default home app, or null. */
    fun getDefaultLauncherPackage(context: Context): String? {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val info = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName
    }

    private fun findDriverForPackage(pkg: String): LauncherDriver? =
        drivers.firstOrNull { pkg in it.supportedPackages }

    private fun isInstalled(pm: PackageManager, packageName: String): Boolean = try {
        pm.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
