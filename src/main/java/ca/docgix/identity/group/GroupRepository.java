package ca.docgix.identity.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupRepository extends JpaRepository<Group, UUID> {

    List<Group> findByOrganizationIdOrderByName(UUID organizationId);

    /** Toujours chercher avec l'organisation : un identifiant deviné ne doit rien donner. */
    Optional<Group> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<Group> findByIdInAndOrganizationId(Collection<UUID> ids, UUID organizationId);
}
