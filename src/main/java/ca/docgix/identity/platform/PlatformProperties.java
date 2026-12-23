package ca.docgix.identity.platform;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Locale;
import java.util.Set;

/**
 * Les courriels de l'équipe DocGix, en minuscules. Une personne de cette liste
 * qui s'inscrit, courriel vérifié, reçoit l'accès à la console de la plateforme.
 */
@ConfigurationProperties("docgix.platform")
public record PlatformProperties(Set<String> adminEmails) {

    public PlatformProperties {
        adminEmails = adminEmails == null ? Set.of() : adminEmails;
    }

    public boolean isAdmin(String email) {
        return email != null && adminEmails.contains(email.toLowerCase(Locale.ROOT));
    }
}
