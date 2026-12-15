package ro.unibuc.essenza.scan.service;

import java.util.Optional;

/** Object storage for scan photos; the upload under uploads/ triggers scan-processor through ObjectCreated. */
public interface PhotoStorage {

    record StoredObject(byte[] content, String contentType) {
    }

    void put(String key, byte[] content, String contentType);

    /** Empty when the key doesn't exist (e.g. catalog images not uploaded by the ingest job). */
    Optional<StoredObject> get(String key);

    /** Deleting a key that doesn't exist is not an error. */
    void delete(String key);
}
