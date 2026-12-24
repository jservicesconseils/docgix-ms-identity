package ca.docgix.identity.member;

import ca.docgix.identity.account.CurrentAccount;
import ca.docgix.identity.group.Permission;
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

import java.util.List;
import java.util.UUID;

/** Selon les droits de l'appelant, et toujours limité à son organisation. */
@RestController
@RequestMapping("/api/v1/users")
public class MemberController {

    private final MemberService members;
    private final CurrentAccount current;

    public MemberController(MemberService members, CurrentAccount current) {
        this.members = members;
        this.current = current;
    }

    @GetMapping
    public List<MemberResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return members.list(current.withAny(jwt, Permission.USERS_READ)).stream().map(MemberResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse invite(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MemberRequest.Invite request) {
        return MemberResponse.from(members.invite(current.withAny(jwt, Permission.USERS_INVITE), request));
    }

    @PostMapping("/{id}/invitation")
    public MemberResponse resendInvitation(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return MemberResponse.from(members.resendInvitation(current.withAny(jwt, Permission.USERS_INVITE), id));
    }

    @PutMapping("/{id}")
    public MemberResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                 @Valid @RequestBody MemberRequest.Update request) {
        return MemberResponse.from(members.update(current.withAny(jwt, Permission.USERS_UPDATE), id, request));
    }

    @PutMapping("/{id}/access")
    public MemberResponse setAccess(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                    @Valid @RequestBody MemberRequest.Access request) {
        return MemberResponse.from(members.setAccess(current.withAny(jwt, Permission.USERS_ACCESS), id, request.enabled()));
    }

    @DeleteMapping("/{id}/mfa")
    public MemberResponse resetMfa(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return MemberResponse.from(members.resetMfa(current.withAny(jwt, Permission.USERS_ACCESS), id));
    }
}
