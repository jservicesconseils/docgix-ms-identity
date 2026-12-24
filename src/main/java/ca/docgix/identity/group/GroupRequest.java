package ca.docgix.identity.group;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

/** Un groupe tel qu'il doit être après l'enregistrement : {@code memberIds} remplace la liste des membres. */
public record GroupRequest(@NotBlank @Size(max = 100) String name, @Size(max = 300) String description,
                           @NotNull Set<@NotNull Permission> permissions, @NotNull Set<@NotNull UUID> memberIds) {
}
