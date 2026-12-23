package ca.docgix.identity;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountRole;
import ca.docgix.identity.account.AccountStatus;
import ca.docgix.identity.directory.UserDirectory;
import ca.docgix.identity.directory.UserDirectory.DirectoryUser;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationRepository;
import ca.docgix.identity.organization.OrganizationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Qui a le droit de quoi : membres d'une organisation, console de la plateforme, double authentification. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AccessFlowTest {

    private static final String INVITATION = """
            {"email":"Ama.Kossi@exemple.org","fullName":"Ama Kossi","jobTitle":"Agente","role":"FRONT_DESK"}""";
    private static final String TERMS = """
            {"termsVersion":"v1"}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AccountRepository accounts;
    @Autowired
    private OrganizationRepository organizations;
    @MockitoBean
    private UserDirectory directory;

    private Account admin;
    private Account otherAdmin;
    private Account platform;

    @BeforeEach
    void setUp() {
        accounts.deleteAll();
        organizations.deleteAll();
        admin = organizationAdmin("admin", "Mairie de Novikopé");
        otherAdmin = organizationAdmin("other", "Université du Lac");
        platform = Account.platformAdmin("platform", "equipe@docgix.test", "Équipe", null, "v1", Instant.now());
        platform.setMfaEnabled(true);
        platform = accounts.save(platform);
        when(directory.invite(any(), any(), any(), any())).thenAnswer(call -> UUID.randomUUID().toString());
    }

    // --- Invitations

    @Test
    void invitedPerson_hasNoAccessUntilActivation() throws Exception {
        invite().andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.email").value("ama.kossi@exemple.org"))
                .andExpect(jsonPath("$.invitationExpiresAt").isNotEmpty());
        verify(directory).invite("ama.kossi@exemple.org", "Ama Kossi", AccountRole.FRONT_DESK,
                admin.getOrganization().getId());
        String sub = member().getCognitoSub();

        call(sub, get("/api/v1/me")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITATION_PENDING"));
        call(sub, post("/api/v1/me/activation"), TERMS).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("FRONT_DESK"))
                .andExpect(jsonPath("$.organization.name").value("Mairie de Novikopé"))
                .andExpect(jsonPath("$.organization.timeZone").value("Africa/Lome"));
        call(sub, get("/api/v1/me")).andExpect(status().isOk());
        assertThat(member().getTermsVersion()).isEqualTo("v1");
    }

    @Test
    void expiredInvitation_isRefusedUntilItIsSentAgain() throws Exception {
        invite();
        Account member = member();
        member.renewInvitation(Instant.now().minus(Duration.ofDays(8)));
        accounts.save(member);

        call(member.getCognitoSub(), post("/api/v1/me/activation"), TERMS).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITATION_EXPIRED"));
        call("admin", post("/api/v1/users/{id}/invitation", member.getId())).andExpect(status().isOk());
        verify(directory).resendInvitation("ama.kossi@exemple.org");
        call(member.getCognitoSub(), post("/api/v1/me/activation"), TERMS).andExpect(status().isOk());
        call("admin", post("/api/v1/users/{id}/invitation", member.getId())).andExpect(status().isConflict());
    }

    @Test
    void emailAlreadyUsed_isAConflict() throws Exception {
        invite();
        invite().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLATFORM_ADMIN", "DEPOSITOR"})
    void reservedRole_cannotBeGiven(String role) throws Exception {
        call("admin", post("/api/v1/users"), INVITATION.replace("FRONT_DESK", role))
                .andExpect(status().isBadRequest());
        verify(directory, never()).invite(any(), any(), any(), any());
    }

    // --- Membres

    @Test
    void disabledMember_losesAccessAtOnceAndCanComeBack() throws Exception {
        Account member = activeMember();

        access(member, false).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DISABLED"));
        verify(directory).disable(member.getCognitoSub());
        call(member.getCognitoSub(), get("/api/v1/me")).andExpect(status().isForbidden());

        access(member, true).andExpect(jsonPath("$.status").value("ACTIVE"));
        verify(directory).enable(member.getCognitoSub());
        call(member.getCognitoSub(), get("/api/v1/me")).andExpect(status().isOk());
    }

    @Test
    void disabledInvitation_comesBackAsAnInvitation() throws Exception {
        invite();
        access(member(), false);
        call(member().getCognitoSub(), post("/api/v1/me/activation"), TERMS).andExpect(status().isForbidden());
        access(member(), true).andExpect(jsonPath("$.status").value("INVITED"));
    }

    @Test
    void roleChange_takesEffectWithoutANewToken() throws Exception {
        Account member = activeMember();
        call(member.getCognitoSub(), get("/api/v1/users")).andExpect(status().isForbidden());

        call("admin", put("/api/v1/users/{id}", member.getId()), """
                {"fullName":"Ama Kossi","jobTitle":"Directrice","role":"ORGANIZATION_ADMIN"}""")
                .andExpect(status().isOk());

        verify(directory).update(member.getCognitoSub(), "Ama Kossi", AccountRole.ORGANIZATION_ADMIN);
        call(member.getCognitoSub(), get("/api/v1/users")).andExpect(status().isOk());
    }

    @Test
    void administrator_cannotLockThemselvesOut() throws Exception {
        access(admin, false).andExpect(status().isConflict());
        call("admin", put("/api/v1/users/{id}", admin.getId()), """
                {"fullName":"A","jobTitle":"B","role":"AUDITOR"}""").andExpect(status().isConflict());
        assertThat(accounts.findById(admin.getId()).orElseThrow().getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void anyMember_seesColleagues_butNotTheirDetails() throws Exception {
        Account member = activeMember();
        call(member.getCognitoSub(), get("/api/v1/directory")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].status").isNotEmpty())
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    void anotherOrganization_isInvisible() throws Exception {
        UUID id = otherAdmin.getId();
        call("admin", get("/api/v1/users")).andExpect(jsonPath("$.length()").value(1));
        access(otherAdmin, false).andExpect(status().isNotFound());
        call("admin", post("/api/v1/users/{id}/invitation", id)).andExpect(status().isNotFound());
        call("admin", delete("/api/v1/users/{id}/mfa", id)).andExpect(status().isNotFound());
        call("admin", put("/api/v1/users/{id}", id), """
                {"fullName":"A","jobTitle":"B","role":"AUDITOR"}""").andExpect(status().isNotFound());
        verify(directory, never()).disable(any());
        verify(directory, never()).update(any(), any(), any());
    }

    // --- Double authentification

    @Test
    void adminPolicy_needsOwnSecondFactorFirstThenAppliesToTheOthers() throws Exception {
        String on = "{\"adminMfaRequired\":true}";
        call("admin", put("/api/v1/organization/security"), on).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));

        when(directory.hasMfa("admin")).thenReturn(true);
        call("admin", post("/api/v1/me/mfa")).andExpect(jsonPath("$.mfaEnabled").value(true));
        call("admin", put("/api/v1/organization/security"), on).andExpect(status().isOk());

        Account colleague = accounts.save(Account.organizationAdmin("colleague",
                organizations.findById(admin.getOrganization().getId()).orElseThrow(), "c@exemple.org", "C", "Adjoint",
                "+22890000000", "v1", Instant.now()));
        call("colleague", get("/api/v1/me")).andExpect(jsonPath("$.mfaRequired").value(true));
        call("colleague", get("/api/v1/users")).andExpect(jsonPath("$.code").value("MFA_REQUIRED"));

        call("admin", delete("/api/v1/users/{id}/mfa", colleague.getId())).andExpect(status().isOk());
        verify(directory).resetMfa("colleague");
    }

    // --- Plateforme

    @Test
    void platformTeam_verifiesAnOrganization() throws Exception {
        UUID id = admin.getOrganization().getId();
        call("platform", get("/api/v1/platform/organizations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].contact.email").value("admin@exemple.org"));

        call("platform", put("/api/v1/platform/organizations/{id}/verification", id)).andExpect(status().isNoContent());
        call("admin", get("/api/v1/me")).andExpect(jsonPath("$.organization.verified").value(true));

        call("platform", delete("/api/v1/platform/organizations/{id}/verification", id))
                .andExpect(status().isNoContent());
        call("admin", get("/api/v1/me")).andExpect(jsonPath("$.organization.verified").value(false));
    }

    @Test
    void platformConsole_isClosedToCustomersAndWithoutSecondFactor() throws Exception {
        UUID id = admin.getOrganization().getId();
        call("admin", get("/api/v1/platform/organizations")).andExpect(status().isForbidden());
        call("admin", put("/api/v1/platform/organizations/{id}/verification", id)).andExpect(status().isForbidden());

        platform.setMfaEnabled(false);
        accounts.save(platform);
        call("platform", put("/api/v1/platform/organizations/{id}/verification", id))
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));
        // Et l'équipe DocGix n'entre pas dans la gestion d'une organisation.
        call("platform", get("/api/v1/users")).andExpect(status().isForbidden());
    }

    @Test
    void platformAccess_comesFromTheConfiguredListOnly() throws Exception {
        accounts.delete(platform);
        String draft = """
                {"type":"PERSONAL","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome"}""";
        when(directory.find("team")).thenReturn(new DirectoryUser("Equipe@docgix.test", true, "Équipe", draft));
        call("team", post("/api/v1/registrations")).andExpect(jsonPath("$.role").value("PLATFORM_ADMIN"));

        when(directory.find("fake")).thenReturn(new DirectoryUser("autre@exemple.org", true, "X",
                draft.replace("PERSONAL", "PLATFORM")));
        call("fake", post("/api/v1/registrations")).andExpect(status().isUnprocessableContent());

        when(directory.find("unverified")).thenReturn(new DirectoryUser("equipe@docgix.test", false, "X", draft));
        call("unverified", post("/api/v1/registrations")).andExpect(status().isForbidden());
    }

    private Account organizationAdmin(String sub, String name) {
        Organization organization = organizations.save(new Organization(OrganizationType.INSTITUTION, name, "TG",
                "Novikopé", "fr", "Africa/Lome", Instant.now()));
        return accounts.save(Account.organizationAdmin(sub, organization, sub + "@exemple.org", "Koffi Adzovi",
                "Secrétaire général", "+22890000000", "v1", Instant.now()));
    }

    private ResultActions invite() throws Exception {
        return call("admin", post("/api/v1/users"), INVITATION);
    }

    private Account member() {
        return accounts.findAll().stream().filter(a -> a.getEmail().startsWith("ama")).findFirst().orElseThrow();
    }

    private Account activeMember() throws Exception {
        invite();
        call(member().getCognitoSub(), post("/api/v1/me/activation"), TERMS).andExpect(status().isOk());
        return member();
    }

    private ResultActions access(Account account, boolean enabled) throws Exception {
        return call("admin", put("/api/v1/users/{id}/access", account.getId()), "{\"enabled\":" + enabled + "}");
    }

    private ResultActions call(String sub, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(jwt().jwt(token -> token.subject(sub))));
    }

    private ResultActions call(String sub, MockHttpServletRequestBuilder request, String body) throws Exception {
        return call(sub, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
