// Démarre un Cognito simulé sur http://localhost:9229 avec l'annuaire de DocGix.
// Aucun courriel n'est envoyé : le code est toujours 123456.
// Les comptes de test sont gardés dans .cognito/ : supprimer ce dossier repart à zéro.
import { cpSync } from 'node:fs';
import { createRequire } from 'node:module';

process.env.CODE ??= '123456';
cpSync(new URL('seed', import.meta.url), new URL('.cognito', import.meta.url), { recursive: true, force: false });
createRequire(import.meta.url)('cognito-local/lib/bin/start.js');
