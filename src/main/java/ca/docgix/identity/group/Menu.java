package ca.docgix.identity.group;

import com.fasterxml.jackson.annotation.JsonValue;

/** Les menus de docgix-ui dont l'accès dépend d'un droit. La clé est celle du menu dans l'interface. */
public enum Menu {
    /** La page d'accueil s'ouvre à tous ; sans droit, elle ne montre que des raccourcis. */
    DASHBOARD("home"),
    /** Ouvert à tous les membres, pour qu'un document confié à quelqu'un ne reste jamais invisible. */
    INBOX("inbox"),
    FRONT_DESK("frontDesk"),
    REGISTRY("registry"),
    SCAN("toScan"),
    TRACKING("tracking"),
    SETTINGS("mailroom"),
    USERS("users"),
    GROUPS("groups");

    private final String key;

    Menu(String key) {
        this.key = key;
    }

    @JsonValue
    public String getKey() {
        return key;
    }
}
