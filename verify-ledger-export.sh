#!/bin/sh
# Verifies a ChatMap ledger export without ChatMap: needs only sh, sha256sum (or shasum), cut, and awk.
# Line format: sequence recordedAt origin entity entityId operation previousHash base64Payload entryHash,
# tab-separated; entryHash is the SHA-256 of the line's bytes before its final tab.
# Decode one payload with: cut -f8 <export> | sed -n <line>p | base64 -d
set -eu

if [ $# -ne 1 ]; then
    echo "usage: verify-ledger-export.sh <export-file>" >&2
    exit 2
fi
exportFile=$1
header='# chatmap ledger export v1'
genesis=0000000000000000000000000000000000000000000000000000000000000000
tab=$(printf '\t')
cr=$(printf '\r')

if command -v sha256sum >/dev/null 2>&1; then
    digest() { sha256sum | cut -d' ' -f1; }
elif command -v shasum >/dev/null 2>&1; then
    digest() { shasum -a 256 | cut -d' ' -f1; }
else
    echo "verify-ledger-export.sh: needs sha256sum or shasum" >&2
    exit 2
fi

firstLine=$(head -n 1 "$exportFile")
if [ "$firstLine" != "$header" ]; then
    echo "FAILED: first line is not '$header'"
    exit 1
fi

tail -n +2 "$exportFile" | {
    previous=$genesis
    expected=1
    entries=0
    problems=0
    while IFS= read -r line || [ -n "$line" ]; do
        entries=$((entries + 1))
        case $line in
            *"$cr"*)
                echo "line $((entries + 1)): contains a carriage return; the export was altered in transit"
                problems=$((problems + 1))
                continue
                ;;
        esac
        fields=$(printf '%s\n' "$line" | awk -F '\t' '{ print NF }')
        if [ "$fields" -ne 9 ]; then
            echo "line $((entries + 1)): expected 9 tab-separated fields, found $fields"
            problems=$((problems + 1))
            continue
        fi
        sequence=$(printf '%s\n' "$line" | cut -f1)
        previousHash=$(printf '%s\n' "$line" | cut -f7)
        entryHash=${line##*"$tab"}
        hashInput=${line%"$tab"*}
        case $sequence in
            '' | *[!0-9]*)
                echo "line $((entries + 1)): sequence '$sequence' is not a number"
                problems=$((problems + 1))
                continue
                ;;
        esac
        if [ "$sequence" != "$expected" ]; then
            echo "sequence $sequence: expected sequence $expected"
            problems=$((problems + 1))
        fi
        if [ "$previousHash" != "$previous" ]; then
            echo "sequence $sequence: previous hash does not match the prior entry"
            problems=$((problems + 1))
        fi
        if [ "$(printf '%s' "$hashInput" | digest)" != "$entryHash" ]; then
            echo "sequence $sequence: entry hash does not match its content"
            problems=$((problems + 1))
        fi
        previous=$entryHash
        expected=$((sequence + 1))
    done
    if [ "$problems" -ne 0 ]; then
        echo "FAILED entries=$entries problems=$problems"
        exit 1
    fi
    echo "PASSED entries=$entries head=$previous"
}
