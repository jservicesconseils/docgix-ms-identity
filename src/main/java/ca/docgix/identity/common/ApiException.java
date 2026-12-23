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

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
