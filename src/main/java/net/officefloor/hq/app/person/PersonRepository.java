package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the people of each sheet. */
@Repository
public class PersonRepository {

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's people in the order they were added. */
    public List<PersonResponse> list(String sheetId) {
        return jdbc.query(SELECT + " WHERE sheet_id = ? ORDER BY id", ROW, sheetId);
    }

    private static final String SELECT =
            "SELECT id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held FROM person";

    private static final RowMapper<PersonResponse> ROW = (rs, n) -> new PersonResponse(rs.getLong(1),
            rs.getString(2), rs.getString(3), rs.getLong(4), rs.getInt(5),
            rs.getDate(7) == null ? null
                    : rs.getBigDecimal(6) == null ? "n/a" : rs.getBigDecimal(6).setScale(2).toPlainString(),
            rs.getDate(7) == null ? null : rs.getDate(7).toLocalDate().toString(),
            rs.getDate(8) == null ? null : rs.getDate(8).toLocalDate().toString(), rs.getBoolean(9));

    /** A person on the sheet, or null when there is no such person there. */
    public PersonResponse find(String sheetId, long id) {
        List<PersonResponse> found = jdbc.query(SELECT + " WHERE id = ? AND sheet_id = ?", ROW, id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Record a statement taken for a person: one more, with its due-total (null: n/a) and date. */
    public void recordStatement(String sheetId, long id, BigDecimal total, LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", total, Date.valueOf(date), id, sheetId);
    }

    /** Retire a person on the sheet from a date. */
    public void retire(String sheetId, long id, LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(from), id, sheetId);
    }

    /** Put a person on the sheet on hold, or take them off it. */
    public void hold(String sheetId, long id, boolean held) {
        jdbc.update("UPDATE person SET held = ? WHERE id = ? AND sheet_id = ?", held, id, sheetId);
    }

    /** The date a person on the sheet is retired from, or null when not retired (or no such person). */
    public LocalDate retiredFrom(String sheetId, long id) {
        List<Date> found = jdbc.query("SELECT retired_from FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getDate(1), id, sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** Refuses a claim dated after the person's retirement date. */
    public void requireNotRetiredOn(String sheetId, long id, LocalDate date)
            throws InvalidSheetException {
        LocalDate from = retiredFrom(sheetId, id);
        if (from != null && date.isAfter(from))
            throw new InvalidSheetException(
                    "This person is retired from " + from + "; a claim cannot be dated after that.");
    }

    /** The version of a person on the sheet, or null when there is no such person there. */
    public Long version(String sheetId, long id) {
        List<Long> found = jdbc.query("SELECT version FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getLong(1), id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether another person on the sheet already has this name, ignoring case and surrounding spaces. */
    public boolean nameTaken(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?))"
                        + " AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, name, exceptId, exceptId);
        return n != null && n > 0;
    }

    /** The person on the sheet with this name, ignoring case and surrounding spaces, or null when none. */
    public PersonResponse findByName(String sheetId, String name) {
        List<PersonResponse> found = jdbc.query(SELECT + " WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?))"
                + " ORDER BY id", ROW, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    public long add(String sheetId, String name, String grade) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /**
     * Change a person on the sheet if it is still at the given version, moving it to the next one;
     * returns whether it was changed (false: no such person there, or saved since).
     */
    public boolean update(String sheetId, long id, long version, String name, String grade) {
        return jdbc.update("UPDATE person SET name = ?, grade = ?, version = version + 1"
                + " WHERE id = ? AND sheet_id = ? AND version = ?", name, grade, id, sheetId, version) > 0;
    }
}
