# Signing v1

Two things are signed, by two keys that never sit in a repo.

## Keys

| Key | Signs | Lives |
|---|---|---|
| Release key | Every official APK, Ura included | Offline, outside every repo |
| Index key (Ed25519) | `modules.json` | Offline, outside every repo, used by hand on release |

Keep them separate. Release signing may move to CI later; the index key must not follow.

Generating the index key:

```bash
openssl genpkey -algorithm ed25519 -out ura-contract-index.pem
```

Never commit `*.pem`. `.gitignore` already excludes it.

## Signing the index

```bash
tools/sign-index.sh modules.json modules.json.sig ura-contract-index.pem
```

The script writes a 64-byte detached signature and prints the 32-byte public key as hex. That hex is what Ura embeds in a build that reads contract version 1.

Verifying by hand:

```bash
openssl pkeyutl -verify -pubin -inkey index-pub.pem \
  -rawin -in modules.json -sigfile modules.json.sig
```

The raw public key comes from the last 32 bytes of the DER `SubjectPublicKeyInfo`:

```bash
openssl pkey -pubin -in index-pub.pem -outform DER | tail -c 32 | od -An -tx1 | tr -d ' \n'
```

`tools/sign-index.sh` prints the same value after signing.

## APK certificate digest

```bash
apksigner verify --print-certs app-release.apk
```

Take "Signer #1 certificate SHA-256 digest", lowercase it, and remove colons. That value is `signatureSha256` in the index. Version 1 requires exactly one signer.

## Rotation

- New index key: sign the index again, publish an Ura build that embeds the new public key, and expect older Ura builds to keep rejecting new index edits. Version 1 carries no key history, so the cutover is an Ura release.
- New APK key: every module and Ura must be rebuilt and reinstalled, because the `signature` permission stops matching. Treat it as a major event.
