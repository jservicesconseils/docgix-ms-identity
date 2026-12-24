package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.group.Group;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** {@code invitationExpiresAt} n'est rempli que pour une invitation sans réponse. */
public record MemberResponse(
        UUID id,
        String fullName,
        String email,
        String jobTitle,
        List<GroupName> groups,
        AccountStatus status,
        boolean mfaEnabled,
        Instant invitationExpiresAt
) {

    public record GroupName(UUID id, String name) {
    }

    static MemberResponse from(Account account) {
        return new MemberResponse(account.getId(), account.getFullName(), account.getEmail(), account.getJobTitle(),
                account.getGroups().stream().sorted(Comparator.comparing(Group::getName))
                        .map(group -> new GroupName(group.getId(), group.getName())).toList(),
                account.getStatus(), account.isMfaEnabled(),
                account.getStatus() == AccountStatus.INVITED ? Invitations.expiresAt(account) : null);
    }
}
