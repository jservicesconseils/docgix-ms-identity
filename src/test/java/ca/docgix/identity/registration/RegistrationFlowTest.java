package ca.docgix.identity.registration;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountRole;
import ca.docgix.identity.directory.UserDirectory;
import ca.docgix.identity.directory.UserDirectory.DirectoryUser;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le parcours complet, de l'API à la base (migrations comprises). Seul Cognito est simulé. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class RegistrationFlowTest {

    private static final String ORGANIZATION = """
            {"type":"ORGANIZATION","phone":"+22890000000","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome",
             "jobTitle":"Secrétaire général",
             "organization":{"type":"INSTITUTION","name":"Mairie de Novikopé","countryCode":"TG","city":"Novikopé"}}""";
    private static final String PERSONAL = """
            {"type":"PERSONAL","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome"}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AccountRepository accounts;
    @Autowired
    private OrganizationRepository organizations;
    @MockitoBean
    private UserDirectory directory;

    private String sub;

    @BeforeEach
    void setUp() {
        accounts.deleteAll();
        organizations.deleteAll();
        sub = UUID.randomUUID().toString();
    }

    @Test
    void organization_isCreatedWithItsFirstAdministrator() throws Exception {
        directoryHolds(true, ORGANIZATION);

        mvc.perform(as(post("/api/v1/registrations")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ORGANIZATION"))
                .andExpect(jsonPath("$.role").value("ORGANIZATION_ADMIN"))
                .andExpect(jsonPath("$.organization.name").value("Mairie de Novikopé"))
                .andExpect(jsonPath("$.organization.verified").value(false));

        Organization organization = organizations.findAll().getFirst();
        assertThat(organization.getTimeZone()).isEqualTo("Africa/Lome");
        verify(directory).assignAccess(sub, AccountRole.ORGANIZATION_ADMIN, organization.getId());

        mvc.perform(as(get("/api/v1/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Koffi Adzovi"))
                .andExpect(jsonPath("$.organization.id").value(organization.getId().toString()));
    }

    @Test
    void personalAccount_hasNoOrganization() throws Exception {
        directoryHolds(true, PERSONAL);

        mvc.perform(as(post("/api/v1/registrations")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DEPOSITOR"))
                .andExpect(jsonPath("$.organization").isEmpty());

        assertThat(organizations.count()).isZero();
        verify(directory).assignAccess(eq(sub), eq(AccountRole.DEPOSITOR), isNull());
    }

    @Test
    void callingTwice_doesNotCreateASecondOrganization() throws Exception {
        directoryHolds(true, ORGANIZATION);

        mvc.perform(as(post("/api/v1/registrations"))).andExpect(status().isCreated());
        mvc.perform(as(post("/api/v1/registrations"))).andExpect(status().isOk());

        assertThat(organizations.count()).isEqualTo(1);
        verify(directory, times(1)).assignAccess(any(), any(), any());
    }

    @Test
    void unverifiedEmail_givesNoAccess() throws Exception {
        directoryHolds(false, ORGANIZATION);

        mvc.perform(as(post("/api/v1/registrations")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        assertThat(accounts.count()).isZero();
    }

    @Test
    void directoryFailure_leavesNothingBehind() {
        directoryHolds(true, ORGANIZATION);
        doThrow(new IllegalStateException("Cognito indisponible")).when(directory).assignAccess(any(), any(), any());

        assertThatThrownBy(() -> mvc.perform(as(post("/api/v1/registrations"))));

        assertThat(accounts.count()).isZero();
        assertThat(organizations.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "pas du json",
            "{}",
            // organisation absente
            """
            {"type":"ORGANIZATION","phone":"+22890000000","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome","jobTitle":"DG"}""",
            // pays inconnu
            """
            {"type":"ORGANIZATION","phone":"+22890000000","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome","jobTitle":"DG",
             "organization":{"type":"COMPANY","name":"A","countryCode":"XX","city":"B"}}""",
            // téléphone invalide
            """
            {"type":"PERSONAL","phone":"90 00","termsVersion":"v1","language":"fr","timeZone":"Africa/Lome"}""",
            // conditions non acceptées
            """
            {"type":"PERSONAL","language":"fr","timeZone":"Africa/Lome"}""",
            // fuseau inconnu
            """
            {"type":"PERSONAL","termsVersion":"v1","language":"fr","timeZone":"Lune/Mer"}"""
    })
    void invalidForm_isRejected(String draft) throws Exception {
        directoryHolds(true, draft);

        mvc.perform(as(post("/api/v1/registrations")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_REGISTRATION"));

        assertThat(accounts.count()).isZero();
        verify(directory, never()).assignAccess(any(), any(), any());
    }

    @Test
    void me_beforeRegistration_saysItIsIncomplete() throws Exception {
        mvc.perform(as(get("/api/v1/me")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REGISTRATION_INCOMPLETE"));
    }

    @Test
    void disabledAccount_isRefusedEvenWithAValidToken() throws Exception {
        directoryHolds(true, PERSONAL);
        mvc.perform(as(post("/api/v1/registrations"))).andExpect(status().isCreated());
        Account account = accounts.findByCognitoSub(sub).orElseThrow();
        account.disable();
        accounts.save(account);

        mvc.perform(as(get("/api/v1/me")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
        mvc.perform(as(post("/api/v1/registrations"))).andExpect(status().isForbidden());
    }

    @Test
    void withoutToken_everythingIsClosedExceptHealth() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/registrations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private void directoryHolds(boolean emailVerified, String draft) {
        when(directory.find(sub)).thenReturn(
                new DirectoryUser("k.adzovi@exemple.org", emailVerified, "Koffi Adzovi", draft));
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(sub)));
    }
}
