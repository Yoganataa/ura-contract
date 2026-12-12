# ura-contract

The only shared artifact between **Ura** (the private host app) and the **module apps** (public, one repo each).

It holds no code that runs on its own: no Gradle module, no binaries, no server. It holds the AIDL interface, the metadata schema, the index schema, and the rules both sides follow. Ura and every module copy from a tag of this repo, so a contract change is a reviewable diff instead of a conversation.

Status: **v1.** Contract version 1 is written down, compiled, and used by Ura's plumbing. No module implements it yet, and Ura has no Module Manager UI.

## Who depends on this

| Side | Repo | Uses |
|---|---|---|
| `ura` | private | Binds module services, pushes theme and language, verifies and installs releases, hides nothing by itself |
| `ritsu`, `den`, `fuda`, `koma`, `miru`, `oto` | public, one each | Implements the service, reads theme and language, keeps its own launcher alias in step |

## Layout

```
aidl/me/yoganata/ura/contract/IModule.aidl   copy into app/src/main/aidl/
schema/ura_module.xsd                        res/xml metadata, validated
schema/ura_module.example.xml                start here
schema/modules.schema.json                   index schema
schema/modules.example.json                  one index entry
spec/contract.md                             discovery, binding, versioning, visibility
spec/index.md                                modules.json, verification order
spec/signing.md                              release key, index signature, APK digest
samples/manifest-fragment.xml                manifest entries
samples/ModuleService.kt                     service skeleton
samples/ModuleVisibility.kt                  launcher alias rules
tools/sign-index.sh                          detached Ed25519 signature
```

## Module app quick start

1. Read `spec/contract.md` once. It is short and normative.
2. Copy `aidl/me/yoganata/ura/contract/IModule.aidl` into `app/src/main/aidl/me/yoganata/ura/contract/`. Do not edit it. Set `buildFeatures { aidl = true }` in Gradle; AGP does not compile AIDL by default.
3. Add the manifest entries from `samples/manifest-fragment.xml`: `<queries>`, the module metadata, the exported service, the launcher alias, and the presence receiver.
4. Create `res/xml/ura_module.xml` from `schema/ura_module.example.xml` and point `service`, `launchActivity`, and `launcherAlias` at your own classes.
5. Implement `ModuleService` (`samples/ModuleService.kt`): `setTheme` and `setLanguage` store the values and apply them on the next frame.
6. Implement visibility (`samples/ModuleVisibility.kt`): only the alias carries `MAIN`/`LAUNCHER`, and the module enables or disables it itself. Recompute on start, boot, Ura package add or remove, and a daily worker.
7. Keep the app fully usable with no Ura installed. Theme and language fall back to local settings.
8. Sign with the shared release key. A build signed with any other key still runs, it just never integrates.
9. Name the release asset so it matches the index `assetPattern`.
10. Do not add yourself to `modules.json` in this repo. The owner publishes the index entry with a signed index.

## Local integration test

The `signature` permission is checked on the caller, so Ura always holds it. A debug build of Ura binds a module build signed with any key, as long as Ura is installed and the module declares the service correctly. Development does not need the release key.

What does need the release key is the catalogue: Ura installs only APKs whose certificate matches `signatureSha256` in the index.

## Testing before the Module Manager exists

Record Ura as the installer, which is what makes a module managed:

```bash
adb shell pm install -i me.yoganata.ura -r ritsu-debug.apk
```

Open Ura while the module is installed. Ura binds every managed module whose range includes contract version 1 and pushes theme and language; the module hides its launcher alias on its next start.

A build installed by plain `adb install` stays standalone and is never bound, which is the normal state for a module from outside the catalogue.

## What the contract does not cover

- Sharing data between apps. Each app owns its storage.
- Controlling another app's process or lifecycle.
- Self-update inside a module. Ura installs and updates, after a user confirmation.
- Third-party modules in the catalogue. They can be installed by hand and run standalone.

## License

Not decided yet. Until a license file exists, treat this as the owner's personal contract: read and implement it, do not redistribute it as your own.
