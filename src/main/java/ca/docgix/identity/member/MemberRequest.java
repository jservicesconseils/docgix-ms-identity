package ca.docgix.identity.member;

import ca.docgix.identity.account.AccountRole;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corps des demandes sur les membres. */
public final class MemberRequest {

    private MemberRequest() {
    }

    public record Invite(@NotBlank @Email @Size(max = 320) String email, @NotBlank @Size(max = 200) String fullName,
                         @NotBlank @Size(max = 100) String jobTitle, @NotNull AccountRole role) {

        @AssertTrue(message = "rôle réservé")
        public boolean isRoleAllowed() {
            return role == null || role.isOrganizationRole();
        }
    }

    public record Update(@NotBlank @Size(max = 200) String fullName, @NotBlank @Size(max = 100) String jobTitle,
                         @NotNull AccountRole role) {

        @AssertTrue(message = "rôle réservé")
        public boolean isRoleAllowed() {
            return role == null || role.isOrganizationRole();
        }
    }

    public record Access(@NotNull Boolean enabled) {
    }
}
