package db.migration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Grades can be added to a sheet: a sheet's own grades (codes of one to three capital letters) in the order they were
 * added, after the grades every sheet has (A, B and C). A grade column then holds any code of up to three letters, so the
 * checks that held it to A, B or C are dropped and the columns widened.
 */
public class V100__sheet_grade extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<String> narrow = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT table_name FROM information_schema.columns WHERE table_schema = SCHEMA()"
                        + " AND column_name = 'GRADE' AND character_maximum_length < 3")) {
            while (rs.next()) narrow.add(rs.getString(1));
        }
        List<String[]> drops = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT tc.table_name, tc.constraint_name, cc.check_clause"
                        + " FROM information_schema.table_constraints tc JOIN information_schema.check_constraints cc"
                        + " ON cc.constraint_schema = tc.constraint_schema AND cc.constraint_name = tc.constraint_name"
                        + " WHERE tc.constraint_type = 'CHECK' AND tc.table_schema = SCHEMA()")) {
            while (rs.next()) {
                String table = rs.getString(1);
                String clause = rs.getString(3);
                if (clause != null && clause.toUpperCase().contains("GRADE") && clause.contains("'C'")) {
                    drops.add(new String[] { table, rs.getString(2) });
                }
            }
        }
        try (Statement s = c.createStatement()) {
            for (String[] d : drops) {
                s.execute("ALTER TABLE " + d[0] + " DROP CONSTRAINT \"" + d[1] + "\"");
            }
            for (String t : narrow) {
                s.execute("ALTER TABLE " + t + " ALTER COLUMN grade SET DATA TYPE VARCHAR(3)");
            }
            s.execute("CREATE TABLE sheet_grade ("
                    + " sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,"
                    + " grade VARCHAR(3) NOT NULL,"
                    + " position INT NOT NULL,"
                    + " PRIMARY KEY (sheet_id, grade))");
        }
    }
}
