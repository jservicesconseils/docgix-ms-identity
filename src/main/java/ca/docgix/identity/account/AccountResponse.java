package ca.docgix.identity.account;

import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationType;

import java.util.UUID;

/**
 * Qui est connecté, pour l'interface et pour docgix-ms-core. {@code organization}
 * est nul pour un compte personnel.
 */
public record AccountResponse(
        UUID id,
        AccountType type,
        AccountRole role,
        String email,
        String fullName,
        String jobTitle,
        boolean mfaEnabled,
        boolean mfaRequired,
        OrganizationSummary organization
) {

    public record OrganizationSummary(UUID id, String name, OrganizationType type, String city, String countryCode,
                                      String language, String timeZone, boolean verified,
                                      boolean adminMfaRequired) {

        static OrganizationSummary from(Organization organization) {
            return new OrganizationSummary(organization.getId(), organization.getName(), organization.getType(),
                    organization.getCity(), organization.getCountryCode(), organization.getLanguage(),
                    organization.getTimeZone(), organization.isVerified(), organization.isAdminMfaRequired());
        }
    }

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getType(), account.getRole(), account.getEmail(),
                account.getFullName(), account.getJobTitle(), account.isMfaEnabled(), account.isMfaRequired(),
                account.getOrganization() == null ? null : OrganizationSummary.from(account.getOrganization()));
    }
}
