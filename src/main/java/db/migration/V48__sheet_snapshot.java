package db.migration;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A sheet's state as it stood at the end of each of its todays, so a statement can be taken as of a past date.
 * Schema ASOF mirrors every table kept per sheet (and the sheet table itself), without constraints; a snapshot's
 * rows sit there under its own sheet id ({@code <sheet id>~<snapshot seq>}). sheet_snapshot lists each sheet's
 * snapshots: the sheet's today they were taken at the end of (taken when the today moved on), in the order taken.
 * A later migration that changes a table kept per sheet must change its ASOF mirror the same way.
 */
public class V48__sheet_snapshot extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        List<String> tables = new ArrayList<>();
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_SCHEMA = 'PUBLIC' AND COLUMN_NAME = 'SHEET_ID' ORDER BY TABLE_NAME")) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        }
        try (Statement s = context.getConnection().createStatement()) {
            s.execute("CREATE SCHEMA ASOF");
            s.execute("CREATE TABLE ASOF.SHEET AS SELECT * FROM PUBLIC.SHEET WITH NO DATA");
            s.execute("ALTER TABLE ASOF.SHEET ALTER COLUMN ID VARCHAR(400)");
            for (String t : tables) {
                s.execute("CREATE TABLE ASOF.\"" + t + "\" AS SELECT * FROM PUBLIC.\"" + t + "\" WITH NO DATA");
                s.execute("ALTER TABLE ASOF.\"" + t + "\" ALTER COLUMN SHEET_ID VARCHAR(400)");
                s.execute("CREATE INDEX \"ASOF_" + t + "_SHEET\" ON ASOF.\"" + t + "\" (SHEET_ID)");
            }
            s.execute("CREATE TABLE sheet_snapshot (seq BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id), taken_on DATE NOT NULL)");
            s.execute("CREATE INDEX sheet_snapshot_sheet ON sheet_snapshot (sheet_id, taken_on, seq)");
        }
    }
}
