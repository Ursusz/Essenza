# Lista de verificare pentru demonstratie

Pregatirea mediului inainte de prezentare (PoC local, Raport de proiectare, sectiunile 8.1 si 9.1).

## Cu o zi inainte

- [ ] `git pull` pe ramura de demonstratie; `docker compose build` fara erori.
- [ ] `docker compose --profile build build scan-processor` (imaginea functiei Lambda).
- [ ] `.env` complet (pornind de la `.env.example`), `INTERNAL_API_SECRET` setat, `SCAN_WARMUP_ENABLED=true`.
- [ ] Catalogul este incarcat: `docker compose --profile tools run --rm ingest` (cu `--upload-images`
      ca fisele si listele sa aiba pozele parfumurilor).
- [ ] In `.env`: `ADMIN_EMAILS=<e-mailul contului de admin>` si, pentru date de comunitate,
      `DEMO_SEED=true` (o singura data creeaza 8 membri `demo-<nume>@essenza.local`, parola `essenza-demo`,
      cu recenzii, garderobe, influenceri si 2 articole).
- [ ] Modelul este in volumul `model-cache` (prima rulare il descarca; fara internet la prezentare nu se mai poate).
- [ ] 3–4 flacoane de test la indemana: unul recunoscut sigur, unul cu candidati, unul care nu e in catalog.

## Retea si certificat

- [ ] Laptopul si telefonul sunt in aceeasi retea (de preferat hotspot-ul propriu, nu reteaua facultatii).
- [ ] IP-ul laptopului: `ip route get 1.1.1.1`; daca s-a schimbat, `infra/certs/make-certs.sh <IP>` si
      `docker compose restart web`.
- [ ] Pe telefon este instalat si marcat ca de incredere `rootCA.pem` (din `mkcert -CAROOT`).
- [ ] `https://<IP>:8443` se deschide pe telefon fara avertisment de certificat.

## Cu 15 minute inainte

- [ ] `docker compose up -d`; `docker compose ps` arata `web`, `api`, `db`, `floci` pornite.
- [ ] Logul API-ului contine `Warm-up of scan-processor sent`:
      `docker compose logs api | grep -i warm-up`. Daca apare `Warm-up ... failed`,
      `docker compose restart api` dupa ce `init` s-a terminat.
- [ ] O scanare de proba cu flaconul sigur: rezultatul vine in cateva secunde (functia este calda).
- [ ] Camera porneste pe telefon (permisiunea a fost acordata pentru `https://<IP>:8443`).
- [ ] Contul de demonstratie se poate autentifica; garderoba are cateva parfume.
- [ ] Luminozitatea ecranului la maxim, notificarile oprite, telefonul incarcat.

## Scenariul de prezentare

1. Acasa (S02) → Scaneaza (S03) → fotografie flacon → pagina parfumului (S05) → „Da, este acesta”.
2. Flacon ambiguu → lista de candidati (S04b) → alegere.
3. Fotografie neclara / intunecata → ecranul de calitate slaba (S04a) → reincercare.
4. Flacon necunoscut → „Nu l-am recunoscut” (S04c) → cautare manuala (S13).
5. Recenzii (S06) cu influencerii primii si filtrul pe sezon → scrie o recenzie (S07).
6. Adauga in garderoba din S05 → Garderoba (S10), taburile Detinute / Dorite / Testate.
7. Profil (S11): nivel, XP, insigne → Misiuni (S17) → Clasament (S12), comutatorul Saptamana / Luna / Total.
8. Articole (S14) → un articol (S15); cu un cont de influencer, „Scrie articol” (S16).
9. Parfum negasit (S04c) → „Propune adaugarea parfumului” → cont de admin: Profil → Administrare →
   Cereri de parfumuri → Aproba; parfumul apare apoi la cautare.
10. Moderare: un membru raporteaza o recenzie (S06) → admin: Administrare → Moderare → Ascunde.

## Daca ceva nu merge

- Scanarea ramane in procesare: dupa 30 s devine eroare; `docker compose logs floci` si
  `docker compose restart api` (reface si incalzirea functiei).
- Camera nu porneste: se foloseste butonul de galerie cu fotografii pregatite dinainte.
- Fara retea comuna: telefonul ca hotspot, laptopul conectat la el, se refac certificatul si IP-ul.
