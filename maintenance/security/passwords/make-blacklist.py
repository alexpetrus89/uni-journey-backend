#!/usr/bin/env python3
"""Builds src/main/resources/password-blacklist.txt from a public list of passwords seen in data breaches.

    npm pack fxa-common-password-list@0.0.4 && tar xzf fxa-common-password-list-0.0.4.tgz
    python3 maintenance/security/passwords/make-blacklist.py \
        package/source_data/10_million_password_list_top_1M.txt > src/main/resources/password-blacklist.txt

The source is the million most frequent passwords of Mark Burnett's ten (public domain). Only those the
length rule would accept are kept: the others are refused anyway. The file holds the first 16 hexadecimal
digits of the SHA-256 of each one in lower case, because the list has e-mail addresses and insults in it,
which have no place in a repository. It is not a secret: no salt is needed.
"""
import hashlib
import sys

MIN, MAX = 12, 64  # password-policy.yml

with open(sys.argv[1], encoding="utf-8") as source:
    passwords = {line.strip().lower() for line in source if MIN <= len(line.strip()) <= MAX}
print("# SHA-256 (first 16 digits) of", len(passwords), "common passwords: maintenance/security/passwords/make-blacklist.py")
for digest in sorted(hashlib.sha256(p.encode()).hexdigest()[:16] for p in passwords):
    print(digest)
