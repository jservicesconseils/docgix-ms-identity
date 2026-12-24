package ca.docgix.identity.account;

import ca.docgix.identity.group.Permission;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationType;

import java.util.Set;
import java.util.UUID;

/**
 * Qui est connecté, pour l'interface et pour docgix-ms-core. {@code organization}
 * est nul pour un compte personnel. {@code permissions} réunit les droits de tous ses groupes.
 */
public record AccountResponse(
        UUID id,
        AccountType type,
        AccountRole role,
        Set<Permission> permissions,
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
        return new AccountResponse(account.getId(), account.getType(), account.getRole(), account.getPermissions(),
                account.getEmail(), account.getFullName(), account.getJobTitle(), account.isMfaEnabled(), account.isMfaRequired(),
                account.getOrganization() == null ? null : OrganizationSummary.from(account.getOrganization()));
    }
}
