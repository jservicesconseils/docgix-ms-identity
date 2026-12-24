package ca.docgix.identity.group;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public record GroupResponse(UUID id, String name, String description, boolean administrators,
                            Set<Permission> permissions, List<UUID> memberIds) {

    static GroupResponse from(Group group, List<UUID> memberIds) {
        return new GroupResponse(group.getId(), group.getName(), group.getDescription(), group.isAdministrators(),
                group.getPermissions(), memberIds);
    }
}
