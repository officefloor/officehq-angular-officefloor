package db.migration;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A rate may be above 100 percent: a percent from 0.00 to 99999.99 with two decimals. The rate's
 * check of at most 100 goes (its name was generated, so it is looked up), and the rate and its older
 * versions hold up to five whole digits.
 */
public class V74__rate_above_hundred extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        var con = context.getConnection();
        List<String> checks = new ArrayList<>();
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery("SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS"
                        + " WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = 'RATE' AND CONSTRAINT_TYPE = 'CHECK'")) {
            while (rs.next()) checks.add(rs.getString(1));
        }
        try (Statement st = con.createStatement()) {
            for (String c : checks) st.execute("ALTER TABLE rate DROP CONSTRAINT \"" + c.replace("\"", "\"\"") + "\"");
            st.execute("ALTER TABLE rate ALTER COLUMN pct DECIMAL(7, 2) NOT NULL");
            st.execute("ALTER TABLE rate_version ALTER COLUMN pct DECIMAL(7, 2) NOT NULL");
            st.execute("ALTER TABLE rate ADD CONSTRAINT rate_pct_known CHECK (pct >= 0)");
        }
    }
}
