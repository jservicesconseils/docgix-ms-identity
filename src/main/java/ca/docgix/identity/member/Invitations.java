package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;

import java.time.Duration;
import java.time.Instant;

public final class Invitations {

    /** À garder égal à temporary_password_validity_days dans infra/dev/identity. */
    static final Duration VALIDITY = Duration.ofDays(7);

    private Invitations() {
    }

    public static Instant expiresAt(Account account) {
        return account.getInvitedAt().plus(VALIDITY);
    }
}
