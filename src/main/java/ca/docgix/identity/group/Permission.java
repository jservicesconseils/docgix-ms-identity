package ca.docgix.identity.group;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Ce qu'un groupe peut permettre : ouvrir un menu, ou faire une action dans ce
 * menu. Les clés sont partagées avec docgix-ui (account.model.ts) et
 * docgix-ms-core (Permission.java), et gardées en base : ne pas les renommer.
 */
public enum Permission {
    STATISTICS_READ("statistics.read", Menu.DASHBOARD, true),
    /** Le temps passé par chaque employé, à part : c'est une donnée personnelle. */
    STATISTICS_PEOPLE("statistics.people", Menu.DASHBOARD, false),
    INBOX_COMPLETE("inbox.complete", Menu.INBOX, false),
    INBOX_ASSIGN("inbox.assign", Menu.INBOX, false),
    INBOX_FORWARD("inbox.forward", Menu.INBOX, false),
    INBOX_SIGN("inbox.sign", Menu.INBOX, false),
    FRONT_DESK_REGISTER("front-desk.register", Menu.FRONT_DESK, true),
    FRONT_DESK_RECEIPT("front-desk.receipt", Menu.FRONT_DESK, false),
    REGISTRY_READ("registry.read", Menu.REGISTRY, true),
    REGISTRY_CLASSIFY("registry.classify", Menu.REGISTRY, false),
    REGISTRY_FORWARD("registry.forward", Menu.REGISTRY, false),
    REGISTRY_MOVE("registry.move", Menu.REGISTRY, false),
    SCAN_ADD("scan.add", Menu.SCAN, true),
    /** Suivre ce que l'organisation a déposé dans d'autres (docgix-ms-core). */
    DEPOSITS_READ("deposits.read", Menu.TRACKING, true),
    SETTINGS_MANAGE("settings.manage", Menu.SETTINGS, true),
    USERS_READ("users.read", Menu.USERS, true),
    USERS_INVITE("users.invite", Menu.USERS, false),
    USERS_UPDATE("users.update", Menu.USERS, false),
    USERS_ACCESS("users.access", Menu.USERS, false),
    GROUPS_READ("groups.read", Menu.GROUPS, true),
    GROUPS_CREATE("groups.create", Menu.GROUPS, false),
    GROUPS_UPDATE("groups.update", Menu.GROUPS, false),
    GROUPS_DELETE("groups.delete", Menu.GROUPS, false);

    private final String key;
    private final Menu menu;
    private final boolean opensMenu;

    Permission(String key, Menu menu, boolean opensMenu) {
        this.key = key;
        this.menu = menu;
        this.opensMenu = opensMenu;
    }

    @JsonValue
    public String getKey() {
        return key;
    }

    public Menu getMenu() {
        return menu;
    }

    public boolean isOpensMenu() {
        return opensMenu;
    }

    @JsonCreator
    public static Permission of(String key) {
        return Arrays.stream(values()).filter(permission -> permission.key.equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Droit inconnu : " + key));
    }

    /** Une action ne sert à rien sans le menu où elle se trouve : il est ajouté. */
    public static Set<Permission> withMenus(Collection<Permission> permissions) {
        Set<Permission> complete = EnumSet.noneOf(Permission.class);
        for (Permission permission : permissions) {
            complete.add(permission);
            permission.menuPermission().ifPresent(complete::add);
        }
        return complete;
    }

    private Optional<Permission> menuPermission() {
        return Arrays.stream(values()).filter(other -> other.menu == menu && other.opensMenu).findFirst();
    }
}
