package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Grades can be added to a sheet: a code of one to three capital letters, beside A, B and C which
 * every sheet has. The grade columns that held one letter of A, B or C now hold any such code, so
 * their checks are dropped and they are widened.
 */
public class V106__grade_added extends BaseJavaMigration {

    private static final List<String> TABLES = List.of("PERSON", "RATE", "PERSON_GRADE", "PERSON_GRADE_LOG",
            "RATE_LOG", "RATE_VERSION");

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        List<String[]> checks = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT tc.TABLE_NAME, tc.CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc"
                        + " JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS cc ON cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME"
                        + " AND cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA"
                        + " WHERE tc.CONSTRAINT_TYPE = 'CHECK' AND tc.TABLE_SCHEMA = SCHEMA()"
                        + " AND UPPER(cc.CHECK_CLAUSE) LIKE '%GRADE%'");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) checks.add(new String[] { rs.getString(1), rs.getString(2) });
        }
        for (String[] c : checks) {
            if (!TABLES.contains(c[0])) continue;
            exec(con, "ALTER TABLE " + c[0] + " DROP CONSTRAINT \"" + c[1] + "\"");
        }
        for (String table : TABLES) {
            exec(con, "ALTER TABLE " + table + " ALTER COLUMN grade VARCHAR(3) NOT NULL");
            exec(con, "UPDATE " + table + " SET grade = TRIM(grade)");
        }
        exec(con, "CREATE TABLE grade ("
                + " sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),"
                + " grade VARCHAR(3) NOT NULL,"
                + " position BIGINT NOT NULL,"
                + " added_by VARCHAR(200) NOT NULL,"
                + " added_on DATE,"
                + " PRIMARY KEY (sheet_id, grade))");
    }

    private static void exec(Connection con, String sql) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.execute();
        }
    }
}
