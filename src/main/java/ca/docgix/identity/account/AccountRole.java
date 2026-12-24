package ca.docgix.identity.account;

/**
 * La nature d'un compte. Ce qu'un membre peut faire vient de ses groupes ;
 * ORGANIZATION_ADMIN veut dire qu'il est dans celui des administrateurs.
 */
public enum AccountRole {
    ORGANIZATION_ADMIN,
    MEMBER,
    DEPOSITOR,
    PLATFORM_ADMIN
}
