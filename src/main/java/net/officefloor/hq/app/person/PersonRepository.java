package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the people on each sheet. */
@Repository
public class PersonRepository {

    private static final RowMapper<PersonResponse> ROW =
            (rs, n) -> new PersonResponse(rs.getLong("id"), rs.getString("name"), rs.getString("grade"));

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's people in the order they were added. */
    public List<PersonResponse> list(String sheetId) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id", ROW, sheetId);
    }

    /**
     * Whether another person on the sheet (other than {@code exceptId}, when given) has this name,
     * compared without regard to case and ignoring surrounding spaces.
     */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?)) AND id <> ?",
                Integer.class, sheetId, name, exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    /** Whether the sheet has a person with this id. */
    public boolean exists(String sheetId, long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, id);
        return n != null && n > 0;
    }

    /** The name of the person on the sheet with this id, when there is one. */
    public Optional<String> name(String sheetId, long id) {
        return jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class, sheetId, id)
                .stream().findFirst();
    }

    public PersonResponse add(String sheetId, String name, String grade) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            return ps;
        }, keys);
        return new PersonResponse(keys.getKey().longValue(), name, grade);
    }

    /** Change a person's name and grade; empty when the sheet has no such person. */
    public Optional<PersonResponse> update(String sheetId, long id, String name, String grade) {
        int n = jdbc.update("UPDATE person SET name = ?, grade = ? WHERE sheet_id = ? AND id = ?",
                name, grade, sheetId, id);
        return n > 0 ? Optional.of(new PersonResponse(id, name, grade)) : Optional.empty();
    }
}
