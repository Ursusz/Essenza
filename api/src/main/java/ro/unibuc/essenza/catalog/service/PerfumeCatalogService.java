package ro.unibuc.essenza.catalog.service;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeDetail;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.repository.PerfumeCatalogRepository;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.service.PhotoStorage;

@Service
public class PerfumeCatalogService {

    public static final int MIN_QUERY_LENGTH = 2;
    private static final int MAX_RESULTS = 20;

    private final PerfumeCatalogRepository repository;
    private final PhotoStorage storage;

    public PerfumeCatalogService(PerfumeCatalogRepository repository, PhotoStorage storage) {
        this.repository = repository;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public PerfumeDetail get(long id) {
        return repository.findDetail(id).orElseThrow(() -> new NotFoundException("Parfumul", id));
    }

    @Transactional(readOnly = true)
    public List<PerfumeSummary> search(String query) {
        String q = query == null ? "" : query.trim().replaceAll("\\s+", " ");
        if (q.length() < MIN_QUERY_LENGTH) {
            return List.of();
        }
        return repository.search(q.length() > 100 ? q.substring(0, 100) : q, MAX_RESULTS);
    }

    /** The catalog photo uploaded by the ingest job (catalog/{id}.webp), when there is one. */
    public Optional<PhotoStorage.StoredObject> image(long perfumeId) {
        return repository.catalogImageKey(perfumeId).flatMap(storage::get);
    }
}
