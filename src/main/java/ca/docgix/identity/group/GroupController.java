package ca.docgix.identity.group;

import ca.docgix.identity.account.CurrentAccount;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Les groupes et leurs droits (DFD-26), toujours limités à l'organisation de l'appelant. */
@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {

    public record PermissionResponse(Permission key, Menu menu, boolean opensMenu) {

        static PermissionResponse from(Permission permission) {
            return new PermissionResponse(permission, permission.getMenu(), permission.isOpensMenu());
        }
    }

    private final GroupService groups;
    private final CurrentAccount current;

    public GroupController(GroupService groups, CurrentAccount current) {
        this.groups = groups;
        this.current = current;
    }

    /** Aussi pour l'écran des utilisateurs, où l'on choisit les groupes d'une personne. */
    @GetMapping
    public List<GroupResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return groups.list(current.withAny(jwt, Permission.GROUPS_READ, Permission.USERS_READ));
    }

    /** Tout ce qu'on peut affecter à un groupe, dans l'ordre des menus. */
    @GetMapping("/permissions")
    public List<PermissionResponse> permissions(@AuthenticationPrincipal Jwt jwt) {
        current.withAny(jwt, Permission.GROUPS_READ);
        return Arrays.stream(Permission.values()).map(PermissionResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GroupRequest request) {
        return groups.create(current.withAny(jwt, Permission.GROUPS_CREATE), request);
    }

    @PutMapping("/{id}")
    public GroupResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                @Valid @RequestBody GroupRequest request) {
        return groups.update(current.withAny(jwt, Permission.GROUPS_UPDATE), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        groups.delete(current.withAny(jwt, Permission.GROUPS_DELETE), id);
    }
}
