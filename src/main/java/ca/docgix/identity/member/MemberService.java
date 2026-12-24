package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.directory.UserDirectory;
import ca.docgix.identity.group.Group;
import ca.docgix.identity.group.GroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les membres d'une organisation, gérés par ceux qui en ont le droit (DFD-25).
 *
 * <p>Comme à l'inscription, Cognito est modifié en dernier dans la
 * transaction : s'il refuse, la base revient à son état d'avant. L'invitation
 * fait exception, car c'est Cognito qui donne l'identifiant du compte.
 */
@Service
public class MemberService {

    private final AccountRepository accounts;
    private final GroupRepository groups;
    private final UserDirectory directory;

    public MemberService(AccountRepository accounts, GroupRepository groups, UserDirectory directory) {
        this.accounts = accounts;
        this.groups = groups;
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
        List<Group> chosen = groups(admin, request.groupIds());
        chosen.forEach(admin::requireRightsOver);
        String name = request.fullName().trim();
        String sub = directory.invite(email, name, Account.roleIn(chosen), admin.getOrganization().getId());
        try {
            return accounts.saveAndFlush(Account.invited(sub, admin.getOrganization(), email, name,
                    request.jobTitle().trim(), chosen, Instant.now()));
        } catch (RuntimeException e) {
            // Sans ligne en base, ce compte Cognito serait inutilisable et bloquerait le courriel.
            directory.delete(sub);
            throw e;
        }
    }

    @Transactional
    public Account resendInvitation(Account admin, UUID id) {
        Account member = findManaged(admin, id);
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
        Account member = findManaged(admin, id);
        member.update(request.fullName().trim(), request.jobTitle().trim());
        assign(admin, member, groups(admin, request.groupIds()));
        directory.update(member.getCognitoSub(), member.getFullName(), member.getRole());
        return member;
    }

    /** Remplace les membres d'un groupe. Cognito, qui ne connaît que le rôle, passe après tous les contrôles. */
    @Transactional
    public void setMembers(Account admin, Group group, Set<UUID> memberIds) {
        List<Account> everyone = list(admin);
        if (!everyone.stream().map(Account::getId).toList().containsAll(memberIds)) {
            throw ApiException.notFound();
        }
        List<Account> changed = everyone.stream()
                .filter(member -> memberIds.contains(member.getId()) != member.getGroups().contains(group)).toList();
        for (Account member : changed) {
            Set<Group> next = new HashSet<>(member.getGroups());
            if (!next.remove(group)) {
                next.add(group);
            }
            assign(admin, member, next);
        }
        if (group.isAdministrators()) {
            changed.forEach(member ->
                    directory.update(member.getCognitoSub(), member.getFullName(), member.getRole()));
        }
    }

    private static void assign(Account admin, Account member, Collection<Group> next) {
        Set<Group> before = member.getGroups();
        Stream.concat(before.stream().filter(group -> !next.contains(group)),
                next.stream().filter(group -> !before.contains(group))).forEach(admin::requireRightsOver);
        // Sinon le dernier administrateur pourrait se retirer ses propres droits.
        if (isSelf(admin, member) && Account.roleIn(next) != member.getRole()) {
            throw ApiException.ownAccount();
        }
        member.setGroups(next);
    }

    private List<Group> groups(Account admin, Set<UUID> ids) {
        List<Group> found = groups.findByIdInAndOrganizationId(ids, admin.getOrganization().getId());
        if (found.size() != ids.size()) {
            throw ApiException.notFound();
        }
        return found;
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

    /** On ne modifie ni ne bloque quelqu'un qui a plus de droits que soi. */
    private Account findManaged(Account admin, UUID id) {
        Account member = find(admin, id);
        member.getGroups().forEach(admin::requireRightsOver);
        return member;
    }

    private Account findOther(Account admin, UUID id) {
        Account member = findManaged(admin, id);
        if (isSelf(admin, member)) {
            throw ApiException.ownAccount();
        }
        return member;
    }

    private static boolean isSelf(Account admin, Account member) {
        return admin.getId().equals(member.getId());
    }
}
