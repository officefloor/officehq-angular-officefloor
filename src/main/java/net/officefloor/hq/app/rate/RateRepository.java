package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the rate of each grade on a sheet. */
@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Rate map(ResultSet rs, int n) throws SQLException {
        return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getBigDecimal("pct").setScale(2));
    }

    /** The rates set on the sheet, by grade. */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT sheet_id, grade, pct FROM rate WHERE sheet_id = ? ORDER BY grade",
                RateRepository::map, sheetId);
    }

    public Optional<Rate> find(String sheetId, String grade) {
        return jdbc.query("SELECT sheet_id, grade, pct FROM rate WHERE sheet_id = ? AND grade = ?",
                RateRepository::map, sheetId, grade).stream().findFirst();
    }

    /** Set (insert or replace) the grade's rate on the sheet. */
    public void set(String sheetId, String grade, BigDecimal pct) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, pct) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, grade, pct);
    }
}
