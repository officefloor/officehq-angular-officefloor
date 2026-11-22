package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the rates of each grade on a sheet, each in force from its from-date. */
@Repository
public class RateRepository {

    private static final String COLUMNS = "SELECT sheet_id, grade, pct, from_date, to_date FROM rate ";

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Rate map(ResultSet rs, int n) throws SQLException {
        return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getBigDecimal("pct").setScale(2),
                rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class));
    }

    /** The rates set on the sheet, by grade, then from-date (one with none first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                RateRepository::map, sheetId);
    }

    /** The grade's rate with exactly this from-date (null: the one from the beginning of time). */
    public Optional<Rate> find(String sheetId, String grade, LocalDate from) {
        return (from == null
                ? jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date IS NULL",
                        RateRepository::map, sheetId, grade)
                : jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date = ?",
                        RateRepository::map, sheetId, grade, from))
                .stream().findFirst();
    }

    /** The grade's rate in force on a date: the latest from-date on or before it (none when every rate starts later). */
    public Optional<Rate> findOn(String sheetId, String grade, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND (from_date IS NULL OR from_date <= ?) "
                + "ORDER BY from_date DESC NULLS LAST LIMIT 1", RateRepository::map, sheetId, grade, date)
                .stream().findFirst().filter(r -> r.appliesThrough(date));
    }

    /** Set (insert or replace) the grade's rate for this from-date on the sheet. */
    public void set(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
        if (from == null) {
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NULL", sheetId, grade);
        } else {
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND from_date = ?", sheetId, grade, from);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date) VALUES (?, ?, ?, ?, ?)", sheetId, grade, pct, from, to);
    }
}
