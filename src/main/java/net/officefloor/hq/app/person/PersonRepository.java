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
            (rs, n) -> new PersonResponse(rs.getLong("id"), rs.getString("name"), rs.getString("grade"),
                    rs.getLong("version"), rs.getInt("statement_count"), rs.getString("stated_total"),
                    rs.getDate("statement_date") == null ? null : rs.getDate("statement_date").toLocalDate().toString(),
                    rs.getDate("retired_from") == null ? null : rs.getDate("retired_from").toLocalDate().toString(),
                    rs.getBoolean("held"));

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's people in the order they were added. */
    public List<PersonResponse> list(String sheetId) {
        return jdbc.query("SELECT id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held FROM person WHERE sheet_id = ? ORDER BY id", ROW, sheetId);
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

    /** The person on the sheet with this name (ignoring case and surrounding spaces), when there is one. */
    public Optional<PersonResponse> findByName(String sheetId, String name) {
        return jdbc.query("SELECT id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held FROM person"
                + " WHERE sheet_id = ? AND name_key = LOWER(TRIM(?))", ROW, sheetId, name).stream().findFirst();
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
        return new PersonResponse(keys.getKey().longValue(), name, grade, 0L, 0, null, null, null, false);
    }

    /** The person on the sheet with this id, as stored now, when there is one. */
    public Optional<PersonResponse> find(String sheetId, long id) {
        return jdbc.query("SELECT id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held FROM person WHERE sheet_id = ? AND id = ?", ROW, sheetId, id)
                .stream().findFirst();
    }

    /**
     * Change a person's name and grade and raise their version, only while the stored version is
     * still {@code version} (any version when null). Empty when the sheet has no such person or
     * the version has moved on; the caller tells the two apart with {@link #find}.
     */
    public Optional<PersonResponse> update(String sheetId, long id, String name, String grade, Long version) {
        int n = version == null
                ? jdbc.update("UPDATE person SET name = ?, grade = ?, version = version + 1 WHERE sheet_id = ? AND id = ?",
                        name, grade, sheetId, id)
                : jdbc.update("UPDATE person SET name = ?, grade = ?, version = version + 1"
                        + " WHERE sheet_id = ? AND id = ? AND version = ?", name, grade, sheetId, id, version);
        return n > 0 ? find(sheetId, id) : Optional.empty();
    }

    /** Lock the person's row until the transaction ends; false when the sheet has no such person. */
    public boolean lock(String sheetId, long id) {
        return !jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE", Long.class,
                sheetId, id).isEmpty();
    }

    /** Record a statement taken of the person: one more statement, its due-total and its date. */
    public void recordStatement(String sheetId, long id, String dueTotal, java.time.LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE sheet_id = ? AND id = ?", dueTotal, java.sql.Date.valueOf(date), sheetId, id);
    }

    /** The date the person is retired from, when they are retired; empty when not (or no such person). */
    public Optional<java.time.LocalDate> retiredFrom(String sheetId, long id) {
        return jdbc.queryForList("SELECT retired_from FROM person WHERE sheet_id = ? AND id = ? AND retired_from IS NOT NULL",
                java.sql.Date.class, sheetId, id).stream().findFirst().map(java.sql.Date::toLocalDate);
    }

    /** Retire the person from this date; false when the sheet has no such person. */
    public boolean retire(String sheetId, long id, java.time.LocalDate from) {
        return jdbc.update("UPDATE person SET retired_from = ? WHERE sheet_id = ? AND id = ?",
                java.sql.Date.valueOf(from), sheetId, id) > 0;
    }

    /** Put the person on hold, or take them off it; false when the sheet has no such person. */
    public boolean setHeld(String sheetId, long id, boolean held) {
        return jdbc.update("UPDATE person SET held = ? WHERE sheet_id = ? AND id = ?", held, sheetId, id) > 0;
    }

    /** Whether the person has already named this patron. */
    public boolean hasPatron(String sheetId, long personId, long patronId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_patron WHERE sheet_id = ? AND person_id = ? AND patron_id = ?",
                Integer.class, sheetId, personId, patronId);
        return n != null && n > 0;
    }

    /** Record that the person names this patron. */
    public void addPatron(String sheetId, long personId, long patronId) {
        jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)",
                sheetId, personId, patronId);
    }

    /** Every patron named on the sheet. */
    public List<PatronResponse> patrons(String sheetId) {
        return jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY person_id, patron_id",
                (rs, n) -> new PatronResponse(rs.getLong("person_id"), rs.getLong("patron_id")), sheetId);
    }
}
