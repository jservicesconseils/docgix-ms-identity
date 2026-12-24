package ca.docgix.identity.group;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Un groupe d'une organisation : les menus et les actions qu'il ouvre à ses membres. */
@Entity
@Table(name = "access_groups")
public class Group {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID organizationId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false, updatable = false)
    private boolean administrators;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "group_permissions", joinColumns = @JoinColumn(name = "group_id"))
    @Column(name = "permission", nullable = false)
    private Set<Permission> permissions = new HashSet<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Group() {
    }

    private Group(UUID organizationId, String name, String description, boolean administrators,
                  Collection<Permission> permissions) {
        this.id = UUID.randomUUID();
        this.organizationId = organizationId;
        this.administrators = administrators;
        this.createdAt = Instant.now();
        update(name, description, permissions);
    }

    public static Group of(UUID organizationId, String name, String description,
                           Collection<Permission> permissions) {
        return new Group(organizationId, name, description, false, permissions);
    }

    public static Group administrators(UUID organizationId, String name, String description) {
        return new Group(organizationId, name, description, true, Set.of());
    }

    /** Les droits des administrateurs ne se règlent pas : ce groupe les a tous, même ceux ajoutés plus tard. */
    public final void update(String name, String description, Collection<Permission> permissions) {
        this.name = name;
        this.description = description;
        if (!administrators) {
            this.permissions.retainAll(Permission.withMenus(permissions));
            this.permissions.addAll(Permission.withMenus(permissions));
        }
    }

    public Set<Permission> getPermissions() {
        if (administrators) {
            return EnumSet.allOf(Permission.class);
        }
        return permissions.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(permissions);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isAdministrators() {
        return administrators;
    }

    /** Un compte garde ses groupes dans un ensemble : deux copies de la même ligne doivent être égales. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Group group && id.equals(group.getId());
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
