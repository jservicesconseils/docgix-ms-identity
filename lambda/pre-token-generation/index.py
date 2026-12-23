"""Trigger Cognito « Pre Token Generation » (événement V2).

Recopie l'organisation (tenant_id) et le rôle dans le jeton d'accès, pour que
chaque microservice sache qui appelle et pour quelle organisation. Ces deux
attributs ne sont écrits que par docgix-ms-identity : l'app client Cognito n'a
pas le droit de les modifier (voir write_attributes dans infra/dev/identity).
"""

CLAIMS = {
    "email": "email",
    "name": "name",
    "custom:tenant_id": "tenant_id",
    "custom:role": "role",
}


def handler(event, _context):
    attributes = event["request"]["userAttributes"]
    claims = {claim: attributes[name] for name, claim in CLAIMS.items() if attributes.get(name)}

    event["response"]["claimsAndScopeOverrideDetails"] = {
        "idTokenGeneration": {"claimsToAddOrOverride": claims},
        "accessTokenGeneration": {"claimsToAddOrOverride": claims},
    }
    return event
