-- Le tableau de bord statistique. Le temps passé par chaque employé a son propre
-- droit. Le groupe des administrateurs les a tous sans qu'on les écrive ici.
insert into group_permissions (group_id, permission)
select g.id, p.permission
from access_groups g
join (values
    ('Supervision', 'statistics.read'), ('Supervision', 'statistics.people'),
    ('Audit', 'statistics.read')
) as p (name, permission) on p.name = g.name
where not g.administrators;
