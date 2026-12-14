package ro.unibuc.essenza.auth.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.unibuc.essenza.auth.domain.AppUser;
import ro.unibuc.essenza.auth.domain.Role;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    // Matches the case-insensitive unique index app_user_email_uq.
    @Query("select u from AppUser u where lower(u.email) = lower(:email)")
    Optional<AppUser> findByEmail(@Param("email") String email);

    @Query("select u.id from AppUser u where u.role = :role order by u.id")
    List<Long> findIdsByRole(@Param("role") Role role);
}
