package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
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
        return jdbc.query("SELECT id, name, grade, version FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new PersonResponse(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)), sheetId);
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
