#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 3 ]; then
    echo "usage: $0 <modules.json> <modules.json.sig> <ed25519-private-key.pem>" >&2
    exit 2
fi

index=$1
signature=$2
key=$3

openssl pkeyutl -sign -inkey "$key" -rawin -in "$index" -out "$signature"

size=$(wc -c < "$signature")
if [ "$size" -ne 64 ]; then
    echo "signature is $size bytes, expected 64" >&2
    exit 1
fi

echo "signed $index -> $signature"
echo "public key (hex, embed in Ura):"
openssl pkey -in "$key" -pubout -outform DER | tail -c 32 | od -An -tx1 | tr -d ' \n'
echo
