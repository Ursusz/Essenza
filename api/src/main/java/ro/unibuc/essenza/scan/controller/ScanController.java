package ro.unibuc.essenza.scan.controller;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.scan.dto.ScanCreatedResponse;
import ro.unibuc.essenza.scan.dto.ScanView;
import ro.unibuc.essenza.scan.service.ScanQueryService;
import ro.unibuc.essenza.scan.service.ScanUploadService;

@RestController
@RequestMapping("/scans")
public class ScanController {

    private final ScanUploadService uploadService;
    private final ScanQueryService queryService;

    public ScanController(ScanUploadService uploadService, ScanQueryService queryService) {
        this.uploadService = uploadService;
        this.queryService = queryService;
    }

    /** Multipart field "photo"; 201 with a DRAFT: nothing is analysed until POST /scans/{id}/submit. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ScanCreatedResponse> create(@RequestPart("photo") MultipartFile photo) {
        ScanCreatedResponse created = uploadService.createDraft(read(photo));
        return ResponseEntity.created(URI.create(ApiPaths.PUBLIC_V1 + "/scans/" + created.scanId()))
                .body(created);
    }

    /** The user confirmed the photo: 202 right away, the analysis runs in scan-processor. */
    @PostMapping("/{id}/submit")
    public ResponseEntity<ScanCreatedResponse> submit(@PathVariable UUID id) {
        return ResponseEntity.accepted().body(uploadService.submit(id));
    }

    /** "Refă poza": only a DRAFT can be deleted. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(@PathVariable UUID id) {
        uploadService.discard(id);
    }

    @GetMapping("/{id}")
    public ScanView get(@PathVariable UUID id) {
        return queryService.get(id);
    }

    private static byte[] read(MultipartFile photo) {
        try {
            return photo.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNREADABLE_PHOTO", "Poza nu poate fi citită.");
        }
    }
}
