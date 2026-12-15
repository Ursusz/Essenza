package ro.unibuc.essenza.social.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.social.dto.Activity;
import ro.unibuc.essenza.social.dto.MemberCard;
import ro.unibuc.essenza.social.dto.MemberProfile;
import ro.unibuc.essenza.social.service.SocialService;

@RestController
public class SocialController {

    private final SocialService social;
    private final CurrentUser currentUser;

    public SocialController(SocialService social, CurrentUser currentUser) {
        this.social = social;
        this.currentUser = currentUser;
    }

    @GetMapping("/users")
    public List<MemberCard> search(@RequestParam(defaultValue = "") String query) {
        return social.search(currentUser.requireId(), query);
    }

    @GetMapping("/users/{id}")
    public MemberProfile profile(@PathVariable long id) {
        return social.profile(currentUser.requireId(), id);
    }

    @PostMapping("/users/{id}/follow")
    public ResponseEntity<Void> follow(@PathVariable long id) {
        social.follow(currentUser.requireId(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/users/{id}/follow")
    public ResponseEntity<Void> unfollow(@PathVariable long id) {
        social.unfollow(currentUser.requireId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/following")
    public List<MemberCard> following() {
        return social.following(currentUser.requireId());
    }

    @GetMapping("/me/feed")
    public List<Activity> feed() {
        return social.feed(currentUser.requireId());
    }
}
