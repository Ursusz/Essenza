# Setul de date al catalogului

CSV-urile sunt în git. Pozele (`images/`, aproximativ 13 GB) nu se urcă în git: sunt ale
Fragrantica, iar repo-ul este public. Fiecare le descarcă local (aproximativ 3,5 ore):

```
python3 ingest/ingest/dataset.py images
python3 ingest/ingest/dataset.py build
```

`python3 ingest/ingest/dataset.py all` refă tot setul, inclusiv descărcarea de pe Kaggle.
Descărcarea pozelor se poate întrerupe și relua: pozele existente sunt sărite.

## Structura

```
dataset/
├── kaggle/
│   ├── fra_cleaned.csv     24.063 parfumuri cu piramida completă (cp1252, separator ;)
│   └── fra_perfumes.csv    70.103 parfumuri, date brute, cu descriere (UTF-8)
├── images/{id}.png         poza parfumului, PNG cu fundal transparent
├── images_missing.txt      ID-urile pentru care serverul a răspuns 404
└── perfumes.csv            tabelul care leagă fiecare parfum de poza lui
```

`{id}` este ID-ul Fragrantica din URL-ul parfumului
(`.../perfume/Chanel/Coco-Mademoiselle-611.html` → `611`).

## perfumes.csv

UTF-8, separator virgulă, un rând pe parfum (cele 24.063 din `fra_cleaned.csv`).

| Coloană | Conținut |
|---|---|
| `fragrantica_id` | ID-ul Fragrantica; cheia de legătură cu poza |
| `name`, `brand` | numele și brandul, cu scrierea originală (din `fra_perfumes.csv`) |
| `country` | țara brandului |
| `gender` | `women`, `men` sau `unisex` |
| `year` | anul lansării (gol dacă nu se știe) |
| `rating_value`, `rating_count` | nota Fragrantica (1–5) și numărul de voturi |
| `top_notes`, `middle_notes`, `base_notes` | notele pe straturi, separate prin virgulă |
| `accords` | până la 5 acorduri principale, în ordinea importanței |
| `perfumers` | parfumierii, separați prin `;` (gol dacă nu se știu) |
| `description` | descrierea de pe Fragrantica (text brut, uneori fără spații) |
| `url` | pagina parfumului pe Fragrantica |
| `image_file` | `images/{id}.png`, sau gol dacă poza lipsește |

## Surse și licență

- **Date:** [Fragrantica.com Fragrance Dataset](https://www.kaggle.com/datasets/olgagmiufana1/fragrantica-com-fragrance-dataset),
  Olga G. (Kaggle), versiunea 3, licență **CC BY-NC-SA 4.0**: doar uz necomercial, cu
  atribuire; datele derivate se distribuie sub aceeași licență. Datele provin de pe
  Fragrantica.com (septembrie 2024).
- **Imagini:** `https://fimgs.net/mdimg/perfume/o.{id}.png` (CDN-ul Fragrantica). Drepturile
  aparțin Fragrantica și producătorilor: se folosesc doar local, în proiect, și nu se publică.
  `robots.txt` al Fragrantica declară `ai-train=no`; antrenarea sau rafinarea unui model pe
  aceste imagini se decide cu coordonatorul proiectului.
