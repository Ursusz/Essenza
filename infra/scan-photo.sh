#!/bin/sh
# Scanează o poză prin tot fluxul (S3 -> Lambda -> callback -> decizia API), fără interfața web.
# Până la POST /scans (Implementare 7), scanarea este creată direct în baza de date.
#
#   docker compose up -d db floci api init
#   infra/scan-photo.sh poza.jpg [poza2.webp ...]
set -eu
cd "$(dirname "$0")/.."
set -a; . ./.env; set +a

psql() { docker compose exec -T db psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tA "$@"; }

for photo in "$@"; do
    scan_id=$(uuidgen | tr 'A-Z' 'a-z')
    echo "=== $(basename "$photo") -> scan $scan_id"
    psql -c "INSERT INTO scan (id, image_key, status) VALUES ('$scan_id', 'uploads/$scan_id', 'PROCESSING')" >/dev/null

    docker run --rm --network essenza-net -v "$(cd "$(dirname "$photo")" && pwd)/$(basename "$photo"):/photo:ro" \
        -e AWS_ACCESS_KEY_ID -e AWS_SECRET_ACCESS_KEY -e AWS_REGION \
        amazon/aws-cli --endpoint-url "$AWS_ENDPOINT_URL" s3 cp /photo "s3://$S3_BUCKET/uploads/$scan_id" >/dev/null

    started=$(date +%s)
    status=PROCESSING
    while [ "$status" = PROCESSING ] && [ $(( $(date +%s) - started )) -lt 120 ]; do
        sleep 0.5
        status=$(psql -c "SELECT status FROM scan WHERE id = '$scan_id'")
    done
    echo "status: $status ($(( $(date +%s) - started )) s)"
    psql -F ' | ' -c "SELECT quality_score, array_to_string(quality_issues, ','), top_score, matched_perfume_id
                      FROM scan WHERE id = '$scan_id'" | sed 's/^/quality score | issues | s1 | matched: /'
    psql -F ' | ' -c "SELECT c.rank, round(c.similarity::numeric, 3), b.name || ' - ' || p.name
                      FROM scan_candidate c JOIN perfume p ON p.id = c.perfume_id JOIN brand b ON b.id = p.brand_id
                      WHERE c.scan_id = '$scan_id' ORDER BY c.rank"
done
