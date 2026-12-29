#!/bin/sh
# One-day CA and the certificates of the throwaway stack: two servers (edge, backend) and the backend's
# identity towards Kafka, which profile tls loads although this stack's Kafka has no TLS. Readable by
# every container of the stack, whatever user it runs as: they protect nothing and die with it.
set -eu
cd /tls
new_key="-newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc"
# shellcheck disable=SC2086
openssl req -x509 $new_key -days 1 -subj "/CN=DAST throwaway CA" \
    -addext "basicConstraints=critical,CA:TRUE,pathlen:0" -addext "keyUsage=critical,keyCertSign" \
    -keyout /tmp/ca.key -out ca.crt
for name in edge backend kafka-backend; do
    usage=serverAuth
    [ "$name" = kafka-backend ] && usage=clientAuth
    # shellcheck disable=SC2086
    openssl req -new $new_key -subj "/CN=$name" -keyout "$name.key" -out "/tmp/$name.csr"
    printf 'subjectAltName=DNS:%s,DNS:localhost\nextendedKeyUsage=%s\n' "$name" "$usage" > /tmp/ext
    openssl x509 -req -in "/tmp/$name.csr" -CA ca.crt -CAkey /tmp/ca.key -CAcreateserial \
        -CAserial /tmp/ca.srl -days 1 -sha256 -extfile /tmp/ext -out "$name.crt"
done
chmod a+r /tls/*
