# Index v1

`modules.json` is the catalogue Ura reads. It lives at the root of this repo and is served raw from `main` together with a detached signature.

## Files

| File | Content |
|---|---|
| `modules.json` | UTF-8 JSON, this schema |
| `modules.json.sig` | 64 raw bytes, Ed25519 over the exact `modules.json` bytes |
| `schema/modules.schema.json` | JSON Schema for `modules.json` |

URLs:

```
https://raw.githubusercontent.com/Yoganataa/ura-contract/main/modules.json
https://raw.githubusercontent.com/Yoganataa/ura-contract/main/modules.json.sig
```

The signature is what makes `main` safe to serve. A modified file without a matching signature is rejected.

## Envelope

```json
{ "schemaVersion": 1, "modules": [] }
```

## Entry

| Field | Type | Meaning |
|---|---|---|
| `package` | string | `applicationId`, matches the APK |
| `name` | string | Display name in the Module Manager |
| `repo` | string | `owner/name` on GitHub |
| `assetPattern` | string | Release asset name. `{version}` is replaced by `version`; without a placeholder the name is literal |
| `version` | string | `MAJOR.MINOR.PATCH`, must equal the latest release tag without a leading `v` |
| `apkSha256` | string | Lowercase hex SHA-256 of the APK file |
| `signatureSha256` | string | Lowercase hex SHA-256 of the DER signing certificate |
| `minContract` | integer | Lowest contract version the APK implements |
| `maxContract` | integer | Highest contract version the APK implements |

The index lists official modules only. A build that is not listed can be installed by hand and runs standalone. Ura neither shows nor adopts it.

## Verification order

Ura does this before an install, in this order, and stops at the first failure:

1. Fetch `modules.json` and `modules.json.sig`.
2. Verify the Ed25519 signature with the public key embedded in Ura.
3. Validate the JSON against `schema/modules.schema.json` and require `schemaVersion == 1`.
4. Drop entries whose `minContract..maxContract` range excludes Ura's `CONTRACT_VERSION`. They render as incompatible, never as installable.
5. `GET https://api.github.com/repos/{repo}/releases/latest`.
6. Require the tag to be `v{version}` or `{version}`.
7. Require exactly one asset named by `assetPattern`.
8. Download the asset and require `sha256(file) == apkSha256`.
9. Require exactly one signer and `sha256(certificate DER) == signatureSha256`.
10. Hand the file to `PackageInstaller` with a user confirmation.

An APK whose package, certificate, or contract range disagrees with the index entry is rejected. The `minContract` and `maxContract` in the index must equal the values in the APK metadata. The index is display data plus pins; the APK is the code.

## Failure behaviour

- No signature and no verified cache: the catalogue shows an error state and installs nothing.
- A verified index is cached. A later fetch failure shows the cached catalogue with a stale marker.
- A `schemaVersion` newer than Ura supports shows "update Ura", not a broken list.
- No silent installs and no background fetch. Ura fetches when the Module Manager opens.

## Releasing a module

A module author never edits this repo.

1. Tag `vMAJOR.MINOR.PATCH` and name the asset to match `assetPattern`.
2. Sign the APK with the release key. Without that key, hand the build to the owner for signing. Development and standalone testing do not need it.
3. Report back `package`, `name`, `repo`, `assetPattern`, `version`, `apkSha256`, `signatureSha256`, `minContract`, `maxContract`.
4. The owner adds the entry and re-signs the index.

## Publishing

The owner signs with the index key (see `spec/signing.md`), commits both files, and pushes. `modules.json` is only edited for a module that already has a release asset, and every edit is a new signature.
