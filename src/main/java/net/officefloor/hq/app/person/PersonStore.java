package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** The stored people, kept per sheet and listed in the order they were added. */
@Service
public class PersonStore {

    private final JdbcTemplate jdbc;

    public PersonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new Person(rs.getLong(1), rs.getString(2), rs.getString(3)), sheetId);
    }

    public Person add(String sheetId, PersonFields fields) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, sheetId);
            ps.setString(2, fields.name());
            ps.setString(3, fields.grade());
            return ps;
        }, keys);
        return new Person(keys.getKey().longValue(), fields.name(), fields.grade());
    }

    /** Change a person on the sheet; null when the sheet has no such person. */
    public Person update(String sheetId, long id, PersonFields fields) {
        int n = jdbc.update("UPDATE person SET name = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                fields.name(), fields.grade(), id, sheetId);
        return n == 0 ? null : new Person(id, fields.name(), fields.grade());
    }

    /** Remove every person (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM person");
    }
}
