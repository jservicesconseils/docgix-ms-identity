package ca.docgix.identity.account;

import java.util.EnumSet;
import java.util.Set;

/** Les rôles du cahier des charges (2.1). Un seul par compte pour l'instant ; plusieurs avec DFD-26. */
public enum AccountRole {
    ORGANIZATION_ADMIN,
    DESIGNER,
    PROCESS_OWNER,
    REQUESTER,
    FRONT_DESK,
    APPROVER,
    SUPERVISOR,
    AUDITOR,
    DEPOSITOR,
    PLATFORM_ADMIN;

    private static final Set<AccountRole> OUTSIDE_ORGANIZATION = EnumSet.of(DEPOSITOR, PLATFORM_ADMIN);

    /** Vrai pour un rôle qu'un administrateur peut donner à un membre de son organisation. */
    public boolean isOrganizationRole() {
        return !OUTSIDE_ORGANIZATION.contains(this);
    }
}
