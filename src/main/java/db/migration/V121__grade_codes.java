package db.migration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Grades can be added to a sheet: a grade is now a code of one to three capital letters, not only A, B or C. Every
 * grade column (a column named GRADE or ending in _GRADE) is widened to VARCHAR(20), and the CHECKs holding a grade to
 * A, B or C are dropped (which grades a sheet has is checked by the app against the sheet's grades).
 */
public class V121__grade_codes extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<String[]> checks = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT tc.TABLE_NAME, tc.CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc"
                        + " JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS cc ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA"
                        + " AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME"
                        + " WHERE tc.TABLE_SCHEMA = 'PUBLIC' AND tc.CONSTRAINT_TYPE = 'CHECK'"
                        + " AND UPPER(cc.CHECK_CLAUSE) LIKE '%GRADE%'")) {
            while (rs.next()) {
                checks.add(new String[] { rs.getString(1), rs.getString(2) });
            }
        }
        List<String[]> columns = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT col.TABLE_NAME, col.COLUMN_NAME, col.IS_NULLABLE"
                        + " FROM INFORMATION_SCHEMA.COLUMNS col JOIN INFORMATION_SCHEMA.TABLES t"
                        + " ON t.TABLE_SCHEMA = col.TABLE_SCHEMA AND t.TABLE_NAME = col.TABLE_NAME"
                        + " WHERE col.TABLE_SCHEMA = 'PUBLIC' AND t.TABLE_TYPE = 'BASE TABLE'"
                        + " AND (col.COLUMN_NAME = 'GRADE' OR col.COLUMN_NAME LIKE '%\\_GRADE' ESCAPE '\\')"
                        + " AND col.CHARACTER_MAXIMUM_LENGTH < 20")) {
            while (rs.next()) {
                columns.add(new String[] { rs.getString(1), rs.getString(2), rs.getString(3) });
            }
        }
        try (Statement s = c.createStatement()) {
            for (String[] check : checks) {
                s.execute("ALTER TABLE \"" + check[0] + "\" DROP CONSTRAINT \"" + check[1] + "\"");
            }
            for (String[] col : columns) {
                s.execute("ALTER TABLE \"" + col[0] + "\" ALTER COLUMN \"" + col[1] + "\" SET DATA TYPE VARCHAR(20)");
            }
        }
    }
}
