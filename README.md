# docgix-ms-identity

Service des comptes de DocGix : inscription d'une organisation ou d'une personne, connexion, invitations, groupes et droits, vérification des organisations. Java 21 et Spring Boot, même architecture que les services de Cornalix. Les mots de passe et les codes sont gérés par Amazon Cognito ; ce service ne les voit jamais.

Tickets : DFD-109 (organisation), DFD-64 (compte personnel), DFD-22 (connexion et double authentification), DFD-25 et DFD-28 (utilisateurs).

## Lancer en local

Il faut Java 21, Maven et Node 22. Aucun compte AWS n'est nécessaire.

```bash
cd dev/cognito && npm install && npm start   # Cognito simulé, port 9229
mvn spring-boot:run                          # le service, port 8081
```

Le code reçu « par courriel » est toujours `123456`. Le Cognito simulé ne sait pas renvoyer un code : le bouton « Renvoyer le code » affiche donc une erreur en local seulement. Il ne sait pas non plus renvoyer une invitation, ni retirer la double authentification d'un collègue, et il accepte n'importe quel mot de passe provisoire.

Les comptes créés sont gardés entre deux lancements. Pour repartir de zéro, arrêter les deux programmes et supprimer `dev/data` et `dev/cognito/.cognito`.

Tests : `mvn verify`, et `python3 -m unittest` dans `lambda/pre-token-generation`.

## Déroulement d'une inscription

1. L'interface crée le compte dans Cognito, avec le formulaire dans l'attribut `custom:signup`.
2. La personne entre le code reçu par courriel, puis est connectée.
3. L'interface appelle `POST /api/v1/registrations`. Le service relit le formulaire dans Cognito, le valide, crée l'organisation et son administrateur (ou le compte personnel), puis inscrit le rôle et l'organisation dans Cognito. L'appel peut être répété sans créer de doublon.

`GET /api/v1/me` renvoie le profil, ou `404 REGISTRATION_INCOMPLETE` si l'étape 3 n'a pas eu lieu.

## Vérification d'une organisation

Une organisation inscrite est utilisable tout de suite par son équipe. Tant que `organizations.verified_at` est vide, son portail public doit rester fermé. L'équipe DocGix la confirme dans l'écran Organisations (`/api/v1/platform/organizations`).

Un compte personnel créé avec un courriel de `PLATFORM_ADMIN_EMAILS` (en local : `equipe@docgix.test`) devient un compte de l'équipe DocGix, une fois le courriel confirmé. La double authentification y est obligatoire.

## Utilisateurs d'une organisation

Une personne qui en a le droit invite ses collègues (`/api/v1/users`). Cognito envoie un mot de passe provisoire valable 7 jours ; la personne choisit le sien et accepte les conditions à la première connexion. Désactiver un compte ferme ses sessions et le bloque aussitôt. Les droits sont lus en base à chaque appel, pas dans le jeton.

## Groupes et droits

Comme dans BorderBridge, on affecte des menus et des actions à un groupe, puis des personnes au groupe (`/api/v1/groups`, DFD-26). Une personne peut être dans plusieurs groupes : ses droits s'additionnent. `GET /api/v1/me` renvoie `permissions`, dont docgix-ui et docgix-ms-core se servent.

- La liste des droits est dans `Permission.java`. Donner une action donne aussi le menu où elle se trouve. Pour un nouvel écran : ajouter le droit ici, dans `Permission.java` de docgix-ms-core s'il y sert, et ses textes dans docgix-ui.
- Chaque organisation commence avec cinq groupes (`DefaultGroups.java`), qu'elle change à son gré. Celui des administrateurs a toujours tous les droits et ne se supprime pas.
- Personne ne donne ni ne retire un droit qu'il n'a pas, et ne modifie quelqu'un qui a plus de droits que lui. Un administrateur ne peut pas quitter lui-même le groupe des administrateurs.
- Un groupe qui a encore des membres ne se supprime pas.

## Recherche au guichet

`GET /api/v1/organizations?query=` et `/organizations/{id}/people?query=` servent à retrouver l'organisation et le nom d'un déposant. Il faut le droit d'enregistrer un document. Une organisation se cherche avec deux lettres au moins, une personne avec trois. La réponse donne huit résultats au plus, avec le nom et la fonction seulement, jamais la liste du personnel.

## Production

Profil Spring `prod`, PostgreSQL (schéma `identity`, migrations Flyway). Variables obligatoires : `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`, `COGNITO_REGION`, `COGNITO_USER_POOL_ID`, `COGNITO_CLIENT_ID`, `PLATFORM_ADMIN_EMAILS` (courriels séparés par des virgules).

Le rôle AWS du service doit autoriser, sur cet annuaire seulement : `cognito-idp:AdminGetUser`, `AdminUpdateUserAttributes`, `AdminCreateUser`, `AdminDeleteUser`, `AdminDisableUser`, `AdminEnableUser`, `AdminUserGlobalSignOut` et `AdminSetUserMFAPreference`.

`infra/dev/identity` décrit l'annuaire Cognito en Terraform. Il n'a pas encore été appliqué. Le client n'autorise pas un utilisateur à modifier lui-même `custom:role` ni `custom:tenant_id` : garder `write_attributes` tel quel.
