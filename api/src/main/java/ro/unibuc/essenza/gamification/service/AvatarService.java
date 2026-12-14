package ro.unibuc.essenza.gamification.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.dto.UserView;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.gamification.dto.AvatarView;
import ro.unibuc.essenza.gamification.dto.AvatarsView;
import ro.unibuc.essenza.gamification.repository.GamificationRepository;
import ro.unibuc.essenza.gamification.repository.GamificationRepository.Avatar;

/**
 * Profile avatars unlocked by level. XP only ever grows, so an avatar once unlocked stays unlocked and the
 * level is checked only when the member picks one.
 */
@Service
public class AvatarService {

    private final GamificationRepository repository;
    private final AuthService auth;

    public AvatarService(GamificationRepository repository, AuthService auth) {
        this.repository = repository;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public AvatarsView avatars(long userId) {
        UserView user = auth.get(userId);
        int level = Levels.level(user.xpTotal());
        return new AvatarsView(level, user.avatar(), repository.avatars().stream()
                .map(a -> new AvatarView(a.code(), a.name(), a.minLevel(), a.minLevel() <= level))
                .toList());
    }

    /** Sets the avatar, or goes back to the initials when {@code code} is null. */
    @Transactional
    public UserView choose(long userId, String code) {
        UserView user = auth.get(userId);
        if (code != null) {
            Avatar avatar = repository.avatar(code).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                    "AVATAR_NOT_FOUND", "Avatarul nu există."));
            if (Levels.level(user.xpTotal()) < avatar.minLevel()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "AVATAR_LOCKED",
                        "Avatarul „" + avatar.name() + "” se deblochează la nivelul " + avatar.minLevel() + ".");
            }
        }
        repository.setAvatar(userId, code);
        return new UserView(user.id(), user.email(), user.displayName(), user.role(), user.xpTotal(), code);
    }
}
