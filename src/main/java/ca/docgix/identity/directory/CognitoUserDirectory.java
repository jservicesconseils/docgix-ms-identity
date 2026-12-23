package ca.docgix.identity.directory;

import ca.docgix.identity.account.AccountRole;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminGetUserResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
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

    private static AttributeType attribute(String name, String value) {
        return AttributeType.builder().name(name).value(value).build();
    }
}
