package ca.docgix.identity.member;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

/** Corps des demandes sur les membres. */
public final class MemberRequest {

    private MemberRequest() {
    }

    public record Invite(@NotBlank @Email @Size(max = 320) String email, @NotBlank @Size(max = 200) String fullName,
                         @NotBlank @Size(max = 100) String jobTitle, @NotEmpty Set<@NotNull UUID> groupIds) {
    }

    public record Update(@NotBlank @Size(max = 200) String fullName, @NotBlank @Size(max = 100) String jobTitle,
                         @NotEmpty Set<@NotNull UUID> groupIds) {
    }

    public record Access(@NotNull Boolean enabled) {
    }
}
