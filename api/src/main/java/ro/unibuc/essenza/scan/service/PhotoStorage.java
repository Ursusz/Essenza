package ro.unibuc.essenza.scan.service;

/** Object storage for scan photos; the upload under uploads/ triggers scan-processor through ObjectCreated. */
public interface PhotoStorage {

    void put(String key, byte[] content, String contentType);
}
