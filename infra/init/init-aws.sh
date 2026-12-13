#!/bin/sh
# Run at startup, against Floci (secțiunea 9.1). Safe to run again: existing resources are updated.
#   1. bucket S3
#   2. funcția Lambda scan-processor (imaginea de container essenza/scan-processor:latest)
#   3. notificarea S3: ObjectCreated pe uploads/ -> scan-processor
#   4. apelul de încălzire (secțiunea 8.1)
set -eu
export AWS_PAGER=""

FUNCTION=scan-processor
IMAGE=essenza/scan-processor:latest
API_URL="${API_URL:-http://api:8080}"
aws_local() { aws --endpoint-url "$AWS_ENDPOINT_URL" "$@"; }

echo "init-aws: waiting for Floci at $AWS_ENDPOINT_URL"
until aws_local s3api list-buckets >/dev/null 2>&1; do sleep 1; done

if ! aws_local s3api head-bucket --bucket "$S3_BUCKET" >/dev/null 2>&1; then
    aws_local s3api create-bucket --bucket "$S3_BUCKET" \
        --create-bucket-configuration LocationConstraint="$AWS_REGION" >/dev/null
fi
echo "init-aws: bucket $S3_BUCKET ready"

# Timeout 60 s: the first scan after a cold start also loads the models. Memory: PyTorch + two models.
ENVIRONMENT="Variables={API_URL=$API_URL,INTERNAL_API_SECRET=$INTERNAL_API_SECRET,MODEL_VERSION=$MODEL_VERSION}"
if aws_local lambda get-function --function-name "$FUNCTION" >/dev/null 2>&1; then
    aws_local lambda update-function-code --function-name "$FUNCTION" --image-uri "$IMAGE" >/dev/null
    sleep 2
    aws_local lambda update-function-configuration --function-name "$FUNCTION" \
        --timeout 60 --memory-size 4096 --environment "$ENVIRONMENT" >/dev/null
else
    aws_local lambda create-function --function-name "$FUNCTION" \
        --package-type Image --code ImageUri="$IMAGE" \
        --role arn:aws:iam::000000000000:role/scan-processor \
        --timeout 60 --memory-size 4096 --environment "$ENVIRONMENT" >/dev/null
fi
FUNCTION_ARN=$(aws_local lambda get-function --function-name "$FUNCTION" \
    --query 'Configuration.FunctionArn' --output text)
echo "init-aws: function $FUNCTION_ARN ready"

aws_local lambda add-permission --function-name "$FUNCTION" --statement-id s3-uploads \
    --action lambda:InvokeFunction --principal s3.amazonaws.com \
    --source-arn "arn:aws:s3:::$S3_BUCKET" >/dev/null 2>&1 || true

# Only uploads/: the catalog images (catalog/) must not start a scan.
aws_local s3api put-bucket-notification-configuration --bucket "$S3_BUCKET" \
    --notification-configuration "{
      \"LambdaFunctionConfigurations\": [{
        \"Id\": \"scan-uploads\",
        \"LambdaFunctionArn\": \"$FUNCTION_ARN\",
        \"Events\": [\"s3:ObjectCreated:*\"],
        \"Filter\": {\"Key\": {\"FilterRules\": [{\"Name\": \"prefix\", \"Value\": \"uploads/\"}]}}
      }]
    }"
echo "init-aws: S3 notification uploads/ -> $FUNCTION ready"

aws_local lambda invoke --function-name "$FUNCTION" --invocation-type Event \
    --cli-binary-format raw-in-base64-out --payload '{"warmup": true}' /tmp/warmup.json >/dev/null
echo "init-aws: done (warm-up sent)"
