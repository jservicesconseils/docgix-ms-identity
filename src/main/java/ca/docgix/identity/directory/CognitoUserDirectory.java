package ca.docgix.identity.directory;

import ca.docgix.identity.account.AccountRole;
import ca.docgix.identity.common.ApiException;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.DeliveryMediumType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.MessageActionType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UnsupportedUserStateException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserStatusType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class CognitoUserDirectory implements UserDirectory {

    private final CognitoIdentityProviderClient cognito;
    private final String userPoolId;
    private final boolean local;

    public CognitoUserDirectory(CognitoIdentityProviderClient cognito, CognitoProperties properties) {
        this.cognito = cognito;
        this.userPoolId = properties.userPoolId();
        this.local = properties.isLocal();
    }

    @Override
    public DirectoryUser find(String sub) {
        AdminGetUserResponse user = cognito.adminGetUser(r -> r.userPoolId(userPoolId).username(sub));
        Map<String, String> attributes = user.userAttributes().stream()
                .collect(Collectors.toMap(AttributeType::name, AttributeType::value));

        // Le Cognito simulé accepte le code sans remplir email_verified. Avec le
        // vrai service, seul cet attribut compte.
        boolean emailVerified = "true".equals(attributes.get("email_verified"))
                || (local && user.userStatus() == UserStatusType.CONFIRMED);

        return new DirectoryUser(attributes.get("email"), emailVerified,
                attributes.get("name"), attributes.get("custom:signup"));
    }

    @Override
    public void assignAccess(String sub, AccountRole role, UUID organizationId) {
        List<AttributeType> attributes = new ArrayList<>();
        attributes.add(attribute("custom:role", role.name()));
        if (organizationId != null) {
            attributes.add(attribute("custom:tenant_id", organizationId.toString()));
        }
        cognito.adminUpdateUserAttributes(r -> r.userPoolId(userPoolId).username(sub).userAttributes(attributes));
    }

    @Override
    public String invite(String email, String name, AccountRole role, UUID organizationId) {
        try {
            return cognito.adminCreateUser(r -> r.userPoolId(userPoolId).username(email)
                            .desiredDeliveryMediums(DeliveryMediumType.EMAIL)
                            .userAttributes(
                                    attribute("email", email),
                                    // Le mot de passe provisoire n'arrive qu'à cette adresse : l'utiliser la vérifie.
                                    attribute("email_verified", "true"),
                                    attribute("name", name),
                                    attribute("custom:role", role.name()),
                                    attribute("custom:tenant_id", organizationId.toString())))
                    .user().attributes().stream()
                    .filter(a -> a.name().equals("sub")).findFirst().orElseThrow().value();
        } catch (UsernameExistsException e) {
            throw ApiException.emailAlreadyUsed();
        }
    }

    @Override
    public void resendInvitation(String email) {
        if (local) {
            return; // Non géré par le Cognito simulé, où le code ne change jamais.
        }
        try {
            cognito.adminCreateUser(r -> r.userPoolId(userPoolId).username(email)
                    .messageAction(MessageActionType.RESEND)
                    .desiredDeliveryMediums(DeliveryMediumType.EMAIL));
        } catch (UnsupportedUserStateException e) {
            // Mot de passe déjà choisi, conditions pas encore acceptées : rien à renvoyer.
            throw ApiException.alreadyActivated();
        }
    }

    @Override
    public void update(String sub, String name, AccountRole role) {
        cognito.adminUpdateUserAttributes(r -> r.userPoolId(userPoolId).username(sub)
                .userAttributes(attribute("name", name), attribute("custom:role", role.name())));
    }

    @Override
    public void disable(String sub) {
        cognito.adminDisableUser(r -> r.userPoolId(userPoolId).username(sub));
        if (!local) {
            cognito.adminUserGlobalSignOut(r -> r.userPoolId(userPoolId).username(sub));
        }
    }

    @Override
    public void enable(String sub) {
        cognito.adminEnableUser(r -> r.userPoolId(userPoolId).username(sub));
    }

    @Override
    public void delete(String sub) {
        cognito.adminDeleteUser(r -> r.userPoolId(userPoolId).username(sub));
    }

    @Override
    public boolean hasMfa(String sub) {
        return cognito.adminGetUser(r -> r.userPoolId(userPoolId).username(sub)).userMFASettingList()
                .contains("SOFTWARE_TOKEN_MFA");
    }

    @Override
    public void resetMfa(String sub) {
        cognito.adminSetUserMFAPreference(r -> r.userPoolId(userPoolId).username(sub)
                .softwareTokenMfaSettings(s -> s.enabled(false).preferredMfa(false)));
    }

    private static AttributeType attribute(String name, String value) {
        return AttributeType.builder().name(name).value(value).build();
    }
}
