IP=<YOUR_IP>
cd /c/Essenza/infra/certs
MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -days 365 -keyout essenza-key.pem -out essenza.pem -subj "/CN=ESSENZA dev" -addext "subjectAltName=IP:$IP,DNS:localhost,IP:127.0.0.1" -addext "extendedKeyUsage=serverAuth" -addext "basicConstraints=CA:FALSE"