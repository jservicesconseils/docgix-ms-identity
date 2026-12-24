package ca.docgix.identity.group;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.member.MemberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Les groupes d'une organisation. Personne ne donne ni ne retire un droit qu'il
 * n'a pas : sinon, gérer les groupes suffirait pour devenir administrateur.
 */
@Service
public class GroupService {

    private final GroupRepository groups;
    private final AccountRepository accounts;
    private final MemberService members;

    public GroupService(GroupRepository groups, AccountRepository accounts, MemberService members) {
        this.groups = groups;
        this.accounts = accounts;
        this.members = members;
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> list(Account caller) {
        List<Account> everyone = members.list(caller);
        return groups.findByOrganizationIdOrderByName(caller.getOrganization().getId()).stream()
                .map(group -> response(group, everyone)).toList();
    }

    @Transactional
    public GroupResponse create(Account caller, GroupRequest request) {
        requireFreeName(caller, null, request.name().trim());
        Group group = Group.of(caller.getOrganization().getId(), request.name().trim(),
                description(request), request.permissions());
        caller.requireRightsOver(group);
        return assign(caller, groups.saveAndFlush(group), request.memberIds());
    }

    @Transactional
    public GroupResponse update(Account caller, UUID id, GroupRequest request) {
        Group group = find(caller, id);
        caller.requireRightsOver(group);
        requireFreeName(caller, id, request.name().trim());
        group.update(request.name().trim(), description(request), request.permissions());
        caller.requireRightsOver(group);
        groups.flush();
        return assign(caller, group, request.memberIds());
    }

    /** Refusé tant que le groupe a des membres : ils perdraient leurs droits sans que personne ne le voie. */
    @Transactional
    public void delete(Account caller, UUID id) {
        Group group = find(caller, id);
        caller.requireRightsOver(group);
        if (group.isAdministrators()) {
            throw ApiException.administratorsGroup();
        }
        if (accounts.existsByGroupsId(id)) {
            throw ApiException.groupInUse();
        }
        groups.delete(group);
    }

    private GroupResponse assign(Account caller, Group group, Set<UUID> memberIds) {
        members.setMembers(caller, group, memberIds);
        return response(group, members.list(caller));
    }

    private Group find(Account caller, UUID id) {
        return groups.findByIdAndOrganizationId(id, caller.getOrganization().getId())
                .orElseThrow(ApiException::notFound);
    }

    private void requireFreeName(Account caller, UUID id, String name) {
        boolean taken = groups.findByOrganizationIdOrderByName(caller.getOrganization().getId()).stream()
                .anyMatch(group -> !group.getId().equals(id) && group.getName().equalsIgnoreCase(name));
        if (taken) {
            throw ApiException.nameAlreadyUsed();
        }
    }

    private static String description(GroupRequest request) {
        return request.description() == null || request.description().isBlank() ? null : request.description().trim();
    }

    private static GroupResponse response(Group group, List<Account> everyone) {
        return GroupResponse.from(group, everyone.stream().filter(account -> account.getGroups().contains(group))
                .map(Account::getId).toList());
    }
}
