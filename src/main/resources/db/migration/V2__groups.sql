-- Les droits passent par des groupes : on affecte des menus et des actions à un
-- groupe, puis des personnes au groupe (DFD-26). Ils remplacent le rôle unique.
create table access_groups (
    id              uuid primary key,
    organization_id uuid         not null references organizations (id) on delete cascade,
    name            varchar(100) not null,
    description     varchar(300),
    -- Le groupe qui a tous les droits. Un par organisation ; il ne se supprime pas.
    administrators  boolean      not null default false,
    created_at      timestamp with time zone not null,
    constraint access_groups_name_unique unique (organization_id, name)
);

create table group_permissions (
    group_id   uuid        not null references access_groups (id) on delete cascade,
    permission varchar(50) not null,
    primary key (group_id, permission)
);

create table account_groups (
    account_id uuid not null references accounts (id) on delete cascade,
    group_id   uuid not null references access_groups (id),
    primary key (account_id, group_id)
);

create index account_groups_group_id_idx on account_groups (group_id);

-- Les organisations déjà inscrites reçoivent les groupes de DefaultGroups.java.
create table default_groups (
    code            varchar(20) primary key,
    name_fr         varchar(100) not null,
    name_en         varchar(100) not null,
    description_fr  varchar(300) not null,
    description_en  varchar(300) not null
);

insert into default_groups values
    ('ADMIN', 'Administrateurs', 'Administrators', 'Tous les menus et toutes les actions', 'Every menu and every action'),
    ('FRONT_DESK', 'Guichet', 'Front desk', 'Enregistrer, numériser, classer et transmettre', 'Register, scan, classify and forward'),
    ('SUPERVISOR', 'Supervision', 'Supervision', 'Suivre et corriger tout le registre', 'Follow and correct the whole register'),
    ('AUDITOR', 'Audit', 'Audit', 'Consulter le registre sans rien changer', 'Read the register without changing anything'),
    ('AGENT', 'Traitement des documents', 'Document processing', 'Traiter les documents reçus', 'Process the documents received');

insert into access_groups (id, organization_id, name, description, administrators, created_at)
select gen_random_uuid(), o.id,
       case when o.language = 'fr' then g.name_fr else g.name_en end,
       case when o.language = 'fr' then g.description_fr else g.description_en end,
       g.code = 'ADMIN', o.created_at
from organizations o cross join default_groups g;

insert into group_permissions (group_id, permission)
select a.id, p.permission
from access_groups a
join default_groups g on a.name in (g.name_fr, g.name_en)
join (values
    ('AUDITOR', 'registry.read'),
    ('AGENT', 'inbox.complete'), ('AGENT', 'inbox.assign'), ('AGENT', 'inbox.forward'),
    ('DESK', 'inbox.complete'), ('DESK', 'inbox.assign'), ('DESK', 'inbox.forward'),
    ('DESK', 'front-desk.register'), ('DESK', 'front-desk.receipt'),
    ('DESK', 'registry.read'), ('DESK', 'registry.classify'), ('DESK', 'registry.forward'), ('DESK', 'registry.move'),
    ('DESK', 'scan.add')
) as p (code, permission)
    on p.code = case when g.code in ('FRONT_DESK', 'SUPERVISOR') then 'DESK' else g.code end;

insert into account_groups (account_id, group_id)
select c.id, a.id
from accounts c
join access_groups a on a.organization_id = c.organization_id
join default_groups g on a.name in (g.name_fr, g.name_en)
where g.code = case c.role
    when 'ORGANIZATION_ADMIN' then 'ADMIN'
    when 'FRONT_DESK' then 'FRONT_DESK'
    when 'SUPERVISOR' then 'SUPERVISOR'
    when 'AUDITOR' then 'AUDITOR'
    else 'AGENT' end;

drop table default_groups;

-- Le rôle ne dit plus que la nature du compte.
update accounts set role = 'MEMBER' where type = 'ORGANIZATION' and role <> 'ORGANIZATION_ADMIN';
