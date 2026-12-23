package ca.docgix.identity.account;

import ca.docgix.identity.common.ApiException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Le compte de la personne connectée, lu en base : un compte désactivé est refusé même si son jeton est encore valide. */
@RestController
@RequestMapping("/api/v1/me")
public class AccountController {

    private final AccountRepository accounts;

    public AccountController(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public AccountResponse me(@AuthenticationPrincipal Jwt jwt) {
        Account account = accounts.findByCognitoSub(jwt.getSubject()).orElseThrow(ApiException::registrationIncomplete);
        if (!account.isActive()) {
            throw ApiException.accountDisabled();
        }
        return AccountResponse.from(account);
    }
}
