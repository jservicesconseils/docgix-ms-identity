package ca.docgix.identity.member;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.account.CurrentAccount;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Les collègues, pour savoir à qui adresser un courrier (docgix-ms-core). Ouvert
 * à tous les membres : ni courriel ni rôle, réservés à {@link MemberController}.
 */
@RestController
@RequestMapping("/api/v1/directory")
public class DirectoryController {

    public record Colleague(UUID id, String fullName, String jobTitle, AccountStatus status) {

        static Colleague from(Account account) {
            return new Colleague(account.getId(), account.getFullName(), account.getJobTitle(), account.getStatus());
        }
    }

    private final MemberService members;
    private final CurrentAccount current;

    public DirectoryController(MemberService members, CurrentAccount current) {
        this.members = members;
        this.current = current;
    }

    @GetMapping
    public List<Colleague> list(@AuthenticationPrincipal Jwt jwt) {
        return members.list(current.organizationMember(jwt)).stream().map(Colleague::from).toList();
    }
}
