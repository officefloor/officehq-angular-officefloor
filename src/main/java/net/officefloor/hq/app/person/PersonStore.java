package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Persists the people on each sheet, listed in the order they were added. */
@Repository
public class PersonStore {

    private final JdbcTemplate jdbc;

    public PersonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new Person(rs.getLong("id"), rs.getString("name"), rs.getString("grade")),
                sheetId);
    }

    public Person add(String sheetId, PersonInput in) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, created_by) VALUES (?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setString(2, in.name());
            ps.setString(3, in.grade());
            ps.setString(4, in.user());
            return ps;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return new Person(id, in.name(), in.grade());
    }

    /** Update a person on the sheet; null when no such person is on it. */
    public Person update(String sheetId, long id, PersonInput in) {
        int n = jdbc.update("UPDATE person SET name = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                in.name(), in.grade(), id, sheetId);
        return n == 0 ? null : new Person(id, in.name(), in.grade());
    }
}
