package ro.unibuc.essenza.wardrobe.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.wardrobe.dto.WardrobeItemView;
import ro.unibuc.essenza.wardrobe.dto.WardrobePutRequest;
import ro.unibuc.essenza.wardrobe.dto.WardrobeUpdateResponse;
import ro.unibuc.essenza.wardrobe.service.WardrobeService;

@RestController
@RequestMapping("/wardrobe")
public class WardrobeController {

    private final WardrobeService wardrobe;
    private final CurrentUser currentUser;

    public WardrobeController(WardrobeService wardrobe, CurrentUser currentUser) {
        this.wardrobe = wardrobe;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<WardrobeItemView> list() {
        return wardrobe.list(currentUser.requireId());
    }

    @PutMapping("/{perfumeId}")
    public WardrobeUpdateResponse put(@PathVariable long perfumeId, @Valid @RequestBody WardrobePutRequest request) {
        return wardrobe.put(currentUser.requireId(), perfumeId, request.status());
    }

    @DeleteMapping("/{perfumeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long perfumeId) {
        wardrobe.remove(currentUser.requireId(), perfumeId);
    }
}
