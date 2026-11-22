package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the periods on a sheet. */
@Repository
public class PeriodRepository {

    private static final String COLUMNS = "SELECT sheet_id, name, from_date, to_date, closed, closed_total FROM period ";

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Period map(ResultSet rs, int n) throws SQLException {
        return new Period(rs.getString("sheet_id"), rs.getString("name"),
                rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class),
                rs.getBoolean("closed"), rs.getBigDecimal("closed_total"));
    }

    /** The periods on the sheet, by from-date. */
    public List<Period> list(String sheetId) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? ORDER BY from_date, name", PeriodRepository::map, sheetId);
    }

    public Optional<Period> find(String sheetId, String name) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND name = ?", PeriodRepository::map, sheetId, name)
                .stream().findFirst();
    }

    /** Whether a period on the sheet shares a day with from..to (inclusive). */
    public boolean overlaps(String sheetId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                Integer.class, sheetId, to, from);
        return n != null && n > 0;
    }

    /** Hold the sheet's row until the transaction ends, so two adds on one sheet are checked one after the other. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
    }

    public void insert(String sheetId, String name, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date) VALUES (?, ?, ?, ?)", sheetId, name, from, to);
    }

    /** The period on the sheet whose dates contain {@code date}, if any (open or closed). */
    public Optional<Period> on(String sheetId, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                PeriodRepository::map, sheetId, date, date).stream().findFirst();
    }

    /** The closed period on the sheet whose dates contain {@code date}, if any. */
    public Optional<Period> closedOn(String sheetId, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND closed = TRUE AND from_date <= ? AND to_date >= ?",
                PeriodRepository::map, sheetId, date, date).stream().findFirst();
    }

    /** Close an open period with its fixed due-total; false when it is not there or already closed. */
    public boolean close(String sheetId, String name, BigDecimal total) {
        return jdbc.update("UPDATE period SET closed = TRUE, closed_total = ? WHERE sheet_id = ? AND name = ? AND closed = FALSE",
                total, sheetId, name) == 1;
    }

    /** Reopen a closed period: its due-total is live again; false when it is not there or not closed. */
    public boolean reopen(String sheetId, String name) {
        return jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ? AND closed = TRUE",
                sheetId, name) == 1;
    }
}
