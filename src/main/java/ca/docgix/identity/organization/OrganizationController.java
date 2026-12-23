package ca.docgix.identity.organization;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountResponse;
import ca.docgix.identity.account.CurrentAccount;
import ca.docgix.identity.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les réglages que l'administrateur change pour sa propre organisation. Les autres viendront avec DFD-23. */
@RestController
@RequestMapping("/api/v1/organization")
public class OrganizationController {

    public record SecurityRequest(@NotNull Boolean adminMfaRequired) {
    }

    private final CurrentAccount current;

    public OrganizationController(CurrentAccount current) {
        this.current = current;
    }

    @PutMapping("/security")
    @Transactional
    public AccountResponse updateSecurity(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody SecurityRequest request) {
        Account admin = current.organizationAdmin(jwt);
        // On ne l'exige des autres qu'après l'avoir fait fonctionner pour soi.
        if (request.adminMfaRequired() && !admin.isMfaEnabled()) {
            throw ApiException.mfaRequired();
        }
        admin.getOrganization().setAdminMfaRequired(request.adminMfaRequired());
        return AccountResponse.from(admin);
    }
}
