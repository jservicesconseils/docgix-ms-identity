package ca.docgix.identity.group;

import org.flywaydb.core.Flyway;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Les comptes d'avant les groupes gardent leurs droits. */
class GroupMigrationTest {

    @Test
    void oldRoles_becomeGroups() {
        JdbcDataSource database = new JdbcDataSource();
        database.setURL("jdbc:h2:mem:groups;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        Flyway.configure().dataSource(database).target("1").load().migrate();
        JdbcClient sql = JdbcClient.create(database);
        UUID organization = UUID.randomUUID();
        sql.sql("""
                insert into organizations (id, type, name, country_code, city, language, time_zone, created_at)
                values (?, 'COMPANY', 'Transit', 'TG', 'Lomé', 'fr', 'Africa/Lome', now())""")
                .param(organization).update();
        for (String role : List.of("ORGANIZATION_ADMIN", "FRONT_DESK", "AUDITOR", "APPROVER", "DEPOSITOR")) {
            boolean personal = role.equals("DEPOSITOR");
            sql.sql("""
                    insert into accounts (id, cognito_sub, type, organization_id, email, full_name, role, status,
                                          terms_accepted_at, created_at)
                    values (?, ?, ?, ?, 'a@b.c', 'X', ?, 'ACTIVE', now(), now())""")
                    .params(UUID.randomUUID(), role, personal ? "PERSONAL" : "ORGANIZATION",
                            personal ? null : organization, role).update();
        }

        Flyway.configure().dataSource(database).load().migrate();

        assertThat(groupOf(sql, "ORGANIZATION_ADMIN")).containsExactly("Administrateurs");
        assertThat(groupOf(sql, "FRONT_DESK")).containsExactly("Guichet");
        assertThat(groupOf(sql, "AUDITOR")).containsExactly("Audit");
        assertThat(groupOf(sql, "APPROVER")).containsExactly("Traitement des documents");
        assertThat(groupOf(sql, "DEPOSITOR")).isEmpty();
        assertThat(sql.sql("select distinct role from accounts").query(String.class).set())
                .isEqualTo(Set.of("ORGANIZATION_ADMIN", "MEMBER", "DEPOSITOR"));
        // Toutes les clés écrites par la migration existent encore dans le code.
        List<String> desk = sql.sql("""
                select permission from group_permissions p join access_groups g on g.id = p.group_id
                where g.name = 'Guichet'""").query(String.class).list();
        assertThat(desk.stream().map(Permission::of)).hasSize(11).contains(Permission.INBOX_SIGN);
        assertThat(statistics(sql, "Supervision")).containsExactly("statistics.people", "statistics.read");
        assertThat(statistics(sql, "Audit")).containsExactly("statistics.read");
        assertThat(statistics(sql, "Guichet")).isEmpty();
    }

    private static List<String> statistics(JdbcClient sql, String group) {
        return sql.sql("""
                select permission from group_permissions p join access_groups g on g.id = p.group_id
                where g.name = ? and permission like 'statistics.%' order by permission""")
                .param(group).query(String.class).list();
    }

    private static List<String> groupOf(JdbcClient sql, String role) {
        return sql.sql("""
                select g.name from access_groups g join account_groups m on m.group_id = g.id
                join accounts a on a.id = m.account_id where a.cognito_sub = ?""")
                .param(role).query(String.class).list();
    }
}
