package ca.docgix.identity.platform;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationType;

import java.time.Instant;
import java.util.UUID;

/** Ce qu'il faut pour vérifier une organisation : qui elle dit être, et qui appeler. Rien de ses dossiers. */
public record PlatformOrganizationResponse(
        UUID id,
        String name,
        OrganizationType type,
        String city,
        String countryCode,
        Instant createdAt,
        Instant verifiedAt,
        Contact contact
) {

    /** La personne qui a inscrit l'organisation. */
    public record Contact(String fullName, String jobTitle, String email, String phone) {
    }

    static PlatformOrganizationResponse from(Organization organization, Account admin) {
        return new PlatformOrganizationResponse(organization.getId(), organization.getName(), organization.getType(),
                organization.getCity(), organization.getCountryCode(), organization.getCreatedAt(),
                organization.getVerifiedAt(), admin == null ? null
                : new Contact(admin.getFullName(), admin.getJobTitle(), admin.getEmail(), admin.getPhone()));
    }
}
