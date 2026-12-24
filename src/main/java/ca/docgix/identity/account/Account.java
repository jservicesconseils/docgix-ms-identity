package ca.docgix.identity.account;

import ca.docgix.identity.common.ApiException;
import ca.docgix.identity.group.Group;
import ca.docgix.identity.group.Permission;
import ca.docgix.identity.organization.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Le compte d'une personne. Le mot de passe n'est jamais ici : Cognito s'en charge. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String cognitoSub;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountType type;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String fullName;

    private String jobTitle;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountRole role;

    /** Vide pour un compte personnel ou de l'équipe DocGix. */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "account_groups", joinColumns = @JoinColumn(name = "account_id"),
            inverseJoinColumns = @JoinColumn(name = "group_id"))
    private Set<Group> groups = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Column(nullable = false)
    private boolean mfaEnabled;

    private Instant invitedAt;

    private String termsVersion;

    private Instant termsAcceptedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
    }

    private Account(String cognitoSub, AccountType type, AccountRole role, Organization organization, String email,
                    String fullName, String jobTitle, String phone, String termsVersion, Instant now) {
        this.id = UUID.randomUUID();
        this.cognitoSub = cognitoSub;
        this.type = type;
        this.role = role;
        this.organization = organization;
        this.email = email;
        this.fullName = fullName;
        this.jobTitle = jobTitle;
        this.phone = phone;
        this.createdAt = now;
        if (termsVersion == null) {
            this.status = AccountStatus.INVITED;
            this.invitedAt = now;
        } else {
            activate(termsVersion, now);
        }
    }

    public static Account organizationAdmin(String cognitoSub, Organization organization, Group administrators,
                                            String email, String fullName, String jobTitle, String phone,
                                            String termsVersion, Instant now) {
        Account account = new Account(cognitoSub, AccountType.ORGANIZATION, AccountRole.MEMBER, organization, email,
                fullName, jobTitle, phone, termsVersion, now);
        account.setGroups(Set.of(administrators));
        return account;
    }

    public static Account personal(String cognitoSub, String email, String fullName, String phone,
                                   String termsVersion, Instant now) {
        return new Account(cognitoSub, AccountType.PERSONAL, AccountRole.DEPOSITOR, null, email,
                fullName, null, phone, termsVersion, now);
    }

    /** Membre invité par un administrateur : inactif jusqu'à ce qu'il accepte les conditions. */
    public static Account invited(String cognitoSub, Organization organization, String email, String fullName,
                                  String jobTitle, Collection<Group> groups, Instant now) {
        Account account = new Account(cognitoSub, AccountType.ORGANIZATION, AccountRole.MEMBER, organization, email,
                fullName, jobTitle, null, null, now);
        account.setGroups(groups);
        return account;
    }

    public static Account platformAdmin(String cognitoSub, String email, String fullName, String phone,
                                        String termsVersion, Instant now) {
        return new Account(cognitoSub, AccountType.PLATFORM, AccountRole.PLATFORM_ADMIN, null, email,
                fullName, null, phone, termsVersion, now);
    }

    public final void activate(String termsVersion, Instant now) {
        this.status = AccountStatus.ACTIVE;
        this.termsVersion = termsVersion;
        this.termsAcceptedAt = now;
    }

    public void renewInvitation(Instant now) {
        this.invitedAt = now;
    }

    public void update(String fullName, String jobTitle) {
        this.fullName = fullName;
        this.jobTitle = jobTitle;
    }

    public final void setGroups(Collection<Group> groups) {
        this.groups.retainAll(groups);
        this.groups.addAll(groups);
        this.role = roleIn(groups);
    }

    public static AccountRole roleIn(Collection<Group> groups) {
        return groups.stream().anyMatch(Group::isAdministrators) ? AccountRole.ORGANIZATION_ADMIN : AccountRole.MEMBER;
    }

    public Set<Group> getGroups() {
        return Set.copyOf(groups);
    }

    /** Les droits de tous ses groupes réunis. */
    public Set<Permission> getPermissions() {
        Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        groups.forEach(group -> permissions.addAll(group.getPermissions()));
        return permissions;
    }

    /** Refuse de toucher à un groupe qui donne plus de droits que l'on n'en a soi-même. */
    public void requireRightsOver(Group group) {
        boolean allowed = group.isAdministrators()
                ? role == AccountRole.ORGANIZATION_ADMIN
                : getPermissions().containsAll(group.getPermissions());
        if (!allowed) {
            throw ApiException.beyondOwnRights();
        }
    }

    public void disable() {
        this.status = AccountStatus.DISABLED;
    }

    /** Une personne désactivée avant d'avoir répondu à son invitation redevient invitée. */
    public void enable() {
        this.status = termsAcceptedAt == null ? AccountStatus.INVITED : AccountStatus.ACTIVE;
    }

    public void setMfaEnabled(boolean mfaEnabled) {
        this.mfaEnabled = mfaEnabled;
    }

    /** L'équipe DocGix toujours ; les administrateurs d'une organisation si elle l'a décidé (DFD-22). */
    public boolean isMfaRequired() {
        return role == AccountRole.PLATFORM_ADMIN
                || (role == AccountRole.ORGANIZATION_ADMIN && organization.isAdminMfaRequired());
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public String getCognitoSub() {
        return cognitoSub;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public Instant getInvitedAt() {
        return invitedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public UUID getId() {
        return id;
    }

    public AccountType getType() {
        return type;
    }

    public Organization getOrganization() {
        return organization;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public String getPhone() {
        return phone;
    }

    public AccountRole getRole() {
        return role;
    }

    public String getTermsVersion() {
        return termsVersion;
    }
}
