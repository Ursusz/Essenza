package ro.unibuc.essenza.review.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.review.dto.NewReviewRequest;
import ro.unibuc.essenza.review.dto.ReviewCreated;
import ro.unibuc.essenza.review.dto.ReviewView;
import ro.unibuc.essenza.review.dto.VoteView;
import org.springframework.web.bind.annotation.DeleteMapping;
import ro.unibuc.essenza.review.service.ReviewService;

@RestController
public class ReviewController {

    private final ReviewService reviews;
    private final CurrentUser currentUser;

    public ReviewController(ReviewService reviews, CurrentUser currentUser) {
        this.reviews = reviews;
        this.currentUser = currentUser;
    }

    @GetMapping("/perfumes/{perfumeId}/reviews")
    public List<ReviewView> list(@PathVariable long perfumeId, @RequestParam(required = false) Season season) {
        return reviews.list(perfumeId, season, currentUser.id().orElse(null));
    }

    @PostMapping("/reviews/{id}/helpful")
    public VoteView helpful(@PathVariable long id) {
        return reviews.vote(currentUser.requireId(), id, true);
    }

    @DeleteMapping("/reviews/{id}/helpful")
    public VoteView notHelpful(@PathVariable long id) {
        return reviews.vote(currentUser.requireId(), id, false);
    }

    /** Multipart: the review as a JSON part "review" and an optional real photo "photo". */
    @PostMapping(path = "/perfumes/{perfumeId}/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReviewCreated> create(@PathVariable long perfumeId,
                                                @Valid @RequestPart("review") NewReviewRequest review,
                                                @RequestPart(name = "photo", required = false) MultipartFile photo) {
        ReviewCreated created = reviews.create(currentUser.requireId(), perfumeId, review, read(photo));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/reviews/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable long id) {
        return reviews.photo(id)
                .map(p -> ResponseEntity.ok()
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                        .contentType(MediaType.parseMediaType(p.contentType()))
                        .body(p.content()))
                .orElseThrow(() -> new NotFoundException("Poza recenziei", id));
    }

    private static byte[] read(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            return null;
        }
        try {
            return photo.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNREADABLE_PHOTO", "Poza nu poate fi citită.");
        }
    }
}
