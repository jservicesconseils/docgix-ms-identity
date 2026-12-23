package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRole;
import ca.docgix.identity.account.AccountStatus;

import java.time.Instant;
import java.util.UUID;

/** {@code invitationExpiresAt} n'est rempli que pour une invitation sans réponse. */
public record MemberResponse(
        UUID id,
        String fullName,
        String email,
        String jobTitle,
        AccountRole role,
        AccountStatus status,
        boolean mfaEnabled,
        Instant invitationExpiresAt
) {

    static MemberResponse from(Account account) {
        return new MemberResponse(account.getId(), account.getFullName(), account.getEmail(), account.getJobTitle(),
                account.getRole(), account.getStatus(), account.isMfaEnabled(),
                account.getStatus() == AccountStatus.INVITED ? Invitations.expiresAt(account) : null);
    }
}
