# Changelog

## 1.0.0 - unreleased

First version, written 2026-12-13. Contract version 1.

- `IModule` with `setTheme` and `setLanguage`, constants `THEME_LIGHT` and `THEME_DARK`.
- Metadata `res/xml/ura_module.xml` with `contractVersionMin`, `contractVersionMax`, `service`, `launchActivity`, `launcherAlias`.
- `modules.json` v1 with a detached Ed25519 signature.
- Visibility rules for the launcher alias, including the force-stop recovery path.
