package net.officefloor.hq.app.person;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the people on a sheet. */
@Repository
public class PersonRepository {

    private static final RowMapper<Person> ROW = (rs, n) -> new Person(rs.getLong("id"),
            rs.getString("sheet_id"), rs.getString("name"), rs.getString("grade"), rs.getLong("version"),
            rs.getInt("statement_count"), rs.getString("stated_total"),
            rs.getDate("statement_date") == null ? null : rs.getDate("statement_date").toLocalDate(),
            rs.getDate("retired_from") == null ? null : rs.getDate("retired_from").toLocalDate(),
            rs.getBoolean("held"));

    private static final String COLUMNS = "id, sheet_id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held";

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The people on the sheet, in the order they were added. */
    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? ORDER BY id", ROW,
                sheetId);
    }

    /**
     * Reads the person and locks their row until the transaction ends, so two statements of the same
     * person are taken one after the other.
     */
    public Optional<Person> findForUpdate(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE", ROW,
                sheetId, id).stream().findFirst();
    }

    /** Records a statement taken of the person: one more taken, with its due-total and date. */
    public void recordStatement(Person person) {
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                person.statementCount(), person.statedTotal(), java.sql.Date.valueOf(person.statementDate()),
                person.sheetId(), person.id());
    }

    /** The sheet's today. */
    public java.time.LocalDate today(String sheetId) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId).toLocalDate();
    }

    /** Whether the grade has a rate in force on the date (one whose from-date is on or before it, or none). */
    public boolean hasRateOn(String sheetId, String grade, java.time.LocalDate date) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM rate WHERE sheet_id = ? AND grade = ? AND (from_date IS NULL OR from_date <= ?)",
                Integer.class, sheetId, grade, java.sql.Date.valueOf(date));
        return n != null && n > 0;
    }

    public Optional<Person> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ?", ROW,
                sheetId, id).stream().findFirst();
    }

    /** Whether another person on the sheet has this name, compared without regard to case. */
    public boolean nameTaken(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND id <> ?",
                Integer.class, sheetId, name.strip(), exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    /** The person on the sheet with this name, compared without regard to case or surrounding spaces. */
    public Optional<Person> findByName(String sheetId, String name) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND name_key = LOWER(?)", ROW,
                sheetId, name.strip()).stream().findFirst();
    }

    public Person insert(String sheetId, String name, String grade, String by) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, created_by) VALUES (?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            ps.setString(4, by);
            return ps;
        }, keys);
        return new Person(keys.getKey().longValue(), sheetId, name, grade, 0L, 0, null, null, null, false);
    }

    /** Sets the date the person is retired from. */
    public void retire(String sheetId, long id, java.time.LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE sheet_id = ? AND id = ?",
                java.sql.Date.valueOf(from), sheetId, id);
    }

    /** Puts the person on hold, or takes them off it. */
    public void hold(String sheetId, long id, boolean held) {
        jdbc.update("UPDATE person SET held = ? WHERE sheet_id = ? AND id = ?", held, sheetId, id);
    }

    /**
     * Saves the person's values and version, only when the stored person is still at the version
     * the edit was made from. Whether it was saved.
     */
    public boolean update(Person person, long fromVersion) {
        return jdbc.update("UPDATE person SET name = ?, grade = ?, version = ? WHERE sheet_id = ? AND id = ? AND version = ?",
                person.name(), person.grade(), person.version(), person.sheetId(), person.id(), fromVersion) == 1;
    }

    /** Every person's patrons on the sheet, in the order they were named. */
    public List<PatronLink> patrons(String sheetId) {
        return jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY created_at, person_id, patron_id",
                (rs, n) -> new PatronLink(rs.getLong("person_id"), rs.getLong("patron_id")), sheetId);
    }

    /** The ids of the person's patrons. */
    public List<Long> patronIds(String sheetId, long personId) {
        return jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ? ORDER BY patron_id",
                Long.class, sheetId, personId);
    }

    /** Names the patron for the person. */
    public void addPatron(String sheetId, long personId, long patronId, String by) {
        jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id, created_by) VALUES (?, ?, ?, ?)",
                sheetId, personId, patronId, by);
    }
}
