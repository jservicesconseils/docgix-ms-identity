package ca.docgix.identity.common;

import org.springframework.http.HttpStatus;

/** Erreur métier renvoyée au client. {@code code} est stable : l'interface s'en sert pour choisir le message affiché. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException registrationIncomplete() {
        return new ApiException(HttpStatus.NOT_FOUND, "REGISTRATION_INCOMPLETE", "L'inscription n'est pas terminée");
    }

    public static ApiException accountDisabled() {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "Ce compte est désactivé");
    }

    public static ApiException emailNotVerified() {
        return new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Le courriel n'est pas vérifié");
    }

    public static ApiException invalidRegistration(String detail) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_REGISTRATION", detail);
    }

    public static ApiException invitationPending() {
        return new ApiException(HttpStatus.FORBIDDEN, "INVITATION_PENDING", "L'invitation n'est pas encore activée");
    }

    public static ApiException invitationExpired() {
        return new ApiException(HttpStatus.FORBIDDEN, "INVITATION_EXPIRED", "L'invitation a expiré");
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Ce compte n'a pas ce droit");
    }

    public static ApiException mfaRequired() {
        return new ApiException(HttpStatus.FORBIDDEN, "MFA_REQUIRED", "La double authentification doit être activée");
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Introuvable");
    }

    public static ApiException emailAlreadyUsed() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED", "Ce courriel a déjà un compte");
    }

    public static ApiException ownAccount() {
        return new ApiException(HttpStatus.CONFLICT, "OWN_ACCOUNT", "Impossible sur son propre compte");
    }

    public static ApiException alreadyActivated() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_ACTIVATED", "Cette personne a déjà activé son compte");
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
