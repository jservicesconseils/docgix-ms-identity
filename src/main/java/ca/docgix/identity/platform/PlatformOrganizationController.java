package ca.docgix.identity.platform;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountRole;
import ca.docgix.identity.account.CurrentAccount;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Console de l'équipe DocGix (DFD-28, première partie) : vérifier les organisations inscrites en ligne. */
@RestController
@RequestMapping("/api/v1/platform/organizations")
public class PlatformOrganizationController {

    private final OrganizationRepository organizations;
    private final AccountRepository accounts;
    private final CurrentAccount current;

    public PlatformOrganizationController(OrganizationRepository organizations, AccountRepository accounts,
                                          CurrentAccount current) {
        this.organizations = organizations;
        this.accounts = accounts;
        this.current = current;
    }

    @GetMapping
    public List<PlatformOrganizationResponse> list(@AuthenticationPrincipal Jwt jwt) {
        current.platformAdmin(jwt);
        Map<UUID, Account> firstAdmins = accounts.findByRoleOrderByCreatedAt(AccountRole.ORGANIZATION_ADMIN).stream()
                .collect(Collectors.toMap(account -> account.getOrganization().getId(), account -> account,
                        (first, later) -> first));
        return organizations.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(organization -> PlatformOrganizationResponse.from(organization,
                        firstAdmins.get(organization.getId())))
                .toList();
    }

    /** Ouvre la porte au portail public. Répéter l'appel garde la première date. */
    @PutMapping("/{id}/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void verify(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        Account admin = current.platformAdmin(jwt);
        Organization organization = find(id);
        if (!organization.isVerified()) {
            organization.verify(admin.getId(), Instant.now());
        }
    }

    @DeleteMapping("/{id}/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        current.platformAdmin(jwt);
        find(id).withdrawVerification();
    }

    private Organization find(UUID id) {
        return organizations.findById(id).orElseThrow(ApiException::notFound);
    }
}
