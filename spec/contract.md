# Contract v1

Normative for contract version 1. A module that follows this page works with Ura installed and without it.

## 1. Roles

- **Ura** is the private host: media library, Console, Module Manager, theme and language settings, app PIN, `FLAG_SECURE`. Its package is `me.yoganata.ura`.
- **A module app** is a public standalone Android app with its own `applicationId` and its own repo.
- **The contract package** is `me.yoganata.ura.contract`.
- **This repo** is the only shared artifact. Neither side depends on the other's source.

A module runs on its own. Ura adds theme and language, a catalogue, and installs. Nothing else.

## 2. Release signing

One release key signs every official APK, Ura included, and lives outside every repo. The key is not a runtime secret: this contract is public, so integration is based on certificate pins, never on a shared token.

A build signed with another key is supported and stays standalone. The AIDL permission does not police it, because that permission is checked on the caller; the index certificate pin does, because Ura refuses to install or adopt an APK whose certificate is not pinned. Ura binds only modules it installed itself.

The certificate digest of the signed APK is published in the index as `signatureSha256` (see `spec/index.md`).

## 3. Discovery

The module declares one metadata entry inside `<application>`:

```xml
<meta-data
    android:name="me.yoganata.ura.module"
    android:resource="@xml/ura_module" />
```

`res/xml/ura_module.xml` must validate against `schema/ura_module.xsd`:

| Attribute | Meaning |
|---|---|
| `contractVersionMin` | Lowest contract version this build implements |
| `contractVersionMax` | Highest contract version this build implements |
| `service` | Fully qualified `Service` class Ura binds |
| `launchActivity` | Fully qualified launcher activity Ura starts |
| `launcherAlias` | Fully qualified `activity-alias` that carries the launcher icon |

Ura reads it with `PackageManager.getPackageInfo(pkg, GET_META_DATA)` and `ApplicationInfo.loadXmlMetaData(pm, "me.yoganata.ura.module")`. Scanning installed packages on Android 11+ needs `QUERY_ALL_PACKAGES`, which Ura can hold because it never ships through Play.

A module whose metadata is missing, malformed, or whose range excludes Ura's `CONTRACT_VERSION` is shown as incompatible and is never bound. Ura must not crash on a broken module.

## 4. Permission and binding

Ura declares the permission:

```xml
<permission
    android:name="me.yoganata.ura.permission.MODULE"
    android:protectionLevel="signature" />
<uses-permission android:name="me.yoganata.ura.permission.MODULE" />
```

The module exposes its service with that permission:

```xml
<service
    android:name=".ModuleService"
    android:exported="true"
    android:permission="me.yoganata.ura.permission.MODULE" />
```

- Ura binds an explicit `ComponentName(pkg, service)` with `BIND_AUTO_CREATE`. No intent action, no implicit discovery.
- The permission is checked on the caller. Ura holds it as the declarer; other apps do not, so only Ura can bind the service. The module's own key is irrelevant here.
- The permission protects the module from every other app. It does not prove the module is official: that is the index certificate pin plus the installer check in section 7.
- The permission exists only while Ura is installed. Before that, nobody can bind, which is the intended fail-closed state.
- A bind that fails (missing class, not exported, wrong permission) marks the module incompatible for that session. Ura never crashes on it.
- Ura unbinds when its own process leaves the foreground.

## 5. Interface

`IModule` carries two calls and two constants:

| Member | Meaning |
|---|---|
| `THEME_LIGHT = 0` | Light theme |
| `THEME_DARK = 1` | Dark theme |
| `setTheme(int mode)` | Apply and persist one of the constants |
| `setLanguage(String tag)` | Apply and persist a BCP-47 tag; `""` means follow the system locale |

Rules:

- Both calls arrive on a binder thread. Return in under 50 ms: store the value and apply it on the next frame, never touch disk or the network synchronously.
- A bind starts the module process when needed. The service answers on a cold start, with no activity and no UI.
- `tag` is never null. Ura sends `""` for the system default.
- An exception thrown by the module is a contract violation. Ura treats `RemoteException` as a dead binding, retries on the next foreground, and never surfaces a crash.
- Unknown `mode` values must be ignored, not rejected with an exception.
- Values persist across reboots and across Ura being uninstalled. Ura pushes them again on the next bind, it does not assume the module kept them.

## 6. Versioning

- Ura holds `CONTRACT_VERSION = 1` for this tag.
- A module declares the inclusive range it implements. Ura binds only when `min <= CONTRACT_VERSION <= max`.
- Within a major version, changes are additive: a new method or a new constant. A module built against v1 stays valid.
- Removing a method, renaming one, changing an argument type, or changing the meaning of a value raises the major version.
- Ura calls only the methods that existed at the module's `contractVersionMin`. An old module that lacks a newer method is not an error state.

## 7. Managed or standalone

A module becomes **managed** the first time it observes that `me.yoganata.ura` installed it. The flag is a latch in the module's own storage, because the installer field describes the most recent install and a later manual update would otherwise undo it.

```kotlin
// Once true, stays true until the app is uninstalled or its data is cleared.
val managed = prefs.getBoolean("managed", false) || installedByUra()
```

- Ura installs through `PackageInstaller` sessions, which records `installingPackageName`. On first run the module stores the latch.
- A later manual update changes the recorded installer, and the latch keeps the module managed. This is intended.
- Clearing the module's data drops the latch. The module becomes standalone until Ura installs it again.
- A manually installed module is adopted only when the user asks for it and Ura installs the APK through `PackageInstaller` again. A successful bind is never adoption.
- Ura binds only modules it installed. A standalone build is shown as unmanaged, is never bound, and never receives theme or language.
- Uninstalling a module removes the flag with the app. Ura keeps no list it cannot rebuild.

## 8. Launcher visibility

Only the alias carries the launcher intent filter, and only the module changes its own component state. Android requires the platform signature for `CHANGE_COMPONENT_ENABLED_STATE` on another package, so Ura cannot do it.

The rule:

```
visible = !(managed && uraInstalled)
```

- Recompute at four moments: process start, `BOOT_COMPLETED`, `ACTION_PACKAGE_ADDED` or `ACTION_PACKAGE_REMOVED` for `me.yoganata.ura`, and a daily `WorkManager` check.
- Ignore `ACTION_PACKAGE_REMOVED` when `EXTRA_REPLACING` is true. An Ura update is not an uninstall, and the icon must not flicker.
- Fail open. If the installer or Ura's presence cannot be read, show the icon.
- Ura starts `launchActivity` once after an install or update of the module, before it reports success. That launch lets the module apply the visibility rule.
- Ura rescans installed packages on every start. It never trusts a stored list, so wiping Ura's data cannot strand a hidden module.
- A module force-stopped by hand while hidden receives no broadcast until it is started again, so the only recovery is reinstalling it. This is accepted, documented in the module, and is not a bug.

The alias entry, target activity, receiver, and `<queries>` are in `samples/manifest-fragment.xml`.

## 9. Theme and language

- Ura is the source. A module never pushes its own setting to Ura.
- Ura calls `setTheme` and `setLanguage` on every successful bind, then on every change while bound.
- When Ura is absent, the module uses its own setting, or the last value it received, whichever the module prefers. It must not block startup waiting for Ura.
- Language is a BCP-47 tag (`id`, `en`, `en-GB`), not a display name and not an index.

## 10. Module checklist

- [ ] `applicationId` is `me.yoganata.<module>`, one word, not a Ura prefix.
- [ ] `IModule.aidl` copied unchanged, and `buildFeatures { aidl = true }` is set. AGP does not compile AIDL by default.
- [ ] `res/xml/ura_module.xml` passes the XSD and names real classes.
- [ ] Service exported with `me.yoganata.ura.permission.MODULE`.
- [ ] `<queries><package android:name="me.yoganata.ura"/></queries>` present.
- [ ] Only the alias carries `MAIN`/`LAUNCHER`; target activity exported.
- [ ] Presence receiver and daily worker wired to the visibility rule.
- [ ] Works with Ura absent, including first launch.
- [ ] Signed with the release key.
- [ ] Release asset name matches the index pattern.

## 11. Ura obligations

- Declare the permission and hold no other secret.
- Publish `CONTRACT_VERSION` and refuse out-of-range modules instead of binding them.
- Verify index signature, APK hash, and APK certificate before every install (see `spec/index.md`).
- Start a module once after installing or updating it.
- Rescan packages instead of trusting stored state.
- Uninstall only through `PackageInstaller`, with an explicit user action.

## 12. Beyond v1

Data sharing, background control, delta updates, and third-party catalogue entries are not in version 1. Adding any of them needs a new major version and a new index schema.
