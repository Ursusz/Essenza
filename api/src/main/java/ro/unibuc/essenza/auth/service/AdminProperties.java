package ro.unibuc.essenza.auth.service;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** essenza.admin.emails: accounts registered with one of these e-mails get the ADMIN role. */
@ConfigurationProperties(prefix = "essenza.admin")
public record AdminProperties(List<String> emails) {

    public AdminProperties {
        emails = emails == null ? List.of()
                : emails.stream().map(e -> e.trim().toLowerCase(Locale.ROOT)).filter(e -> !e.isEmpty()).toList();
    }

    public boolean isAdmin(String normalizedEmail) {
        return emails.contains(normalizedEmail);
    }
}
