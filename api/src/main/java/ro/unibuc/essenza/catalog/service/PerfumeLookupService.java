package ro.unibuc.essenza.catalog.service;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.repository.PerfumeSummaryRepository;

/** Perfume cards for other modules, so they don't read the catalog tables themselves (design report, 7.3). */
@Service
public class PerfumeLookupService {

    private final PerfumeSummaryRepository repository;

    public PerfumeLookupService(PerfumeSummaryRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Map<Long, PerfumeSummary> summaries(Collection<Long> perfumeIds) {
        return repository.findByIds(perfumeIds).stream()
                .collect(Collectors.toMap(PerfumeSummary::id, Function.identity()));
    }
}
