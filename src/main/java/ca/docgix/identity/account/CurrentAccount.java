package ca.docgix.identity.account;

import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.group.Permission;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Qui appelle, et avec quel droit. Lu en base à chaque appel plutôt que dans le
 * jeton : une désactivation ou un changement de groupe prend effet tout de suite.
 */
@Component
public class CurrentAccount {

    private final AccountRepository accounts;

    public CurrentAccount(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public Account active(Jwt jwt) {
        Account account = accounts.findByCognitoSub(jwt.getSubject()).orElseThrow(ApiException::registrationIncomplete);
        requireActive(account);
        return account;
    }

    public Account organizationAdmin(Jwt jwt) {
        return withRole(jwt, AccountRole.ORGANIZATION_ADMIN);
    }

    public Account organizationMember(Jwt jwt) {
        Account account = active(jwt);
        if (account.getOrganization() == null) {
            throw ApiException.forbidden();
        }
        requireMfa(account);
        return account;
    }

    /** Un membre dont au moins un groupe donne l'un de ces droits. */
    public Account withAny(Jwt jwt, Permission... permissions) {
        Account account = organizationMember(jwt);
        if (Arrays.stream(permissions).noneMatch(account.getPermissions()::contains)) {
            throw ApiException.forbidden();
        }
        return account;
    }

    public Account platformAdmin(Jwt jwt) {
        return withRole(jwt, AccountRole.PLATFORM_ADMIN);
    }

    public static void requireActive(Account account) {
        switch (account.getStatus()) {
            case DISABLED -> throw ApiException.accountDisabled();
            case INVITED -> throw ApiException.invitationPending();
            case ACTIVE -> { }
        }
    }

    private Account withRole(Jwt jwt, AccountRole role) {
        Account account = active(jwt);
        if (account.getRole() != role) {
            throw ApiException.forbidden();
        }
        requireMfa(account);
        return account;
    }

    private static void requireMfa(Account account) {
        if (account.isMfaRequired() && !account.isMfaEnabled()) {
            throw ApiException.mfaRequired();
        }
    }
}
