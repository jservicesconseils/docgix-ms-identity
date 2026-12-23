package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.directory.UserDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Les membres d'une organisation, gérés par ses administrateurs (DFD-25).
 *
 * <p>Comme à l'inscription, Cognito est modifié en dernier dans la
 * transaction : s'il refuse, la base revient à son état d'avant. L'invitation
 * fait exception, car c'est Cognito qui donne l'identifiant du compte.
 */
@Service
public class MemberService {

    private final AccountRepository accounts;
    private final UserDirectory directory;

    public MemberService(AccountRepository accounts, UserDirectory directory) {
        this.accounts = accounts;
        this.directory = directory;
    }

    public List<Account> list(Account admin) {
        return accounts.findByOrganizationIdOrderByFullName(admin.getOrganization().getId());
    }

    public Account invite(Account admin, MemberRequest.Invite request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.existsByEmailIgnoreCase(email)) {
            throw ApiException.emailAlreadyUsed();
        }
        String name = request.fullName().trim();
        String sub = directory.invite(email, name, request.role(), admin.getOrganization().getId());
        try {
            return accounts.saveAndFlush(Account.invited(sub, admin.getOrganization(), email, name,
                    request.jobTitle().trim(), request.role(), Instant.now()));
        } catch (RuntimeException e) {
            // Sans ligne en base, ce compte Cognito serait inutilisable et bloquerait le courriel.
            directory.delete(sub);
            throw e;
        }
    }

    @Transactional
    public Account resendInvitation(Account admin, UUID id) {
        Account member = find(admin, id);
        if (member.getStatus() == AccountStatus.DISABLED) {
            throw ApiException.accountDisabled();
        }
        if (member.getStatus() == AccountStatus.ACTIVE) {
            throw ApiException.alreadyActivated();
        }
        member.renewInvitation(Instant.now());
        directory.resendInvitation(member.getEmail());
        return member;
    }

    @Transactional
    public Account update(Account admin, UUID id, MemberRequest.Update request) {
        Account member = find(admin, id);
        // Sinon le dernier administrateur pourrait se retirer son propre rôle.
        if (isSelf(admin, member) && request.role() != member.getRole()) {
            throw ApiException.ownAccount();
        }
        member.update(request.fullName().trim(), request.jobTitle().trim(), request.role());
        directory.update(member.getCognitoSub(), member.getFullName(), member.getRole());
        return member;
    }

    @Transactional
    public Account setAccess(Account admin, UUID id, boolean enabled) {
        Account member = findOther(admin, id);
        if (enabled && member.getStatus() == AccountStatus.DISABLED) {
            member.enable();
            directory.enable(member.getCognitoSub());
        } else if (!enabled && member.getStatus() != AccountStatus.DISABLED) {
            member.disable();
            directory.disable(member.getCognitoSub());
        }
        return member;
    }

    /** Pour une personne qui a perdu son téléphone. */
    @Transactional
    public Account resetMfa(Account admin, UUID id) {
        Account member = findOther(admin, id);
        member.setMfaEnabled(false);
        directory.resetMfa(member.getCognitoSub());
        return member;
    }

    private Account find(Account admin, UUID id) {
        return accounts.findByIdAndOrganizationId(id, admin.getOrganization().getId())
                .orElseThrow(ApiException::notFound);
    }

    private Account findOther(Account admin, UUID id) {
        Account member = find(admin, id);
        if (isSelf(admin, member)) {
            throw ApiException.ownAccount();
        }
        return member;
    }

    private static boolean isSelf(Account admin, Account member) {
        return admin.getId().equals(member.getId());
    }
}
