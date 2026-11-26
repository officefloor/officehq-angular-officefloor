package db.migration;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A claim's status may now be PENDING: a clerk's settle of a claim whose due is above the clerk limit waits
 * there for a steward to approve (SETTLED) or reject (back to OPEN) it. The status check was declared
 * unnamed, so it is found by its clause and replaced.
 */
public class V27__claim_pending extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        List<String> names = new ArrayList<>();
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT tc.CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc "
                        + "JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS cc ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA "
                        + "AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME "
                        + "WHERE tc.TABLE_NAME = 'CLAIM' AND tc.CONSTRAINT_TYPE = 'CHECK' "
                        + "AND cc.CHECK_CLAUSE LIKE '%''SETTLED''%'")) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        try (Statement s = context.getConnection().createStatement()) {
            for (String name : names) {
                s.execute("ALTER TABLE claim DROP CONSTRAINT \"" + name + "\"");
            }
            s.execute("ALTER TABLE claim ADD CONSTRAINT claim_status_check "
                    + "CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'))");
        }
    }
}
