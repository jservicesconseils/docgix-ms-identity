package ca.docgix.identity.directory;

import ca.docgix.identity.account.AccountRole;

import java.util.UUID;

/** Ce que le service attend de l'annuaire d'authentification (Cognito), isolé pour rester testable sans AWS. */
public interface UserDirectory {

    DirectoryUser find(String sub);

    /** Pose le rôle et l'organisation que Cognito recopiera dans les prochains jetons. */
    void assignAccess(String sub, AccountRole role, UUID organizationId);

    /** Crée le compte et envoie le mot de passe provisoire par courriel. Renvoie l'identifiant (« sub »). */
    String invite(String email, String name, AccountRole role, UUID organizationId);

    void resendInvitation(String email);

    void update(String sub, String name, AccountRole role);

    /** Ferme aussi toutes les sessions ouvertes. */
    void disable(String sub);

    void enable(String sub);

    void delete(String sub);

    boolean hasMfa(String sub);

    void resetMfa(String sub);

    /** {@code signupDraft} : le formulaire d'inscription en JSON, tel que déposé à la création du compte Cognito. */
    record DirectoryUser(String email, boolean emailVerified, String name, String signupDraft) {
    }
}
