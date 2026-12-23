package ca.docgix.identity.directory;

import ca.docgix.identity.account.AccountRole;

import java.util.UUID;

/** Ce que le service attend de l'annuaire d'authentification (Cognito), isolé pour rester testable sans AWS. */
public interface UserDirectory {

    DirectoryUser find(String sub);

    /** Pose le rôle et l'organisation que Cognito recopiera dans les prochains jetons. */
    void assignAccess(String sub, AccountRole role, UUID organizationId);

    /** {@code signupDraft} : le formulaire d'inscription en JSON, tel que déposé à la création du compte Cognito. */
    record DirectoryUser(String email, boolean emailVerified, String name, String signupDraft) {
    }
}
