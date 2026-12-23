package ca.docgix.identity.registration;

import ca.docgix.identity.account.AccountType;
import ca.docgix.identity.organization.OrganizationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;

/**
 * Le formulaire d'inscription. L'interface le dépose dans l'attribut Cognito
 * {@code custom:signup} à la création du compte ; il est lu ici une fois le
 * courriel vérifié, même si la personne a changé d'appareil entre-temps.
 *
 * <p>Il vient du navigateur : rien n'est sûr avant validation.
 */
public record SignupDraft(
        @NotNull AccountType type,
        @Pattern(regexp = PHONE) String phone,
        @NotBlank @Size(max = 20) String termsVersion,
        @NotNull @Pattern(regexp = "fr|en") String language,
        @NotBlank @Size(max = 64) String timeZone,
        @Size(max = 100) String jobTitle,
        @Valid OrganizationDraft organization
) {

    static final String PHONE = "\\+[1-9][0-9]{6,14}";

    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

    public record OrganizationDraft(
            @NotNull OrganizationType type,
            @NotBlank @Size(max = 200) String name,
            @NotNull String countryCode,
            @NotBlank @Size(max = 100) String city
    ) {
        @AssertTrue(message = "pays inconnu")
        public boolean isCountryKnown() {
            return countryCode == null || COUNTRIES.contains(countryCode);
        }
    }

    @AssertTrue(message = "type de compte réservé")
    public boolean isTypeAllowed() {
        return type != AccountType.PLATFORM;
    }

    @AssertTrue(message = "fuseau horaire inconnu")
    public boolean isTimeZoneKnown() {
        return timeZone == null || ZoneId.getAvailableZoneIds().contains(timeZone);
    }

    /** L'organisation, la fonction et le téléphone du responsable sont exigés pour une organisation seulement. */
    @AssertTrue(message = "organisation incomplète")
    public boolean isOrganizationComplete() {
        return type != AccountType.ORGANIZATION
                || (organization != null && phone != null && jobTitle != null && !jobTitle.isBlank());
    }
}
