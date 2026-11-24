package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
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
        List<Person> people = jdbc.query(
                "SELECT id, name, grade, version, retired_from, held FROM person WHERE sheet_id = ? ORDER BY id",
                PersonStore::row, sheetId);
        java.util.Map<Long, List<Long>> patrons = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY created_at, patron_id",
                (java.sql.ResultSet rs) -> {
                    patrons.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getLong("patron_id"));
                }, sheetId);
        return people.stream().map(p -> withPatrons(p, patrons.getOrDefault(p.id(), List.of()))).toList();
    }

    private static Person withPatrons(Person p, List<Long> patrons) {
        return new Person(p.id(), p.name(), p.grade(), p.version(), p.retiredFrom(), p.held(), List.copyOf(patrons));
    }

    private List<Long> patronsOf(String sheetId, long id) {
        return jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY created_at, patron_id", Long.class, sheetId, id);
    }

    /** Name {@code patronId} as a patron of the person; returns the person as now stored. */
    public Person addPatron(String sheetId, long id, long patronId, String user) throws InvalidPersonException {
        try {
            jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id, created_by) VALUES (?, ?, ?, ?)",
                    sheetId, id, patronId, user);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That person is already a patron.");
        }
        return find(sheetId, id);
    }

    private static Person row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.sql.Date retired = rs.getDate("retired_from");
        return new Person(rs.getLong("id"), rs.getString("name"), rs.getString("grade"), rs.getLong("version"),
                retired == null ? null : retired.toLocalDate().toString(), rs.getBoolean("held"), List.of());
    }

    /** The person as stored on the sheet; null when no such person is on it. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, held FROM person WHERE sheet_id = ? AND id = ?",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : withPatrons(found.get(0), patronsOf(sheetId, id));
    }

    /** The person on the sheet with this name, ignoring case; null when there is none. */
    public Person findByName(String sheetId, String name) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, held FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                PersonStore::row, sheetId, name);
        return found.isEmpty() ? null : withPatrons(found.get(0), patronsOf(sheetId, found.get(0).id()));
    }

    static final String NAME_IN_USE = "That name is already in use on this sheet.";

    /** True when another person on the sheet (not {@code exceptId}) has this name, ignoring case. */
    private boolean nameInUse(String sheetId, String name, long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND id <> ?",
                Integer.class, sheetId, name, exceptId);
        return n != null && n > 0;
    }

    public Person add(String sheetId, PersonInput in) throws InvalidPersonException {
        if (nameInUse(sheetId, in.name(), -1)) throw new InvalidPersonException(NAME_IN_USE);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        try {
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
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(NAME_IN_USE);
        }
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return new Person(id, in.name(), in.grade(), 0, null, false, List.of());
    }

    /** Update a person on the sheet if it is still at {@code version}, raising its version by one;
     *  null when no such person is on it. Refused, writing nothing, when someone else saved it since. */
    public Person update(String sheetId, long id, long version, PersonInput in)
            throws InvalidPersonException, PersonConflictException {
        Person current = find(sheetId, id);
        if (current == null) return null;
        if (current.version() != version) throw new PersonConflictException(current);
        if (nameInUse(sheetId, in.name(), id)) throw new InvalidPersonException(NAME_IN_USE);
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, grade = ?, version = version + 1"
                    + " WHERE id = ? AND sheet_id = ? AND version = ?",
                    in.name(), in.grade(), id, sheetId, version);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(NAME_IN_USE);
        }
        if (n == 0) {
            Person now = find(sheetId, id);
            if (now == null) return null;
            throw new PersonConflictException(now);
        }
        return new Person(id, in.name(), in.grade(), version + 1, current.retiredFrom(), current.held(), current.patrons());
    }

    /** Retire the person on the sheet from {@code from}; null when no such person is on it. */
    public Person retire(String sheetId, long id, java.time.LocalDate from) {
        int n = jdbc.update("UPDATE person SET retired_from = ? WHERE id = ? AND sheet_id = ?",
                java.sql.Date.valueOf(from), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** Put the person on hold or take them off it; null when no such person is on the sheet. */
    public Person setHeld(String sheetId, long id, boolean held) {
        int n = jdbc.update("UPDATE person SET held = ? WHERE id = ? AND sheet_id = ?", held, id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** The date the person is retired from; null when not retired or not on the sheet. */
    public java.time.LocalDate retiredFrom(String sheetId, long id) {
        Person p = find(sheetId, id);
        return p == null || p.retiredFrom() == null ? null : java.time.LocalDate.parse(p.retiredFrom());
    }
}
