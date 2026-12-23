package ca.docgix.identity.account;

import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.directory.UserDirectory;
import ca.docgix.identity.member.Invitations;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Le compte de la personne connectée. */
@RestController
@RequestMapping("/api/v1/me")
public class AccountController {

    public record ActivationRequest(@NotBlank @Size(max = 20) String termsVersion) {
    }

    private final AccountRepository accounts;
    private final CurrentAccount current;
    private final UserDirectory directory;

    public AccountController(AccountRepository accounts, CurrentAccount current, UserDirectory directory) {
        this.accounts = accounts;
        this.current = current;
        this.directory = directory;
    }

    @GetMapping
    public AccountResponse me(@AuthenticationPrincipal Jwt jwt) {
        return AccountResponse.from(current.active(jwt));
    }

    /** Dernière étape d'une invitation, une fois le mot de passe choisi dans Cognito. Peut être rappelée sans risque. */
    @PostMapping("/activation")
    @Transactional
    public AccountResponse activate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ActivationRequest request) {
        Account account = accounts.findByCognitoSub(jwt.getSubject()).orElseThrow(ApiException::registrationIncomplete);
        if (account.getStatus() == AccountStatus.INVITED) {
            Instant now = Instant.now();
            if (now.isAfter(Invitations.expiresAt(account))) {
                throw ApiException.invitationExpired();
            }
            account.activate(request.termsVersion(), now);
        }
        CurrentAccount.requireActive(account);
        return AccountResponse.from(account);
    }

    /** L'interface active ou désactive le second facteur dans Cognito, puis demande ici de relire son état. */
    @PostMapping("/mfa")
    @Transactional
    public AccountResponse refreshMfa(@AuthenticationPrincipal Jwt jwt) {
        Account account = current.active(jwt);
        account.setMfaEnabled(directory.hasMfa(account.getCognitoSub()));
        return AccountResponse.from(account);
    }
}
