-- Signer un document (DFD-96). Seule la personne à qui la signature est demandée
-- signe : les groupes qui traitent déjà les documents reçoivent donc ce droit.
insert into group_permissions (group_id, permission)
select group_id, 'inbox.sign' from group_permissions where permission = 'inbox.complete';
