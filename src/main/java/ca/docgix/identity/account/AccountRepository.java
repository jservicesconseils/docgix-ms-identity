package ca.docgix.identity.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByCognitoSub(String cognitoSub);

    /** Toujours chercher un membre avec son organisation : un identifiant deviné ne doit rien donner. */
    Optional<Account> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<Account> findByOrganizationIdOrderByFullName(UUID organizationId);

    List<Account> findByRoleOrderByCreatedAt(AccountRole role);

    boolean existsByEmailIgnoreCase(String email);
}
