# docgix-ms-identity

Service des comptes de DocGix : inscription d'une organisation ou d'une personne, profil de l'utilisateur connecté. Java 21 et Spring Boot, même architecture que les services de Cornalix. Les mots de passe et les codes sont gérés par Amazon Cognito ; ce service ne les voit jamais.

Tickets : DFD-109 (organisation), DFD-64 (compte personnel), DFD-22 (connexion).

## Lancer en local

Il faut Java 21, Maven et Node 22. Aucun compte AWS n'est nécessaire.

```bash
cd dev/cognito && npm install && npm start   # Cognito simulé, port 9229
mvn spring-boot:run                          # le service, port 8081, base en mémoire
```

Le code reçu « par courriel » est toujours `123456`. Le Cognito simulé ne sait pas renvoyer un code : le bouton « Renvoyer le code » affiche donc une erreur en local seulement.

Tests : `mvn verify`, et `python3 -m unittest` dans `lambda/pre-token-generation`.

## Déroulement d'une inscription

1. L'interface crée le compte dans Cognito, avec le formulaire dans l'attribut `custom:signup`.
2. La personne entre le code reçu par courriel, puis est connectée.
3. L'interface appelle `POST /api/v1/registrations`. Le service relit le formulaire dans Cognito, le valide, crée l'organisation et son administrateur (ou le compte personnel), puis inscrit le rôle et l'organisation dans Cognito. L'appel peut être répété sans créer de doublon.

`GET /api/v1/me` renvoie le profil, ou `404 REGISTRATION_INCOMPLETE` si l'étape 3 n'a pas eu lieu.

## Vérification d'une organisation

Une organisation inscrite est utilisable tout de suite par son équipe. Tant que `organizations.verified_at` est vide, son portail public doit rester fermé. L'écran qui permettra à l'équipe DocGix de vérifier une organisation n'existe pas encore.

## Production

Profil Spring `prod`, PostgreSQL (schéma `identity`, migrations Flyway). Variables obligatoires : `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`, `COGNITO_REGION`, `COGNITO_USER_POOL_ID`, `COGNITO_CLIENT_ID`.

`infra/dev/identity` décrit l'annuaire Cognito en Terraform. Il n'a pas encore été appliqué. Le client n'autorise pas un utilisateur à modifier lui-même `custom:role` ni `custom:tenant_id` : garder `write_attributes` tel quel.
