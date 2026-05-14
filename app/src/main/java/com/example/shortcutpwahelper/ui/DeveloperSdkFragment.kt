package com.example.shortcutpwahelper.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.shortcutpwahelper.databinding.FragmentDeveloperSdkBinding

class DeveloperSdkFragment : Fragment() {

    private var _binding: FragmentDeveloperSdkBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDeveloperSdkBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.tvProviderContract.text = PROVIDER_CONTRACT
        binding.tvIntentFormat.text = INTENT_FORMAT
        binding.tvInjectSupport.text = INJECT_SUPPORT
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private val PROVIDER_CONTRACT = """
ContentProvider authority:
  [launcherPkg].settings

Path:
  favorites

Required columns:
  _id        INTEGER  PRIMARY KEY AUTOINCREMENT
  title      TEXT     Shortcut display name
  intent     TEXT     Android Intent URI string
  icon       BLOB     PNG bitmap (may be null)
  itemType   INTEGER  1 = web shortcut
  screen     INTEGER  Home screen index (0-based)
  cellX      INTEGER  Column position on screen
  cellY      INTEGER  Row position on screen

ShortcutPorter identifies web shortcuts by:
  itemType = 1  AND  intent LIKE '%http%'

The provider must be exported and allow queries:
  android:exported="true"
""".trimIndent()

        private val INTENT_FORMAT = """
Shortcuts must store a valid Android Intent URI
in the `intent` column. Format:

  #Intent;
    action=android.intent.action.VIEW;
    category=android.intent.category.BROWSABLE;
    component=<browserPkg>/<activityClass>;
    S.browser_fallback_url=<encoded URL>;
  end

Build with:
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
  intent.setComponent(ComponentName(browserPkg, activityClass))
  val intentString = intent.toUri(Intent.URI_INTENT_SCHEME)

ShortcutPorter parses with:
  Intent.parseUri(intentString, Intent.URI_INTENT_SCHEME)

URL extraction order:
  1. intent.dataString (if http/https)
  2. extra "S.browser_fallback_url"
  3. extra "android.intent.extra.TEXT"
  4. Regex fallback: https?://[^\s;]+
""".trimIndent()

        private val INJECT_SUPPORT = """
To support direct shortcut injection from ShortcutPorter,
implement ContentProvider.insert() for the favorites path:

  override fun insert(uri: Uri, values: ContentValues?): Uri? {
      // Insert into your favorites table
      // Required values: title, intent, itemType, screen, cellX, cellY
      // Optional: icon (BLOB)
      val id = db.insert("favorites", null, values)
      notifyChange(uri, null)
      return ContentUris.withAppendedId(uri, id)
  }

After inserts, ShortcutPorter broadcasts:
  com.cclauncher.action.RELOAD  (for CCLauncher)
  [yourPkg].action.RELOAD        (for custom launchers)

To register your launcher with ShortcutPorter's DriverRegistry,
submit a PR adding your package name to AospDriver.supportedPackages
(if your schema matches the Launcher3 standard) or create a
dedicated driver class following the LauncherDriver interface.

Interface: com.example.shortcutpwahelper.driver.LauncherDriver
""".trimIndent()
    }
}
