# Essenza

Aplicatie web (PWA) pentru parfumuri: scanare vizuala, fisa parfumului cu scorul comunitatii,
ghid anti-contrafacere, garderoba si gamification. Echipa 5, IP 2026.

# Architecture
[![Architecture diagram of ursusz/essenza](https://gitdiagram.com/ursusz/essenza/diagram.png)](https://gitdiagram.com/ursusz/essenza?utm_source=readme&utm_medium=picture)

## Structura

```
essenza/
├── api/              Spring Boot (Java 21) — monolit modular
│   └── src/main/java/ro/unibuc/essenza/
│       ├── catalog/        brand, parfum, note, cautare
│       ├── scan/           scanari, callback-ul intern, decizia de recunoastere
│       ├── review/         recenzii si scoruri agregate
│       ├── article/        articolele influencerilor
│       ├── wardrobe/       garderoba personala
│       ├── authenticity/   liste de verificare, verificari, rapoarte
│       ├── gamification/   XP, niveluri, insigne, clasamente, misiuni, influenceri
│       ├── auth/           conturi, JWT, securitate
│       └── common/         configurare, erori, utilitare
│       (fiecare modul: controller / service / repository / domain / dto)
│   └── src/main/resources/db/migration/   migrari Flyway
├── web/              React + TypeScript (Vite), PWA; nginx (HTTPS 8443) in container
├── ml/               codul comun scan-processor + ingest: calitate, detectarea sticlei, embedding
├── scan-processor/   functia Lambda (Python, PyTorch, OpenCV): calitate + embedding
├── ingest/           job de ingestie a catalogului (Python)
├── dataset/          datele catalogului si pozele (pe Google Drive-ul echipei, nu in git)
├── infra/
│   ├── init/         init-aws.sh: bucket S3, functia Lambda, notificarea S3 (Floci)
│   ├── scan-photo.sh scanarea unei poze prin tot fluxul, fara interfata web
│   └── certs/        certificatele mkcert (ignorate de git)
├── docs/             rapoartele de analiza si proiectare
└── docker-compose.yml
```

## Pornire (PoC local)

1. `cp .env.example .env` si completeaza valorile.
2. Certificat HTTPS (necesar pentru camera pe telefon): `infra/certs/make-certs.sh [<IP-laptop>]`;
   pe telefon se instaleaza ca certificat de incredere `rootCA.pem` din `mkcert -CAROOT`.
3. `docker compose --profile build build scan-processor`
4. `docker compose up -d`
5. Ingestie catalog (la cerere): `docker compose --profile tools run --rm ingest`
   (embedding-urile se iau din `dataset/embeddings/`, vezi mai jos; pornește întâi `api`, care creează tabelele)

Aplicatia: `https://<IP>:8443`.

### Pe scurt

**Prima data (dupa clonare):**

```bash
cp .env.example .env                                   # apoi completeaza valorile
# certificatul HTTPS (vezi mai jos)
docker compose --profile build build scan-processor
docker compose up -d --build
docker compose --profile tools run --rm ingest         # dupa ce api a pornit (creeaza tabelele)
```

**Pornirile urmatoare:**

```bash
docker compose up -d                                   # oprire: docker compose down
```

Dupa `git pull` cu modificari de cod: `docker compose up -d --build`
(si `docker compose --profile build build scan-processor` daca s-a schimbat `ml/` sau `scan-processor/`).

**Certificatul HTTPS** (o singura data, sau cand se schimba IP-ul laptopului), din Git Bash:

```bash
IP=<IP-laptop>
cd infra/certs
MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -days 365 \
  -keyout essenza-key.pem -out essenza.pem -subj "/CN=ESSENZA dev" \
  -addext "subjectAltName=IP:$IP,DNS:localhost,IP:127.0.0.1" \
  -addext "extendedKeyUsage=serverAuth" -addext "basicConstraints=CA:FALSE"
cd ../.. && docker compose restart web
```

Alternativ, cu mkcert: `infra/certs/make-certs.sh <IP-laptop>`.

### Frontend (web)

Sunt doua variante; amandoua au nevoie ca `api` sa ruleze (`docker compose up -d db floci api init`).

**A. Containerul `web` (ca la demo):** porneste cu `docker compose up -d` si serveste build-ul de productie
prin nginx, pe `https://<IP-laptop>:8443`. Are nevoie de certificatul din `infra/certs/` (vezi mai sus).
Dupa modificari in `web/`: `docker compose up -d --build web`.

**B. Serverul de dezvoltare (pentru lucru pe frontend):** modificarile apar imediat, fara build.

```bash
cd web
npm install          # prima data si cand se schimba package.json
npm run dev          # https://localhost:5173 si https://<IP-laptop>:5173 de pe telefon
```

- Daca exista certificatul in `infra/certs/`, serverul porneste pe HTTPS (camera merge si de pe telefon);
  fara certificat porneste pe HTTP si camera merge doar prin butonul „Galerie”.
- Cererile `/api` sunt trimise catre `localhost:8080` (portul API-ului din Docker).
- Node 20+; daca `npm` nu este gasit in PowerShell si folosesti fnm: `fnm env --use-on-cd | Out-String | Invoke-Expression`.
- Teste: `npm test`; verificarea tipurilor si build-ul: `npm run build`.

## Dezvoltare locala

- API: `cd api && mvn spring-boot:run`
- Web: `cd web && npm install && npm run dev` (HTTPS pe retea daca exista certificatul din `infra/certs`)
- Python: `pip install -r requirements.txt -r requirements-dev.txt && pytest`

## Recunoașterea parfumului

Poza → detectarea sticlei (OWL-ViT, „a photo of a perfume bottle”) → crop pe sticlă, pătrat cu
fundal alb → embedding SigLIP2 ViT-L/16, 384 px (1024 de valori; doar partea de imagine, din timm) →
similaritate cosinus cu imaginile catalogului (pgvector, în API). Pozele din catalog trec prin
același cod (`ml/essenza_ml`): crop după transparență, fundal alb.

```
python3.12 -m venv .venv && .venv/bin/pip install torch torchvision -e ml pytest
.venv/bin/python -m essenza_ml embed-catalog --half      # dataset/embeddings/siglip2-l16-384-v1.npz (~16 min pe Apple MPS)
.venv/bin/python -m essenza_ml search poza.jpg           # ce ar răspunde scanarea, fără Docker
.venv/bin/python -m essenza_ml calibrate etichete.csv    # top-1/top-3 și pragurile propuse pe un set de test
infra/scan-photo.sh poza.jpg                             # tot fluxul prin Docker (S3, Lambda, API)
```

`MODEL_VERSION` (`.env`) trebuie schimbat la orice schimbare de model sau de preprocesare;
embedding-urile vechi rămân în bază, iar căutarea le compară doar pe cele cu aceeași versiune.
