package ro.unibuc.essenza.scan.service;

import org.springframework.stereotype.Component;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@Component
public class S3PhotoStorage implements PhotoStorage {

    private final S3Client s3;
    private final String bucket;

    public S3PhotoStorage(S3Client s3, EssenzaProperties properties) {
        this.s3 = s3;
        this.bucket = properties.aws().bucket();
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType).contentLength((long) content.length),
                RequestBody.fromBytes(content));
    }
}
