# Setul de date al catalogului

Datele nu sunt în git (pozele sunt ale Fragrantica, iar repo-ul este public). Se iau de pe
Google Drive-ul echipei: se dezarhivează în acest folder, astfel încât să existe
`dataset/perfumes.csv` și `dataset/images/`.

Alternativ, setul se poate reface de la zero (aproximativ 3,5 ore, din cauza pozelor):

```
python3 ingest/ingest/dataset.py all
```

Descărcarea pozelor se poate întrerupe și relua: pozele existente sunt sărite.

## Structura

```
dataset/
├── perfumes.csv            tabelul care leagă fiecare parfum de poza lui
└── images/{id}.png         poza parfumului, PNG cu fundal transparent (24.062 de poze)
```

La refacerea setului cu scriptul mai apar `kaggle/` (CSV-urile originale de pe Kaggle),
`images_missing.txt` (ID-urile pentru care serverul a răspuns 404) și log-ul descărcării.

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
