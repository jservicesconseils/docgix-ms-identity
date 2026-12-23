create table organizations (
    id           uuid primary key,
    type         varchar(20)  not null check (type in ('COMPANY', 'INSTITUTION', 'ASSOCIATION')),
    name         varchar(200) not null,
    country_code varchar(2)   not null,
    city         varchar(100) not null,
    language     varchar(2)   not null,
    time_zone    varchar(64)  not null,
    -- Le portail public d'une organisation reste fermé tant que l'équipe DocGix
    -- n'a pas vérifié son identité (DFD-109). L'équipe interne travaille sans attendre.
    verified_at  timestamp with time zone,
    -- Compte de l'équipe DocGix qui a vérifié l'organisation.
    verified_by  uuid,
    admin_mfa_required boolean not null default false,
    created_at   timestamp with time zone not null
);

create table accounts (
    id                uuid primary key,
    -- Identifiant Cognito ("sub"). L'unicité empêche deux inscriptions
    -- simultanées de créer deux organisations pour la même personne.
    cognito_sub       varchar(100) not null unique,
    type              varchar(20)  not null,
    organization_id   uuid references organizations (id),
    email             varchar(320) not null,
    full_name         varchar(200) not null,
    job_title         varchar(100),
    phone             varchar(20),
    role              varchar(30)  not null,
    status            varchar(20)  not null check (status in ('INVITED', 'ACTIVE', 'DISABLED')),
    mfa_enabled       boolean      not null default false,
    -- Date du dernier envoi de l'invitation ; vide pour une inscription en ligne.
    invited_at        timestamp with time zone,
    -- Vides tant qu'une personne invitée n'a pas activé son compte.
    terms_version     varchar(20),
    terms_accepted_at timestamp with time zone,
    created_at        timestamp with time zone not null,
    constraint accounts_type_matches_organization check (
        (type = 'ORGANIZATION' and organization_id is not null)
        or (type in ('PERSONAL', 'PLATFORM') and organization_id is null)
    ),
    constraint accounts_active_accepted_terms check (status <> 'ACTIVE' or terms_accepted_at is not null)
);

create index accounts_organization_id_idx on accounts (organization_id);
