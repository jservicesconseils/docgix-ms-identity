package ca.docgix.identity.organization;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.account.CurrentAccount;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.group.Permission;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Au guichet, retrouver l'organisation d'un déposant, puis son nom (docgix-ms-core).
 *
 * <p>C'est le seul endroit où une organisation voit quelque chose d'une autre. Il
 * faut donc avoir le droit d'enregistrer un document et taper le début d'un mot ;
 * la réponse est courte et ne dit que le nom et la fonction : ni courriel, ni
 * téléphone, ni liste du personnel.
 */
@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationSearchController {

    static final int MIN_ORGANIZATION_LETTERS = 2;
    static final int MIN_PERSON_LETTERS = 3;
    private static final int MAX_RESULTS = 8;

    /** {@code verified} : DocGix a vérifié son identité. Sinon, le nom est celui qu'elle a déclaré. */
    public record Match(UUID id, String name, String city, String countryCode, boolean verified) {

        static Match from(Organization organization) {
            return new Match(organization.getId(), organization.getName(), organization.getCity(),
                    organization.getCountryCode(), organization.isVerified());
        }
    }

    public record PersonMatch(UUID id, String fullName, String jobTitle) {

        static PersonMatch from(Account account) {
            return new PersonMatch(account.getId(), account.getFullName(), account.getJobTitle());
        }
    }

    private final OrganizationRepository organizations;
    private final AccountRepository accounts;
    private final CurrentAccount current;

    public OrganizationSearchController(OrganizationRepository organizations, AccountRepository accounts,
                                        CurrentAccount current) {
        this.organizations = organizations;
        this.accounts = accounts;
        this.current = current;
    }

    /** Sans la sienne : un collègue n'est pas un déposant venu d'ailleurs. */
    @GetMapping
    public List<Match> search(@AuthenticationPrincipal Jwt jwt, @RequestParam String query) {
        UUID own = agent(jwt).getOrganization().getId();
        String wanted = simplify(query);
        if (wanted.length() < MIN_ORGANIZATION_LETTERS) {
            return List.of();
        }
        return organizations.findAll().stream()
                .filter(organization -> !organization.getId().equals(own))
                .filter(organization -> hasWordStarting(organization.getName(), wanted))
                .sorted(Comparator.comparing(Organization::getName)).limit(MAX_RESULTS).map(Match::from).toList();
    }

    @GetMapping("/{id}")
    public Match get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        agent(jwt);
        return organizations.findById(id).map(Match::from).orElseThrow(ApiException::notFound);
    }

    @GetMapping("/{id}/people")
    public List<PersonMatch> searchPeople(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                          @RequestParam String query) {
        agent(jwt);
        String wanted = simplify(query);
        if (wanted.length() < MIN_PERSON_LETTERS) {
            return List.of();
        }
        return active(id).filter(account -> hasWordStarting(account.getFullName(), wanted)).limit(MAX_RESULTS)
                .map(PersonMatch::from).toList();
    }

    @GetMapping("/{id}/people/{accountId}")
    public PersonMatch getPerson(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                 @PathVariable UUID accountId) {
        agent(jwt);
        return active(id).filter(account -> account.getId().equals(accountId)).findFirst().map(PersonMatch::from)
                .orElseThrow(ApiException::notFound);
    }

    private Account agent(Jwt jwt) {
        return current.withAny(jwt, Permission.FRONT_DESK_REGISTER);
    }

    private Stream<Account> active(UUID organizationId) {
        return accounts.findByOrganizationIdOrderByFullName(organizationId).stream()
                .filter(account -> account.getStatus() == AccountStatus.ACTIVE);
    }

    /** « Espérance » se trouve aussi avec « esperance » et « clinique esp ». */
    private static boolean hasWordStarting(String name, String wanted) {
        return (" " + simplify(name)).contains(" " + wanted);
    }

    private static String simplify(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
