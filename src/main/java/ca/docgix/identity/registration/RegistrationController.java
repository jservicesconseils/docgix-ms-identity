package ca.docgix.identity.registration;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountResponse;
import ca.docgix.identity.common.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Appelé juste après la première connexion. Sans corps : tout est lu dans
 * Cognito, à partir du jeton. Peut être rappelé sans risque ; un compte déjà
 * inscrit est renvoyé tel quel (200 au lieu de 201).
 */
@RestController
@RequestMapping("/api/v1/registrations")
public class RegistrationController {

    private final RegistrationService service;

    public RegistrationController(RegistrationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> register(@AuthenticationPrincipal Jwt jwt) {
        String sub = jwt.getSubject();
        Optional<Account> existing = service.findExisting(sub);
        if (existing.isPresent()) {
            return ok(existing.get());
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(AccountResponse.from(service.register(sub)));
        } catch (DataIntegrityViolationException e) {
            // Deux appels simultanés : l'autre a gagné, on renvoie son résultat.
            return ok(service.findExisting(sub).orElseThrow(() -> e));
        }
    }

    private static ResponseEntity<AccountResponse> ok(Account account) {
        if (!account.isActive()) {
            throw ApiException.accountDisabled();
        }
        return ResponseEntity.ok(AccountResponse.from(account));
    }
}
