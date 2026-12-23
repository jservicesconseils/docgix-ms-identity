package ca.docgix.identity.organization;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Une entreprise, une institution ou une association cliente (le « tenant »).
 *
 * <p>Le nom n'est pas unique : deux organisations de villes différentes
 * peuvent porter le même.
 */
@Entity
@Table(name = "organizations")
public class Organization {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrganizationType type;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String countryCode;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String language;

    @Column(nullable = false)
    private String timeZone;

    /** Nul tant que DocGix n'a pas vérifié l'identité de l'organisation : son portail public reste fermé. */
    private Instant verifiedAt;

    private UUID verifiedBy;

    /** Politique de l'organisation : ses administrateurs doivent activer la double authentification. */
    @Column(nullable = false)
    private boolean adminMfaRequired;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Organization() {
    }

    public Organization(OrganizationType type, String name, String countryCode, String city,
                        String language, String timeZone, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.name = name;
        this.countryCode = countryCode;
        this.city = city;
        this.language = language;
        this.timeZone = timeZone;
        this.createdAt = createdAt;
    }

    public void verify(UUID platformAccountId, Instant now) {
        this.verifiedAt = now;
        this.verifiedBy = platformAccountId;
    }

    public void withdrawVerification() {
        this.verifiedAt = null;
        this.verifiedBy = null;
    }

    public void setAdminMfaRequired(boolean adminMfaRequired) {
        this.adminMfaRequired = adminMfaRequired;
    }

    public UUID getId() {
        return id;
    }

    public OrganizationType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getCity() {
        return city;
    }

    public boolean isVerified() {
        return verifiedAt != null;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isAdminMfaRequired() {
        return adminMfaRequired;
    }

    public String getLanguage() {
        return language;
    }

    public String getTimeZone() {
        return timeZone;
    }
}
