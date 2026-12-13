package ro.unibuc.essenza.catalog.controller;

import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.catalog.dto.PerfumeDetail;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeCatalogService;
import ro.unibuc.essenza.common.exception.NotFoundException;

@RestController
@RequestMapping("/perfumes")
public class PerfumeController {

    private final PerfumeCatalogService catalog;

    public PerfumeController(PerfumeCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<PerfumeSummary> search(@RequestParam(defaultValue = "") String query) {
        return catalog.search(query);
    }

    @GetMapping("/{id}")
    public PerfumeDetail get(@PathVariable long id) {
        return catalog.get(id);
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        return catalog.image(id)
                .map(image -> ResponseEntity.ok()
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                        .contentType(MediaType.parseMediaType(image.contentType()))
                        .body(image.content()))
                .orElseThrow(() -> new NotFoundException("Imaginea parfumului", id));
    }
}
