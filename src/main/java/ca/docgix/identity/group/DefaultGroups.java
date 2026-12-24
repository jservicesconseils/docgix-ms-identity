package ca.docgix.identity.group;

import ca.docgix.identity.organization.Organization;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static ca.docgix.identity.group.Permission.FRONT_DESK_RECEIPT;
import static ca.docgix.identity.group.Permission.FRONT_DESK_REGISTER;
import static ca.docgix.identity.group.Permission.INBOX_ASSIGN;
import static ca.docgix.identity.group.Permission.INBOX_COMPLETE;
import static ca.docgix.identity.group.Permission.INBOX_FORWARD;
import static ca.docgix.identity.group.Permission.INBOX_SIGN;
import static ca.docgix.identity.group.Permission.REGISTRY_CLASSIFY;
import static ca.docgix.identity.group.Permission.REGISTRY_FORWARD;
import static ca.docgix.identity.group.Permission.REGISTRY_MOVE;
import static ca.docgix.identity.group.Permission.REGISTRY_READ;
import static ca.docgix.identity.group.Permission.SCAN_ADD;

/**
 * Les groupes d'une nouvelle organisation, qu'elle change ensuite à son gré.
 * V2__groups.sql et V3__sign_right.sql ont donné les mêmes aux organisations plus anciennes.
 */
@Component
public class DefaultGroups {

    private static final Set<Permission> AGENT = EnumSet.of(INBOX_COMPLETE, INBOX_ASSIGN, INBOX_FORWARD, INBOX_SIGN);
    private static final Set<Permission> DESK = EnumSet.of(INBOX_COMPLETE, INBOX_ASSIGN, INBOX_FORWARD, INBOX_SIGN,
            FRONT_DESK_REGISTER, FRONT_DESK_RECEIPT, REGISTRY_READ, REGISTRY_CLASSIFY, REGISTRY_FORWARD,
            REGISTRY_MOVE, SCAN_ADD);

    private final GroupRepository groups;

    public DefaultGroups(GroupRepository groups) {
        this.groups = groups;
    }

    /** Renvoie le groupe des administrateurs. */
    public Group create(Organization organization) {
        UUID id = organization.getId();
        boolean french = "fr".equals(organization.getLanguage());
        groups.saveAll(french
                ? List.of(
                        Group.of(id, "Guichet", "Enregistrer, numériser, classer et transmettre", DESK),
                        Group.of(id, "Supervision", "Suivre et corriger tout le registre", DESK),
                        Group.of(id, "Audit", "Consulter le registre sans rien changer", Set.of(REGISTRY_READ)),
                        Group.of(id, "Traitement des documents", "Traiter les documents reçus", AGENT))
                : List.of(
                        Group.of(id, "Front desk", "Register, scan, classify and forward", DESK),
                        Group.of(id, "Supervision", "Follow and correct the whole register", DESK),
                        Group.of(id, "Audit", "Read the register without changing anything", Set.of(REGISTRY_READ)),
                        Group.of(id, "Document processing", "Process the documents received", AGENT)));
        return groups.save(french
                ? Group.administrators(id, "Administrateurs", "Tous les menus et toutes les actions")
                : Group.administrators(id, "Administrators", "Every menu and every action"));
    }
}
