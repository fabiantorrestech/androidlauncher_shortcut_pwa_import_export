# Claude Context

## App: ShortcutPorter
Android utility (minSdk 26, Kotlin, XML Views + Material 3) for backup/migrate/batch-restore of PWAs and web shortcuts between launchers. Single-activity with NavHostFragment + BottomNavigationView.

## Architecture

### Shizuku Layer (`shizuku/ShizukuHelper.kt`)
All cross-app DB/ContentProvider access goes through Shizuku (no root required).
- Permission: `rikka.shizuku.permission.API_23`
- Strategy: direct `ContentResolver.query()` only. Returns `null` on `SecurityException` (Shizuku 13.x removed `newProcess` from public API, so no shell fallback).
- Drivers return empty list when `ShizukuHelper.query` returns null; UI surfaces the Shizuku status to the user.

### Driver Architecture
Interface: `driver/LauncherDriver.kt` | Registry: `driver/DriverRegistry.kt`

| Driver | Class | Launcher(s) | CP Authority Pattern |
|---|---|---|---|
| AOSP | AospDriver | Pixel, Nothing, Niagara | `[pkg].settings` |
| Samsung | SamsungDriver | One UI | `[pkg].settings` (table: `workspace_items`) |
| CCLauncher | CcLauncherDriver | CCLauncher | `[pkg].settings` (also CP insert for inject) |
| Legacy | LegacyDriver | Fallback | auto-detected via shell |

Known launcher packages in DriverRegistry:
- Pixel: `com.google.android.apps.nexuslauncher`
- Nothing: `com.nothing.launcher`
- Niagara: `bitpit.launcher`
- Samsung: `com.sec.android.app.launcher`
- CCLauncher: `com.cclauncher.android`

Web shortcut itemType values (Launcher3): `1` = ITEM_TYPE_SHORTCUT. Filter: `intent LIKE '%http%'`.

### Data Models (`model/`)
- **ShortcutEntry**: `id, label, url, intentString, browserComponent, iconBase64, screen, cellX, cellY`
- **ShortcutBackup**: `version=1, exportedAt (ISO 8601), sourceLauncher (pkg), driverUsed, shortcuts: List<ShortcutEntry>`
- **RestoreState**: sealed class — `Idle | Running(current: Int, total: Int, label: String) | Done | Error(message: String)`

Backup file: `shortcuts_backup.json`. Icons: Base64-encoded PNG BLOBs from launcher DB.

### Intent String Format
Raw Android Intent URI from DB `intent` column: `#Intent;action=android.intent.action.VIEW;component=com.android.chrome/...;end`
Parse: `Intent.parseUri(intentString, Intent.URI_INTENT_SCHEME)`
URL location: intent data URI OR extra `android.intent.extra.TEXT` OR extra `S.browser_fallback_url`.
Browser component: `intent.component?.packageName`

### Restore Flows
**Generic** (`restore/RestoreManager`): fires `ACTION_VIEW` per URL targeting `browserComponent` → waits for `ACTION_RESTORE_NEXT` broadcast (handshake) → advances queue. Fallback timeout: `pref_restore_delay` preference (default 5000ms).
**Direct/CCLauncher** (`CcLauncherDriver.injectShortcuts`): ContentProvider insert → on `SecurityException`, surface error (root required). After successful inserts, broadcast `com.cclauncher.action.RELOAD`.

### Handshake Broadcast
Receiver: `restore/HandshakeReceiver.kt` (exported, registered in manifest)
Action: `com.example.shortcutpwahelper.ACTION_RESTORE_NEXT`
MacroDroid/Tasker fires this after "Add to Home Screen" automation completes for one URL.
`HandshakeReceiver` calls `(context.applicationContext as ShortcutPorterApp).restoreManager.advanceQueue()`.

### Application Class
`ShortcutPorterApp` (declared in manifest) holds singleton `RestoreManager` instance, shared between `HandshakeReceiver` (static context) and `RestoreViewModel`.

### Developer SDK Contract
Launchers get native ShortcutPorter support by exposing a ContentProvider:
- Authority: `[launcherPkg].settings`, Path: `favorites`
- Required columns: `_id INTEGER, title TEXT, intent TEXT, icon BLOB, itemType INTEGER, screen INTEGER, cellX INTEGER, cellY INTEGER`
- `itemType = 1` for web shortcuts
- `intent` format: `Intent.toUri(Intent.URI_INTENT_SCHEME)`
- Insert support: implement `ContentProvider.insert()` for the direct inject flow
- Reload signal: broadcast `[pkg].action.RELOAD` after DB changes (optional but recommended)
- ShortcutPorter's DriverRegistry checks `PackageManager` for the launcher; driver is selected by package name match.
