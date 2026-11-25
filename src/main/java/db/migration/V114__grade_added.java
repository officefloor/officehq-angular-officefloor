package db.migration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Grades can be added to a sheet: a code of one to three capital letters, after A, B and C. The
 * columns holding a grade widen to three characters, and the sheet's default grade is no longer
 * held to A, B or C by the schema (the server checks it against the sheet's grades).
 */
public class V114__grade_added extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<String> checks = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT tc.CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc"
                        + " JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS cc ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA"
                        + " AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME"
                        + " WHERE tc.TABLE_NAME = 'SHEET' AND tc.CONSTRAINT_TYPE = 'CHECK'"
                        + " AND UPPER(cc.CHECK_CLAUSE) LIKE '%DEFAULT_GRADE%'")) {
            while (rs.next()) checks.add(rs.getString(1));
        }
        try (Statement s = c.createStatement()) {
            for (String name : checks) s.execute("ALTER TABLE sheet DROP CONSTRAINT \"" + name + "\"");
            s.execute("ALTER TABLE sheet ALTER COLUMN default_grade SET DATA TYPE VARCHAR(3)");
            s.execute("ALTER TABLE person ALTER COLUMN grade SET DATA TYPE VARCHAR(3)");
            s.execute("ALTER TABLE person_grade ALTER COLUMN grade SET DATA TYPE VARCHAR(3)");
            s.execute("ALTER TABLE rate ALTER COLUMN grade SET DATA TYPE VARCHAR(3)");
            s.execute("ALTER TABLE rate_version ALTER COLUMN grade SET DATA TYPE VARCHAR(3)");
            s.execute("CREATE TABLE sheet_grade ("
                    + " id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + " sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),"
                    + " grade VARCHAR(3) NOT NULL,"
                    + " added_by VARCHAR(200) NOT NULL,"
                    + " UNIQUE (sheet_id, grade))");
        }
    }
}
