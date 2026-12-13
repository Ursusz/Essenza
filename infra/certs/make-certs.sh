#!/bin/sh
# Generates the HTTPS certificate of the PoC with mkcert (design report, 9.1).
# The camera (getUserMedia) only works over HTTPS, so the phone must trust this certificate:
# install the mkcert root CA on the demo phone (file rootCA.pem from `mkcert -CAROOT`).
#
# Usage: infra/certs/make-certs.sh [LAN-IP]   (the IP is detected when omitted)
set -e
cd "$(dirname "$0")"

if ! command -v mkcert >/dev/null 2>&1; then
    echo "mkcert lipseste: https://github.com/FiloSottile/mkcert#installation" >&2
    exit 1
fi

IP="$1"
if [ -z "$IP" ]; then
    IP=$(ip route get 1.1.1.1 2>/dev/null | awk '{for (i = 1; i < NF; i++) if ($i == "src") print $(i + 1)}')
fi
if [ -z "$IP" ]; then
    echo "Nu am putut detecta IP-ul din reteaua locala; da-l ca argument." >&2
    exit 1
fi

mkcert -install
mkcert -cert-file essenza.pem -key-file essenza-key.pem "$IP" localhost 127.0.0.1 ::1

echo
echo "Certificat creat pentru $IP. Aplicatia: https://$IP:8443"
echo "Pe telefon instaleaza ca certificat de incredere: $(mkcert -CAROOT)/rootCA.pem"
echo "Pastreaza IP-ul fix (rezervare DHCP), altfel certificatul trebuie regenerat."
