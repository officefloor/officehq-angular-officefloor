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
                "SELECT id, name, grade, version, retired_from, terms_days, contact FROM person WHERE sheet_id = ? ORDER BY id",
                PersonStore::row, sheetId);
        java.util.Map<Long, List<Long>> patrons = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY created_at, patron_id",
                (java.sql.ResultSet rs) -> {
                    patrons.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getLong("patron_id"));
                }, sheetId);
        java.util.Map<Long, List<GradeFrom>> grades = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ?"
                + " ORDER BY person_id, from_date NULLS FIRST",
                (java.sql.ResultSet rs) -> {
                    grades.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(gradeRow(rs));
                }, sheetId);
        java.util.Map<Long, List<Hold>> holds = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY id",
                (java.sql.ResultSet rs) -> {
                    holds.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(holdRow(rs));
                }, sheetId);
        java.util.Map<Long, List<String>> aliases = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ? ORDER BY alias_key, id",
                (java.sql.ResultSet rs) -> {
                    aliases.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(rs.getString("alias"));
                }, sheetId);
        String today = today(sheetId);
        return people.stream().map(p -> complete(p, patrons.getOrDefault(p.id(), List.of()),
                grades.getOrDefault(p.id(), List.of()), holds.getOrDefault(p.id(), List.of()),
                aliases.getOrDefault(p.id(), List.of()), today)).toList();
    }

    /** The person with their patrons and grades, showing the grade in force on {@code today}. */
    private static Person complete(Person p, List<Long> patrons, List<GradeFrom> grades, List<Hold> holds,
            List<String> aliases, String today) {
        List<GradeFrom> all = grades.isEmpty() ? List.of(new GradeFrom(p.grade(), null)) : List.copyOf(grades);
        String shown = GradeFrom.on(all, today);
        return new Person(p.id(), p.name(), shown == null ? p.grade() : shown, p.version(), p.retiredFrom(),
                !holds.isEmpty(), List.copyOf(patrons), all, List.copyOf(holds), p.terms(), p.contact(),
                List.copyOf(aliases));
    }

    private static Hold holdRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate("from_date");
        java.sql.Date to = rs.getDate("to_date");
        return new Hold(from == null ? null : from.toLocalDate().toString(),
                to == null ? null : to.toLocalDate().toString());
    }

    private List<Hold> holdsOf(String sheetId, long id) {
        return jdbc.query("SELECT from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, i) -> holdRow(rs), sheetId, id);
    }

    private static GradeFrom gradeRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate("from_date");
        return new GradeFrom(rs.getString("grade"), from == null ? null : from.toLocalDate().toString());
    }

    private List<GradeFrom> gradesOf(String sheetId, long id) {
        return jdbc.query("SELECT grade, from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date NULLS FIRST", (rs, i) -> gradeRow(rs), sheetId, id);
    }

    /** The sheet's today (yyyy-mm-dd); null when the sheet was never loaded. */
    private String today(String sheetId) {
        List<java.sql.Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate().toString();
    }

    private Person complete(String sheetId, Person p) {
        return complete(p, patronsOf(sheetId, p.id()), gradesOf(sheetId, p.id()), holdsOf(sheetId, p.id()),
                aliasesOf(sheetId, p.id()), today(sheetId));
    }

    /** Record the person's grade from {@code from} (null: from the beginning of time), replacing the
     *  one recorded from the same date. */
    private void recordGrade(String sheetId, long id, String grade, java.time.LocalDate from, String user) {
        java.sql.Date d = from == null ? null : java.sql.Date.valueOf(from);
        int n = jdbc.update("UPDATE person_grade SET grade = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date IS NOT DISTINCT FROM ?",
                grade, user, sheetId, id, d);
        if (n == 0)
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by) VALUES (?, ?, ?, ?, ?)",
                    sheetId, id, grade, d, user);
    }

    /** The person's aliases, sorted as names are compared. */
    private List<String> aliasesOf(String sheetId, long id) {
        return jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY alias_key, id", String.class, sheetId, id);
    }

    /** Add an alias (trimmed, not blank) to the person; returns the person as now stored. Refused
     *  when it equals, as names are compared, any name or alias on the sheet. */
    public Person addAlias(String sheetId, long id, String alias, String user) throws InvalidPersonException {
        if (nameInUse(sheetId, alias, -1) || aliasInUse(sheetId, alias))
            throw new InvalidPersonException(NAME_IN_USE);
        try {
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by) VALUES (?, ?, ?, ?)",
                    sheetId, id, alias, user);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(NAME_IN_USE);
        }
        return find(sheetId, id);
    }

    /** True when any person on the sheet has this alias, ignoring case. */
    private boolean aliasInUse(String sheetId, String name) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)",
                Integer.class, sheetId, name);
        return n != null && n > 0;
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
                retired == null ? null : retired.toLocalDate().toString(), false, List.of(), List.of(), List.of(),
                rs.getObject("terms_days") == null ? null : rs.getInt("terms_days"), rs.getString("contact"), List.of());
    }

    /** The person as stored on the sheet; null when no such person is on it. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, terms_days, contact FROM person WHERE sheet_id = ? AND id = ?",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : complete(sheetId, found.get(0));
    }

    /** The person on the sheet with this name or alias, ignoring case; null when there is none. */
    public Person findByName(String sheetId, String name) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, terms_days, contact FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                PersonStore::row, sheetId, name);
        if (found.isEmpty())
            found = jdbc.query(
                    "SELECT p.id, p.name, p.grade, p.version, p.retired_from, p.terms_days, p.contact FROM person p"
                    + " JOIN person_alias a ON a.person_id = p.id WHERE a.sheet_id = ? AND a.alias_key = LOWER(?)",
                    PersonStore::row, sheetId, name);
        return found.isEmpty() ? null : complete(sheetId, found.get(0));
    }

    static final String NAME_IN_USE = "That name is already in use on this sheet.";

    /** True when another person on the sheet (not {@code exceptId}) has this name, ignoring case. */
    private boolean nameInUse(String sheetId, String name, long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND id <> ?",
                Integer.class, sheetId, name, exceptId);
        return n != null && n > 0;
    }

    static final String CONTACT_IN_USE = "That contact is already in use on this sheet.";

    /** True when another person on the sheet (not {@code exceptId}) has this contact. */
    private boolean contactInUse(String sheetId, String contact, long exceptId) {
        if (contact == null) return false;
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, sheetId, contact, exceptId);
        return n != null && n > 0;
    }

    public Person add(String sheetId, PersonInput in) throws InvalidPersonException {
        if (nameInUse(sheetId, in.name(), -1) || aliasInUse(sheetId, in.name()))
            throw new InvalidPersonException(NAME_IN_USE);
        if (contactInUse(sheetId, in.contact(), -1)) throw new InvalidPersonException(CONTACT_IN_USE);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO person (sheet_id, name, grade, created_by, terms_days, contact) VALUES (?, ?, ?, ?, ?, ?)",
                        new String[] {"ID"});
                ps.setString(1, sheetId);
                ps.setString(2, in.name());
                ps.setString(3, in.grade());
                ps.setString(4, in.user());
                if (in.terms() == null) ps.setNull(5, java.sql.Types.INTEGER);
                else ps.setInt(5, in.terms());
                ps.setString(6, in.contact());
                return ps;
            }, keys);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(nameInUse(sheetId, in.name(), -1) ? NAME_IN_USE : CONTACT_IN_USE);
        }
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        recordGrade(sheetId, id, in.grade(), null, in.user());
        return find(sheetId, id);
    }

    /** Update a person on the sheet if it is still at {@code version}, raising its version by one,
     *  and record the input's grade from its from-date (the sheet's today, {@code today}, when blank)
     *  — except that a grade left as the row showed it with a blank from-date records nothing;
     *  null when no such person is on it. Refused, writing nothing, when someone else saved it since. */
    public Person update(String sheetId, long id, long version, PersonInput in, java.time.LocalDate today)
            throws InvalidPersonException, PersonConflictException {
        Person current = find(sheetId, id);
        if (current == null) return null;
        if (current.version() != version) throw new PersonConflictException(current);
        if (nameInUse(sheetId, in.name(), id) || aliasInUse(sheetId, in.name()))
            throw new InvalidPersonException(NAME_IN_USE);
        if (contactInUse(sheetId, in.contact(), id)) throw new InvalidPersonException(CONTACT_IN_USE);
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, terms_days = ?, contact = ?, version = version + 1"
                    + " WHERE id = ? AND sheet_id = ? AND version = ?",
                    in.name(), in.terms(), in.contact(), id, sheetId, version);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(nameInUse(sheetId, in.name(), id) ? NAME_IN_USE : CONTACT_IN_USE);
        }
        if (n == 0) {
            Person now = find(sheetId, id);
            if (now == null) return null;
            throw new PersonConflictException(now);
        }
        if (in.gradeFrom() != null || !in.grade().equals(current.grade()))
            recordGrade(sheetId, id, in.grade(), in.gradeFrom() != null ? in.gradeFrom() : today, in.user());
        return find(sheetId, id);
    }

    /** Retire the person on the sheet from {@code from}; null when no such person is on it. */
    public Person retire(String sheetId, long id, java.time.LocalDate from) {
        int n = jdbc.update("UPDATE person SET retired_from = ? WHERE id = ? AND sheet_id = ?",
                java.sql.Date.valueOf(from), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** Add a hold on the person from {@code from} to {@code to} (null: open-ended); null when no
     *  such person is on the sheet. */
    public Person addHold(String sheetId, long id, java.time.LocalDate from, java.time.LocalDate to, String user) {
        if (find(sheetId, id) == null) return null;
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, created_by) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, java.sql.Date.valueOf(from), to == null ? null : java.sql.Date.valueOf(to), user);
        return find(sheetId, id);
    }

    /** The date the person is retired from; null when not retired or not on the sheet. */
    public java.time.LocalDate retiredFrom(String sheetId, long id) {
        Person p = find(sheetId, id);
        return p == null || p.retiredFrom() == null ? null : java.time.LocalDate.parse(p.retiredFrom());
    }

    /**
     * Merge person {@code fromId} into {@code intoId} on the sheet. The merged person's claims move to
     * the other (numbers and dates kept, listed after the other's claims in the order they were added,
     * each unbound from any statement); their name and aliases become the other's aliases; their
     * patrons are added to the other's (not the other themselves, no repeats); anyone naming them as
     * patron names the other instead (not themselves, no repeats); their pool memberships move to the
     * other (shares added where the other is already a member) and their fixed period figures add to
     * the other's. Their statements, holds, watchers, grades and contact are dropped with them.
     */
    public void merge(String sheetId, long fromId, long intoId, String user) {
        Person from = find(sheetId, fromId);
        if (from == null) return;
        // claims: listed after the other's as if added since, in the order they were added
        List<Long> claims = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, sheetId, fromId);
        Long max = jdbc.queryForObject("SELECT MAX(list_seq) FROM claim WHERE sheet_id = ?", Long.class, sheetId);
        long seq = max == null ? 0 : max;
        for (long claimId : claims) {
            seq++;
            jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_cents = NULL, list_seq = ?"
                    + " WHERE id = ? AND sheet_id = ?", intoId, seq, claimId, sheetId);
        }
        // name and aliases
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by) VALUES (?, ?, ?, ?)",
                sheetId, intoId, from.name(), user);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?",
                intoId, sheetId, fromId);
        // the merged person's patrons join the other's
        List<Long> intoPatrons = new java.util.ArrayList<>(patronsOf(sheetId, intoId));
        for (long patron : patronsOf(sheetId, fromId)) {
            if (patron == intoId || intoPatrons.contains(patron)) continue;
            jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id, created_by) VALUES (?, ?, ?, ?)",
                    sheetId, intoId, patron, user);
            intoPatrons.add(patron);
        }
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        // anyone naming the merged person names the other instead
        List<Long> naming = jdbc.queryForList("SELECT person_id FROM person_patron WHERE sheet_id = ? AND patron_id = ?",
                Long.class, sheetId, fromId);
        for (long person : naming) {
            if (person == intoId || patronsOf(sheetId, person).contains(intoId))
                jdbc.update("DELETE FROM person_patron WHERE person_id = ? AND patron_id = ?", person, fromId);
            else
                jdbc.update("UPDATE person_patron SET patron_id = ? WHERE person_id = ? AND patron_id = ?",
                        intoId, person, fromId);
        }
        // pool memberships
        List<java.util.Map<String, Object>> memberships = jdbc.queryForList(
                "SELECT m.id, m.pool_id, m.share FROM pool_member m JOIN pool o ON o.id = m.pool_id"
                + " WHERE o.sheet_id = ? AND m.person_id = ? ORDER BY m.id", sheetId, fromId);
        for (java.util.Map<String, Object> m : memberships) {
            long memberId = ((Number) m.get("ID")).longValue();
            long poolId = ((Number) m.get("POOL_ID")).longValue();
            java.math.BigDecimal share = (java.math.BigDecimal) m.get("SHARE");
            int n = jdbc.update("UPDATE pool_member SET share = share + ? WHERE pool_id = ? AND person_id = ?",
                    share, poolId, intoId);
            if (n > 0) jdbc.update("DELETE FROM pool_member WHERE id = ?", memberId);
            else jdbc.update("UPDATE pool_member SET person_id = ? WHERE id = ?", intoId, memberId);
        }
        // fixed period figures
        List<java.util.Map<String, Object>> totals = jdbc.queryForList(
                "SELECT period_id, cents FROM period_person_total WHERE person_id = ?", fromId);
        for (java.util.Map<String, Object> t : totals) {
            long periodId = ((Number) t.get("PERIOD_ID")).longValue();
            long cents = ((Number) t.get("CENTS")).longValue();
            int n = jdbc.update("UPDATE period_person_total SET cents = cents + ? WHERE period_id = ? AND person_id = ?",
                    cents, periodId, intoId);
            if (n == 0)
                jdbc.update("INSERT INTO period_person_total (period_id, person_id, cents) VALUES (?, ?, ?)",
                        periodId, intoId, cents);
        }
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", fromId);
        // dropped with the merged person
        jdbc.update("DELETE FROM statement WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_grade WHERE person_id = ?", fromId);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, fromId);
    }
}
