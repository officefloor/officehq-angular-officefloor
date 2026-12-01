package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A grade's rate is a percent from 0.00 up to 99999.99 (it may be above 100). The rate's own check (0 to 100),
 * created without a name, is found from the schema and dropped; the rate columns are widened to hold it.
 */
public class V84__rate_above_hundred extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        List<String> checks = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT constraint_name FROM information_schema.table_constraints "
                        + "WHERE table_name = 'RATE' AND constraint_type = 'CHECK'");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                checks.add(rs.getString(1));
            }
        }
        try (Statement st = con.createStatement()) {
            for (String check : checks) {
                st.execute("ALTER TABLE rate DROP CONSTRAINT \"" + check + "\"");
            }
            st.execute("ALTER TABLE rate ALTER COLUMN rate SET DATA TYPE DECIMAL(7, 2)");
            st.execute("ALTER TABLE rate ALTER COLUMN rate SET NOT NULL");
            st.execute("ALTER TABLE rate ADD CONSTRAINT rate_percent CHECK (rate >= 0 AND rate <= 99999.99)");
            st.execute("ALTER TABLE rate_version ALTER COLUMN rate SET DATA TYPE DECIMAL(7, 2)");
        }
    }
}
