package ca.docgix.identity.registration;

import ca.docgix.identity.account.Account;
import ca.docgix.identity.account.AccountRepository;
import ca.docgix.identity.account.AccountType;
import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.directory.UserDirectory;
import ca.docgix.identity.directory.UserDirectory.DirectoryUser;
import ca.docgix.identity.group.DefaultGroups;
import ca.docgix.identity.organization.Organization;
import ca.docgix.identity.organization.OrganizationRepository;
import ca.docgix.identity.platform.PlatformProperties;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Termine une inscription : crée l'organisation et son premier administrateur, ou un compte personnel. */
@Service
public class RegistrationService {

    private final AccountRepository accounts;
    private final OrganizationRepository organizations;
    private final DefaultGroups defaultGroups;
    private final UserDirectory directory;
    private final Validator validator;
    private final JsonMapper jsonMapper;
    private final PlatformProperties platform;

    public RegistrationService(AccountRepository accounts, OrganizationRepository organizations,
                               DefaultGroups defaultGroups, UserDirectory directory, Validator validator,
                               JsonMapper jsonMapper, PlatformProperties platform) {
        this.accounts = accounts;
        this.organizations = organizations;
        this.defaultGroups = defaultGroups;
        this.directory = directory;
        this.validator = validator;
        this.jsonMapper = jsonMapper;
        this.platform = platform;
    }

    public Optional<Account> findExisting(String sub) {
        return accounts.findByCognitoSub(sub);
    }

    /**
     * L'écriture dans Cognito vient en dernier, dans la transaction : si elle
     * échoue, rien n'est gardé en base et la personne peut recommencer.
     */
    @Transactional
    public Account register(String sub) {
        DirectoryUser user = directory.find(sub);
        if (!user.emailVerified()) {
            throw ApiException.emailNotVerified();
        }
        if (user.name() == null || user.name().isBlank() || user.name().length() > 200) {
            throw ApiException.invalidRegistration("nom manquant ou trop long");
        }

        SignupDraft draft = parse(user.signupDraft());
        Account account = accounts.saveAndFlush(createAccount(sub, user, draft));

        UUID organizationId = account.getOrganization() == null ? null : account.getOrganization().getId();
        directory.assignAccess(sub, account.getRole(), organizationId);
        return account;
    }

    private Account createAccount(String sub, DirectoryUser user, SignupDraft draft) {
        Instant now = Instant.now();
        String name = user.name().trim();

        if (platform.isAdmin(user.email())) {
            return Account.platformAdmin(sub, user.email(), name, draft.phone(), draft.termsVersion(), now);
        }
        if (draft.type() == AccountType.PERSONAL) {
            return Account.personal(sub, user.email(), name, draft.phone(), draft.termsVersion(), now);
        }

        SignupDraft.OrganizationDraft org = draft.organization();
        Organization organization = organizations.save(new Organization(org.type(), org.name().trim(),
                org.countryCode(), org.city().trim(), draft.language(), draft.timeZone(), now));
        return Account.organizationAdmin(sub, organization, defaultGroups.create(organization), user.email(), name,
                draft.jobTitle().trim(), draft.phone(), draft.termsVersion(), now);
    }

    private SignupDraft parse(String json) {
        if (json == null || json.isBlank()) {
            throw ApiException.invalidRegistration("formulaire d'inscription absent");
        }
        SignupDraft draft;
        try {
            draft = jsonMapper.readValue(json, SignupDraft.class);
        } catch (JacksonException e) {
            throw ApiException.invalidRegistration("formulaire d'inscription illisible");
        }
        Set<ConstraintViolation<SignupDraft>> violations = validator.validate(draft);
        if (!violations.isEmpty()) {
            ConstraintViolation<SignupDraft> first = violations.iterator().next();
            throw ApiException.invalidRegistration(first.getPropertyPath() + " : " + first.getMessage());
        }
        return draft;
    }
}
