package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Persists the people on each sheet, listed by their position (new people go to the end). */
@Repository
public class PersonStore {

    private final JdbcTemplate jdbc;

    public PersonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Person> list(String sheetId) {
        List<Person> people = jdbc.query(
                "SELECT id, name, grade, version, retired_from, terms_days, contact, origin_sheet, tags, flag_reason, flag_until, approver FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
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
        java.util.Map<Long, List<TermsFrom>> terms = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, terms_days, from_date FROM person_terms_from WHERE sheet_id = ? ORDER BY person_id, from_date",
                (java.sql.ResultSet rs) -> {
                    terms.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(termsRow(rs));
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
        java.util.Map<Long, List<Retirement>> retirements = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY id",
                (java.sql.ResultSet rs) -> {
                    retirements.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                            .add(retirementRow(rs));
                }, sheetId);
        String today = today(sheetId);
        java.util.Set<String> treeNames = treeNames(sheetId);
        return people.stream().map(p -> complete(p, patrons.getOrDefault(p.id(), List.of()),
                grades.getOrDefault(p.id(), List.of()), holds.getOrDefault(p.id(), List.of()),
                aliases.getOrDefault(p.id(), List.of()), retirements.getOrDefault(p.id(), List.of()),
                terms.getOrDefault(p.id(), List.of()), today))
                .map(p -> withClashing(p, treeNames)).toList();
    }

    /** The person, showing whether their name or an alias is used as a name or alias on another
     *  sheet of the tree, whose names (lower-cased) are {@code treeNames}. */
    private static Person withClashing(Person p, java.util.Set<String> treeNames) {
        boolean clash = clashes(p.name(), p.aliases(), treeNames);
        return new Person(p.id(), p.name(), p.grade(), p.version(), p.retiredFrom(), p.held(), p.patrons(),
                p.grades(), p.holds(), p.terms(), p.contact(), p.aliases(), clash, p.origin(), p.retirements(), p.tags(),
                p.termsDated(), p.flagReason(), p.flagUntil(), p.approver());
    }

    private static boolean clashes(String name, List<String> aliases, java.util.Set<String> treeNames) {
        if (treeNames.isEmpty()) return false;
        if (name != null && treeNames.contains(key(name))) return true;
        for (String a : aliases) if (treeNames.contains(key(a))) return true;
        return false;
    }

    private static String key(String name) {
        return name.toLowerCase(java.util.Locale.ROOT);
    }

    /** The other sheets of the sheet's tree, among the sheets that exist: its ancestors (walking up
     *  the parent links), and its descendants and theirs. */
    public java.util.Set<String> treeSheets(String sheetId) {
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        seen.add(sheetId);
        String at = parentOf(sheetId);
        while (at != null && seen.add(at)) at = parentOf(at);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(sheetId);
        while (!queue.isEmpty()) {
            String parent = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id",
                    String.class, parent))
                if (seen.add(child)) queue.add(child);
        }
        seen.remove(sheetId);
        java.util.Set<String> existing = new java.util.LinkedHashSet<>();
        for (String s : seen) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, s);
            if (n != null && n > 0) existing.add(s);
        }
        return existing;
    }

    private String parentOf(String sheetId) {
        List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Every name and alias (lower-cased) in use on the other sheets of the sheet's tree. */
    private java.util.Set<String> treeNames(String sheetId) {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (String s : treeSheets(sheetId)) {
            for (String n : jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ?", String.class, s))
                names.add(key(n));
            for (String a : jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ?", String.class, s))
                names.add(key(a));
        }
        return names;
    }

    static final String NAME_IN_TREE = "That name is already in use on a sheet of this sheet's tree.";

    /** True when this name is a name or alias on another sheet of the sheet's tree, ignoring case. */
    public boolean usedInTree(String sheetId, String name) {
        return name != null && treeNames(sheetId).contains(key(name));
    }

    /** The person with their patrons and grades, showing the grade in force on {@code today}. */
    private static Person complete(Person p, List<Long> patrons, List<GradeFrom> grades, List<Hold> holds,
            List<String> aliases, List<Retirement> retirements, List<TermsFrom> dated, String today) {
        List<GradeFrom> all = grades.isEmpty() ? List.of(new GradeFrom(p.grade(), null)) : List.copyOf(grades);
        String shown = GradeFrom.on(all, today);
        List<TermsFrom> terms = new java.util.ArrayList<>();
        terms.add(new TermsFrom(p.terms(), null));
        terms.addAll(dated);
        return new Person(p.id(), p.name(), shown == null ? p.grade() : shown, p.version(), p.retiredFrom(),
                !holds.isEmpty(), List.copyOf(patrons), all, List.copyOf(holds), TermsFrom.on(terms, today), p.contact(),
                List.copyOf(aliases), false, p.origin(), List.copyOf(retirements), p.tags(),
                java.util.Collections.unmodifiableList(terms), p.flagReason(), p.flagUntil(), p.approver());
    }

    private static Hold holdRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate("from_date");
        java.sql.Date to = rs.getDate("to_date");
        return new Hold(from == null ? null : from.toLocalDate().toString(),
                to == null ? null : to.toLocalDate().toString());
    }

    private static Retirement retirementRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Retirement(rs.getDate("from_date").toLocalDate().toString(),
                rs.getDate("to_date").toLocalDate().toString());
    }

    private List<Retirement> retirementsOf(String sheetId, long id) {
        return jdbc.query("SELECT from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, i) -> retirementRow(rs), sheetId, id);
    }

    /** Unretire the person on the sheet on {@code on}: their retirement is kept as a past one, from
     *  the date they were retired from to {@code on}. Null when no such person is on the sheet. */
    public Person unretire(String sheetId, long id, java.time.LocalDate on, String user) {
        Person p = find(sheetId, id);
        if (p == null || p.retiredFrom() == null) return null;
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date, created_by) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, java.sql.Date.valueOf(p.retiredFrom()), java.sql.Date.valueOf(on), user);
        jdbc.update("UPDATE person SET retired_from = NULL WHERE id = ? AND sheet_id = ?", id, sheetId);
        return find(sheetId, id);
    }

    /** The person's past retirement whose span (strictly) contains {@code date}; null when none. */
    public Retirement pastRetirementOn(String sheetId, long id, java.time.LocalDate date) {
        for (Retirement r : retirementsOf(sheetId, id)) if (r.within(date)) return r;
        return null;
    }

    private List<Hold> holdsOf(String sheetId, long id) {
        return jdbc.query("SELECT from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, i) -> holdRow(rs), sheetId, id);
    }

    private static GradeFrom gradeRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate("from_date");
        return new GradeFrom(rs.getString("grade"), from == null ? null : from.toLocalDate().toString());
    }

    private static TermsFrom termsRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        Object t = rs.getObject("terms_days");
        return new TermsFrom(t == null ? null : ((Number) t).intValue(), rs.getDate("from_date").toLocalDate().toString());
    }

    private List<TermsFrom> termsOf(String sheetId, long id) {
        return jdbc.query("SELECT terms_days, from_date FROM person_terms_from WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date", (rs, i) -> termsRow(rs), sheetId, id);
    }

    /** Record the person's own terms (null: none) from {@code from}, replacing the ones recorded
     *  from the same date. */
    private void recordTerms(String sheetId, long id, Integer terms, java.time.LocalDate from, String user) {
        java.sql.Date d = java.sql.Date.valueOf(from);
        int n = jdbc.update("UPDATE person_terms_from SET terms_days = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date = ?", terms, user, sheetId, id, d);
        if (n == 0)
            jdbc.update("INSERT INTO person_terms_from (sheet_id, person_id, terms_days, from_date, set_by) VALUES (?, ?, ?, ?, ?)",
                    sheetId, id, terms, d, user);
    }

    private List<GradeFrom> gradesOf(String sheetId, long id) {
        return jdbc.query("SELECT grade, from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date NULLS FIRST", (rs, i) -> gradeRow(rs), sheetId, id);
    }

    /** The sheet's today (yyyy-mm-dd); null when the sheet was never loaded. */
    private String today(String sheetId) {
        List<java.sql.Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? null : net.officefloor.hq.app.preview.PreviewDate.or(found.get(0).toLocalDate()).toString();
    }

    private Person complete(String sheetId, Person p) {
        return withClashing(complete(p, patronsOf(sheetId, p.id()), gradesOf(sheetId, p.id()), holdsOf(sheetId, p.id()),
                aliasesOf(sheetId, p.id()), retirementsOf(sheetId, p.id()), termsOf(sheetId, p.id()), today(sheetId)),
                treeNames(sheetId));
    }

    /** A retroactive grade merge: every grade record of the person on {@code from}, whatever its
     *  date, becomes {@code into} (and the first grade they were given too); returns how many changed. */
    public int regradeAll(String sheetId, long id, String from, String into, String user) {
        jdbc.update("UPDATE person SET grade = ? WHERE sheet_id = ? AND id = ? AND grade = ?", into, sheetId, id, from);
        return jdbc.update("UPDATE person_grade SET grade = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND person_id = ? AND grade = ?", into, user, sheetId, id, from);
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
        if (usedInTree(sheetId, alias)) throw new InvalidPersonException(NAME_IN_TREE);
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

    /** Remember each of {@code tags} (stored form, "a,b"; null for none) as used on the sheet. */
    private void recordTags(String sheetId, String tags) {
        for (String t : net.officefloor.hq.app.claim.Claim.tagList(tags))
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, t);
    }

    private static Person row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.sql.Date retired = rs.getDate("retired_from");
        return new Person(rs.getLong("id"), rs.getString("name"), rs.getString("grade"), rs.getLong("version"),
                retired == null ? null : retired.toLocalDate().toString(), false, List.of(), List.of(), List.of(),
                rs.getObject("terms_days") == null ? null : rs.getInt("terms_days"), rs.getString("contact"), List.of(), false,
                rs.getString("origin_sheet"), List.of(), net.officefloor.hq.app.claim.Claim.tagList(rs.getString("tags")),
                List.of(), rs.getString("flag_reason"),
                rs.getDate("flag_until") == null ? null : rs.getDate("flag_until").toLocalDate().toString(),
                rs.getString("approver"));
    }

    /** Record that the person arrived on the sheet by transfer on {@code day} (the sheet's today then). */
    public void arrivedOn(String sheetId, long id, java.time.LocalDate day) {
        jdbc.update("UPDATE person SET arrived_on = ? WHERE sheet_id = ? AND id = ?",
                day == null ? null : java.sql.Date.valueOf(day), sheetId, id);
    }

    /** The sheet-today on which the person arrived on the sheet by transfer; null when they did not. */
    public java.time.LocalDate arrivedOn(String sheetId, long id) {
        List<java.sql.Date> found = jdbc.queryForList("SELECT arrived_on FROM person WHERE sheet_id = ? AND id = ?",
                java.sql.Date.class, sheetId, id);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** The person as stored on the sheet; null when no such person is on it. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, terms_days, contact, origin_sheet, tags, flag_reason, flag_until, approver FROM person WHERE sheet_id = ? AND id = ?",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : complete(sheetId, found.get(0));
    }

    /** The person on the sheet with this name or alias, ignoring case; null when there is none. */
    public Person findByName(String sheetId, String name) {
        List<Person> found = jdbc.query(
                "SELECT id, name, grade, version, retired_from, terms_days, contact, origin_sheet, tags, flag_reason, flag_until, approver FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                PersonStore::row, sheetId, name);
        if (found.isEmpty())
            found = jdbc.query(
                    "SELECT p.id, p.name, p.grade, p.version, p.retired_from, p.terms_days, p.contact, p.origin_sheet, p.tags, p.flag_reason, p.flag_until, p.approver FROM person p"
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

    /** Refuse, writing nothing, a person whose name or contact the add would refuse as in use. */
    public void checkAdd(String sheetId, PersonInput in) throws InvalidPersonException {
        checkGrade(sheetId, null, in);
        if (nameInUse(sheetId, in.name(), -1) || aliasInUse(sheetId, in.name()))
            throw new InvalidPersonException(NAME_IN_USE);
        if (usedInTree(sheetId, in.name())) throw new InvalidPersonException(NAME_IN_TREE);
        if (contactInUse(sheetId, in.contact(), -1)) throw new InvalidPersonException(CONTACT_IN_USE);
    }

    /** Refuse, writing nothing, an edit of {@code current} to {@code in} that the person form's
     *  update would refuse: a name or contact in use by another person, or a name or alias clashing
     *  with another sheet of the sheet's tree. */
    public void checkEdit(String sheetId, Person current, PersonInput in) throws InvalidPersonException {
        checkGrade(sheetId, current, in);
        if (nameInUse(sheetId, in.name(), current.id()) || aliasInUse(sheetId, in.name()))
            throw new InvalidPersonException(NAME_IN_USE);
        if (clashes(in.name(), current.aliases(), treeNames(sheetId))) throw new InvalidPersonException(NAME_IN_TREE);
        if (contactInUse(sheetId, in.contact(), current.id())) throw new InvalidPersonException(CONTACT_IN_USE);
    }

    /** Refuse a retired grade chosen for a new person ({@code current} null) or in an edit; an edit
     *  leaving the grade as the row showed it, with no from-date, is not a choice of it. */
    public void checkGrade(String sheetId, Person current, PersonInput in) throws InvalidPersonException {
        Integer known = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, in.grade());
        if (!net.officefloor.hq.app.settings.GradeStore.GRADES.contains(in.grade()) && (known == null || known == 0))
            throw new InvalidPersonException("Choose one of the sheet's grades.");
        if (current != null && in.gradeFrom() == null && in.grade().equals(current.grade())) return;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, in.grade());
        if (n != null && n > 0) throw new InvalidPersonException("Grade " + in.grade() + " is retired; choose another grade.");
    }

    /** Swap the person with the one above ({@code up}) or below in the sheet's list and return their
     *  new position counting from 1; -1 when there is no one to swap with (top or bottom row). */
    public int move(String sheetId, long id, boolean up) {
        List<Long> order = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
                Long.class, sheetId);
        int at = order.indexOf(id);
        if (at < 0) return -1;
        int to = up ? at - 1 : at + 1;
        if (to < 0 || to >= order.size()) return -1;
        // Renumber the whole sheet so positions are distinct, then swap the two.
        for (int i = 0; i < order.size(); i++) {
            long pos = i == at ? to : i == to ? at : i;
            jdbc.update("UPDATE person SET list_pos = ? WHERE sheet_id = ? AND id = ?", pos, sheetId, order.get(i));
        }
        return to + 1;
    }

    public Person add(String sheetId, PersonInput in) throws InvalidPersonException {
        checkAdd(sheetId, in);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO person (sheet_id, name, grade, created_by, terms_days, contact, tags) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        new String[] {"ID"});
                ps.setString(1, sheetId);
                ps.setString(2, in.name());
                ps.setString(3, in.grade());
                ps.setString(4, in.user());
                if (in.terms() == null || in.termsFrom() != null) ps.setNull(5, java.sql.Types.INTEGER);
                else ps.setInt(5, in.terms());
                ps.setString(6, in.contact());
                ps.setString(7, in.tags());
                return ps;
            }, keys);
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(nameInUse(sheetId, in.name(), -1) ? NAME_IN_USE : CONTACT_IN_USE);
        }
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        jdbc.update("UPDATE person SET list_pos = id WHERE id = ?", id);
        recordGrade(sheetId, id, in.grade(), null, in.user());
        if (in.termsFrom() != null && in.terms() != null) recordTerms(sheetId, id, in.terms(), in.termsFrom(), in.user());
        recordTags(sheetId, in.tags());
        return find(sheetId, id);
    }

    /** Update a person on the sheet if it is still at {@code version}, raising its version by one,
     *  and record the input's grade from its from-date (the sheet's today, {@code today}, when blank)
     *  — except that a grade left as the row showed it with a blank from-date records nothing;
     *  null when no such person is on it. Refused, writing nothing, when someone else saved it since. */
    public Person update(String sheetId, long id, long version, PersonInput in, java.time.LocalDate today)
            throws InvalidPersonException, PersonConflictException {
        return update(sheetId, id, version, in, today, false);
    }

    /** As {@link #update(String, long, long, PersonInput, java.time.LocalDate)}; with {@code treeChecked}
     *  (the person form) also refused while the new name, or any alias the person keeps, is a name or
     *  alias on another sheet of the sheet's tree. */
    public Person update(String sheetId, long id, long version, PersonInput in, java.time.LocalDate today,
            boolean treeChecked) throws InvalidPersonException, PersonConflictException {
        Person current = find(sheetId, id);
        if (current == null) return null;
        if (current.version() != version) throw new PersonConflictException(current);
        checkGrade(sheetId, current, in);
        if (nameInUse(sheetId, in.name(), id) || aliasInUse(sheetId, in.name()))
            throw new InvalidPersonException(NAME_IN_USE);
        if (treeChecked && clashes(in.name(), current.aliases(), treeNames(sheetId)))
            throw new InvalidPersonException(NAME_IN_TREE);
        if (contactInUse(sheetId, in.contact(), id)) throw new InvalidPersonException(CONTACT_IN_USE);
        // Terms with a from-date are recorded from it; without one they replace the terms from the
        // beginning of time, unless left as the row showed them.
        boolean baseChange = in.termsFrom() == null && !Objects.equals(in.terms(), current.terms());
        Integer base = baseChange ? in.terms() : TermsFrom.base(current.termsDated());
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, terms_days = ?, contact = ?, tags = ?, version = version + 1"
                    + " WHERE id = ? AND sheet_id = ? AND version = ?",
                    in.name(), base, in.contact(), in.tags(), id, sheetId, version);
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
        if (in.termsFrom() != null) recordTerms(sheetId, id, in.terms(), in.termsFrom(), in.user());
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

    /** Flag the person with {@code reason} until {@code until} (inclusive), replacing any flag they
     *  had; null when no such person is on the sheet. */
    public Person flag(String sheetId, long id, String reason, java.time.LocalDate until) {
        int n = jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ? AND sheet_id = ?",
                reason, java.sql.Date.valueOf(until), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** Make {@code user} the person's approver (null clears it); null when no such person is on the sheet. */
    public Person approver(String sheetId, long id, String user) {
        int n = jdbc.update("UPDATE person SET approver = ? WHERE id = ? AND sheet_id = ?", user, id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** The date the person is retired from; null when not retired or not on the sheet. */
    public java.time.LocalDate retiredFrom(String sheetId, long id) {
        Person p = find(sheetId, id);
        return p == null || p.retiredFrom() == null ? null : java.time.LocalDate.parse(p.retiredFrom());
    }

    /**
     * Merge person {@code fromId} into {@code intoId} on the sheet. The merged person's claims move to
     * the other (numbers and dates kept, listed after the other's claims in the order they were added,
     * each keeping the figure a statement bound it to); their name and aliases become the other's aliases; their
     * patrons are added to the other's (not the other themselves, no repeats); anyone naming them as
     * patron names the other instead (not themselves, no repeats); their pool memberships move to the
     * other (shares added where the other is already a member) and their fixed period figures add to
     * the other's. Their statements join the other's (see {@link #joinStatements}). Their holds,
     * watchers, grades and contact are dropped with them.
     */
    public void merge(String sheetId, long fromId, long intoId, String user, java.time.LocalDate day) {
        Person from = find(sheetId, fromId);
        if (from == null) return;
        long mergeId = recordMerge(sheetId, fromId, intoId, user, day);
        jdbc.update("INSERT INTO person_merge_item (merge_id, kind, item_id)"
                + " SELECT ?, 'CLAIM', id FROM claim WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, fromId);
        jdbc.update("INSERT INTO person_merge_item (merge_id, kind, item_id)"
                + " SELECT ?, 'ALIAS', id FROM person_alias WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, fromId);
        // claims: listed after the other's as if added since, in the order they were added
        List<Long> claims = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, sheetId, fromId);
        Long max = jdbc.queryForObject("SELECT MAX(list_seq) FROM claim WHERE sheet_id = ?", Long.class, sheetId);
        long seq = max == null ? 0 : max;
        for (long claimId : claims) {
            seq++;
            jdbc.update("UPDATE claim SET person_id = ?, list_seq = ?"
                    + " WHERE id = ? AND sheet_id = ?", intoId, seq, claimId, sheetId);
        }
        // name and aliases
        GeneratedKeyHolder aliasKey = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person_alias (sheet_id, person_id, alias, created_by) VALUES (?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setLong(2, intoId);
            ps.setString(3, from.name());
            ps.setString(4, user);
            return ps;
        }, aliasKey);
        jdbc.update("UPDATE person_merge SET name_alias_id = ? WHERE id = ?",
                Objects.requireNonNull(aliasKey.getKey()).longValue(), mergeId);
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
        // crews: the other leads what they led and takes their memberships (not twice, never in a crew they lead)
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND crew_id IN (SELECT id FROM crew"
                + " WHERE sheet_id = ? AND (lead_id = ? OR id IN (SELECT crew_id FROM crew_member WHERE person_id = ?)))",
                fromId, sheetId, intoId, intoId);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE person_id = ?"
                + " AND crew_id IN (SELECT id FROM crew WHERE sheet_id = ?)", intoId, fromId, sheetId);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND crew_id IN (SELECT id FROM crew"
                + " WHERE sheet_id = ? AND lead_id = ?)", intoId, sheetId, intoId);
        // plans go on for the other person
        jdbc.update("UPDATE plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        // fixed period figures
        List<java.util.Map<String, Object>> totals = jdbc.queryForList(
                "SELECT period_id, cents, carried_cents FROM period_person_total WHERE person_id = ?", fromId);
        for (java.util.Map<String, Object> t : totals) {
            long periodId = ((Number) t.get("PERIOD_ID")).longValue();
            long cents = ((Number) t.get("CENTS")).longValue();
            long carried = ((Number) t.get("CARRIED_CENTS")).longValue();
            int n = jdbc.update("UPDATE period_person_total SET cents = cents + ?, carried_cents = carried_cents + ?"
                    + " WHERE period_id = ? AND person_id = ?", cents, carried, periodId, intoId);
            if (n == 0)
                jdbc.update("INSERT INTO period_person_total (period_id, person_id, cents, carried_cents) VALUES (?, ?, ?, ?)",
                        periodId, intoId, cents, carried);
        }
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", fromId);
        // opening balances go on for the other person
        jdbc.update("UPDATE opening_balance SET person_id = ? WHERE person_id = ?", intoId, fromId);
        joinStatements(sheetId, fromId, sheetId, intoId);
        // dropped with the merged person
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_grade WHERE person_id = ?", fromId);
        jdbc.update("DELETE FROM person_terms_from WHERE person_id = ?", fromId);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, fromId);
    }

    /** Keep the merged person's own row, dated grades and terms so the merge can be undone; the id of the record. */
    private long recordMerge(String sheetId, long fromId, long intoId, String user, java.time.LocalDate day) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        java.sql.Date on = java.sql.Date.valueOf(day == null ? java.time.LocalDate.now() : day);
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person_merge (sheet_id, from_id, into_id, merged_by, merged_on, name, grade, version,"
                    + " created_by, terms_days, contact, origin_sheet, tags, flag_reason, flag_until, approver, arrived_on)"
                    + " SELECT sheet_id, id, ?, ?, ?, name, grade, version, created_by, terms_days, contact, origin_sheet,"
                    + " tags, flag_reason, flag_until, approver, arrived_on FROM person WHERE sheet_id = ? AND id = ?",
                    new String[] {"ID"});
            ps.setLong(1, intoId);
            ps.setString(2, user);
            ps.setDate(3, on);
            ps.setString(4, sheetId);
            ps.setLong(5, fromId);
            return ps;
        }, keys);
        long mergeId = Objects.requireNonNull(keys.getKey()).longValue();
        jdbc.update("INSERT INTO person_merge_grade (merge_id, grade, from_date, set_by)"
                + " SELECT ?, grade, from_date, set_by FROM person_grade WHERE sheet_id = ? AND person_id = ?",
                mergeId, sheetId, fromId);
        jdbc.update("INSERT INTO person_merge_terms (merge_id, terms_days, from_date, set_by)"
                + " SELECT ?, terms_days, from_date, set_by FROM person_terms_from WHERE sheet_id = ? AND person_id = ?",
                mergeId, sheetId, fromId);
        return mergeId;
    }

    /** The last merge into a person on the sheet. */
    public record LastMerge(long id, long fromId, String fromName, String mergedBy, java.time.LocalDate mergedOn,
            boolean undone) {
    }

    /** The last merge into the person on the sheet (undone or not); null when none was made. */
    public LastMerge lastMergeInto(String sheetId, long intoId) {
        List<LastMerge> found = jdbc.query("SELECT id, from_id, name, merged_by, merged_on, undone FROM person_merge"
                + " WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC LIMIT 1",
                (rs, i) -> new LastMerge(rs.getLong("id"), rs.getLong("from_id"), rs.getString("name"),
                        rs.getString("merged_by"), rs.getDate("merged_on").toLocalDate(), rs.getBoolean("undone")),
                sheetId, intoId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether a person on the sheet has this name, or anyone has it as an
     *  alias other than the alias {@code exceptAliasId}. */
    public boolean nameTaken(String sheetId, String name, long exceptAliasId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        Integer a = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ? AND id <> ?",
                Integer.class, sheetId, key(name), exceptAliasId);
        return (n != null && n > 0) || (a != null && a > 0);
    }

    /** The alias the merge gave the other person for the merged person's name; -1 when none. */
    public long mergeNameAlias(long mergeId) {
        Long id = jdbc.queryForObject("SELECT name_alias_id FROM person_merge WHERE id = ?", Long.class, mergeId);
        return id == null ? -1 : id;
    }

    /**
     * Undo merge {@code mergeId}: the merged person is back on the sheet, as the same person, at the end
     * of the list, with their own row, dated grades and terms as they were when merged; the claims that
     * came from them and are still the other's go back to them (as they are now), as do their own
     * aliases; the alias the merge made of their name is dropped. Patron, pool, crew, plan and period
     * changes stay as they are.
     */
    public void undoMerge(String sheetId, long mergeId) {
        java.util.Map<String, Object> m = jdbc.queryForMap("SELECT * FROM person_merge WHERE id = ?", mergeId);
        long fromId = ((Number) m.get("FROM_ID")).longValue();
        long intoId = ((Number) m.get("INTO_ID")).longValue();
        Long pos = jdbc.queryForObject("SELECT MAX(list_pos) FROM person WHERE sheet_id = ?", Long.class, sheetId);
        jdbc.update("INSERT INTO person (id, sheet_id, name, grade, version, created_by, terms_days, contact, origin_sheet,"
                + " tags, flag_reason, flag_until, approver, arrived_on, list_pos)"
                + " SELECT from_id, sheet_id, name, grade, version + 1, created_by, terms_days, contact, origin_sheet,"
                + " tags, flag_reason, flag_until, approver, arrived_on, ? FROM person_merge WHERE id = ?",
                pos == null ? 0 : pos + 1, mergeId);
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by)"
                + " SELECT ?, ?, grade, from_date, set_by FROM person_merge_grade WHERE merge_id = ?",
                sheetId, fromId, mergeId);
        jdbc.update("INSERT INTO person_terms_from (sheet_id, person_id, terms_days, from_date, set_by)"
                + " SELECT ?, ?, terms_days, from_date, set_by FROM person_merge_terms WHERE merge_id = ?",
                sheetId, fromId, mergeId);
        Object nameAlias = m.get("NAME_ALIAS_ID");
        if (nameAlias != null)
            jdbc.update("DELETE FROM person_alias WHERE id = ? AND sheet_id = ? AND person_id = ?",
                    ((Number) nameAlias).longValue(), sheetId, intoId);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT item_id FROM person_merge_item WHERE merge_id = ? AND kind = 'ALIAS')",
                fromId, sheetId, intoId, mergeId);
        jdbc.update("UPDATE claim SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT item_id FROM person_merge_item WHERE merge_id = ? AND kind = 'CLAIM')",
                fromId, sheetId, intoId, mergeId);
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", mergeId);
    }

    /** Why the person cannot arrive on sheet {@code to}: their name, an alias or their contact is
     *  already a name, alias or contact there; null when nothing is in the way. */
    public String transferConflict(String to, Person p) {
        if (nameInUse(to, p.name(), -1) || aliasInUse(to, p.name()))
            return "That name is already in use on the other sheet.";
        for (String alias : p.aliases())
            if (nameInUse(to, alias, -1) || aliasInUse(to, alias))
                return "An alias of the person is already in use on the other sheet.";
        if (contactInUse(to, p.contact(), -1)) return "That contact is already in use on the other sheet.";
        return null;
    }

    /** The ids of the people on sheet {@code to} whose name or an alias equals, as names are compared,
     *  the arriving person's name or one of their aliases (in the order they were added). */
    public List<Long> transferMatches(String to, Person p) {
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        List<String> names = new java.util.ArrayList<>();
        names.add(p.name());
        names.addAll(p.aliases());
        for (String n : names) {
            ids.addAll(jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND name_key = LOWER(?) ORDER BY id",
                    Long.class, to, n));
            ids.addAll(jdbc.queryForList("SELECT person_id FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)"
                    + " ORDER BY person_id", Long.class, to, n));
        }
        return List.copyOf(ids);
    }

    /** A person on sheet {@code to} after a transfer: their id there, and the ids there of the claims
     *  that had a number, in the order they are to be numbered. */
    public record Transferred(long id, List<Long> toNumber, List<String> oldNumbers, List<Long> arrived) {
    }

    /** After a transfer numbered the person's claims afresh, point the claims that correct or were
     *  split from one of them at its new number (old number to new). */
    public void renumberLinks(String sheetId, Transferred moved, java.util.Map<String, String> numbers) {
        for (java.util.Map<String, Object> r : jdbc.queryForList(
                "SELECT id, corrects_number, split_from FROM claim WHERE sheet_id = ? AND person_id = ?", sheetId, moved.id())) {
            long id = ((Number) r.get("ID")).longValue();
            if (!moved.arrived().contains(id)) continue; // the claims already there keep their links
            String corrects = (String) r.get("CORRECTS_NUMBER");
            String split = (String) r.get("SPLIT_FROM");
            if (corrects != null && numbers.containsKey(corrects))
                jdbc.update("UPDATE claim SET corrects_number = ? WHERE id = ?", numbers.get(corrects), id);
            if (split != null && numbers.containsKey(split))
                jdbc.update("UPDATE claim SET split_from = ? WHERE id = ?", numbers.get(split), id);
        }
    }

    /**
     * Move the person from sheet {@code from} to sheet {@code to}: a new person there with their name,
     * first grade, every grade with its from-date, terms, contact and aliases; their claims with their
     * status, dates, notes, tags, frozen figures, logs and comments (listed in the same order, after the
     * other sheet's), each keeping the figure a statement bound it to, without its reference, settle
     * batch or number. Their statements go with them (see {@link #joinStatements}), and so do their plans.
     * The claims that had a number are returned to be numbered on the other sheet in the order they
     * were opened (the sheet's today when each was opened, then the order they were added). The person
     * then leaves {@code from} entirely: statements, holds, watches, patron links (both ways), pool
     * memberships and fixed period figures are dropped.
     */
    public Transferred transfer(String from, long personId, String to, String user) {
        return transfer(from, personId, to, user, null);
    }

    /**
     * As {@link #transfer(String, long, String, String)}, but when {@code intoId} is given the person is
     * merged on arrival into that person on sheet {@code to}, as a merge does: their claims are listed
     * after the other's, their name and aliases join the other's aliases, and their grades, terms and
     * contact are dropped (as are their fixed figures); their statements join the other's.
     */
    public Transferred transfer(String from, long personId, String to, String user, Long intoId) {
        Person p = find(from, personId);
        if (p == null) return null;
        long newId = intoId == null ? arrive(from, personId, to, user, p) : intoId;
        if (intoId != null) {
            List<String> have = new java.util.ArrayList<>(aliasesOf(to, intoId));
            Person into = find(to, intoId);
            if (into != null) have.add(into.name());
            List<String> joining = new java.util.ArrayList<>();
            joining.add(p.name());
            joining.addAll(jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                    String.class, from, personId));
            for (String a : joining) {
                if (have.contains(a)) continue;
                jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by) VALUES (?, ?, ?, ?)",
                        to, intoId, a, user);
                have.add(a);
            }
        }
        return moveClaims(from, personId, to, newId);
    }

    /** A new person on sheet {@code to} with the person's name, grades, terms, contact and aliases. */
    private long arrive(String from, long personId, String to, String user, Person p) {
        String firstGrade = jdbc.queryForObject("SELECT grade FROM person WHERE sheet_id = ? AND id = ?",
                String.class, from, personId);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, created_by, terms_days, contact, origin_sheet, tags) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setString(1, to);
            ps.setString(2, p.name());
            ps.setString(3, firstGrade);
            ps.setString(4, user);
            Integer base = TermsFrom.base(p.termsDated());
            if (base == null) ps.setNull(5, java.sql.Types.INTEGER);
            else ps.setInt(5, base);
            ps.setString(6, p.contact());
            ps.setString(7, from);
            ps.setString(8, PersonInput.stored(p.tags()));
            return ps;
        }, keys);
        long newId = Objects.requireNonNull(keys.getKey()).longValue();
        jdbc.update("UPDATE person SET list_pos = id WHERE id = ?", newId);
        recordTags(to, PersonInput.stored(p.tags()));
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by, set_at)"
                + " SELECT ?, ?, grade, from_date, set_by, set_at FROM person_grade WHERE person_id = ?",
                to, newId, personId);
        jdbc.update("INSERT INTO person_terms_from (sheet_id, person_id, terms_days, from_date, set_by, set_at)"
                + " SELECT ?, ?, terms_days, from_date, set_by, set_at FROM person_terms_from WHERE person_id = ?",
                to, newId, personId);
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by, created_at)"
                + " SELECT ?, ?, alias, created_by, created_at FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                to, newId, from, personId);
        return newId;
    }

    /**
     * The statements of person {@code fromId} on sheet {@code from} become those of person
     * {@code intoId} on sheet {@code to}, so the receiving person's count is their own plus the
     * other's. The receiving person's last statement stays theirs: their own statements are listed
     * after the joining ones (in their order); having none, the other's last becomes theirs.
     */
    private void joinStatements(String from, long fromId, String to, long intoId) {
        List<Long> own = jdbc.queryForList("SELECT id FROM statement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, to, intoId);
        String copy = "INSERT INTO statement (sheet_id, person_id, due_total, claims, taken_on, taken_by, taken_at)"
                + " SELECT ?, ?, due_total, claims, taken_on, taken_by, taken_at FROM statement WHERE id = ?";
        for (long id : jdbc.queryForList("SELECT id FROM statement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, from, fromId)) {
            jdbc.update(copy, to, intoId, id);
            jdbc.update("DELETE FROM statement WHERE id = ?", id);
        }
        for (long id : own) {
            jdbc.update(copy, to, intoId, id);
            jdbc.update("DELETE FROM statement WHERE id = ?", id);
        }
    }

    private Transferred moveClaims(String from, long personId, String to, long newId) {
        // claims, in the order they are listed, after the other sheet's
        record Moved(long oldId, long newId, String number, java.time.LocalDate openedOn) {
        }
        List<java.util.Map<String, Object>> claims = jdbc.queryForList(
                "SELECT id, number, claim_date FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY list_seq, id",
                from, personId);
        Long max = jdbc.queryForObject("SELECT MAX(list_seq) FROM claim WHERE sheet_id = ?", Long.class, to);
        long seq = max == null ? 0 : max;
        List<Moved> moved = new java.util.ArrayList<>();
        List<Long> arrived = new java.util.ArrayList<>();
        java.util.Map<String, String> numbers = new java.util.HashMap<>();
        for (java.util.Map<String, Object> c : claims) {
            long oldId = ((Number) c.get("ID")).longValue();
            seq++;
            GeneratedKeyHolder ck = new GeneratedKeyHolder();
            final long listSeq = seq;
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by, created_at,"
                        + " status, due_cents, opened_by, stated, stated_cents, stated_whole, corrects_number, due_by, due_by_set, deferred_until,"
                        + " proofs, photo_proofs, split_from, late_entry, reminded_on, escalated, waived, held, tags, void_reason, edited_by, terms_days, list_seq, added_seq)"
                        + " SELECT ?, ?, amount_cents, claim_date, note, created_by, created_at,"
                        + " status, due_cents, opened_by, stated, stated_cents, stated_whole, corrects_number, due_by, due_by_set, deferred_until,"
                        + " proofs, photo_proofs, split_from, late_entry, reminded_on, escalated, waived, held, tags, void_reason, edited_by, terms_days, ?, COALESCE(added_seq, id)"
                        + " FROM claim WHERE id = ? AND sheet_id = ?",
                        new String[] {"ID"});
                ps.setString(1, to);
                ps.setLong(2, newId);
                ps.setLong(3, listSeq);
                ps.setLong(4, oldId);
                ps.setString(5, from);
                return ps;
            }, ck);
            long claimId = Objects.requireNonNull(ck.getKey()).longValue();
            arrived.add(claimId);
            jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due)"
                    + " SELECT ?, ?, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                    to, claimId, from, oldId);
            jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, body)"
                    + " SELECT ?, ?, by_user, on_date, body FROM claim_comment WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                    to, claimId, from, oldId);
            jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit_cents)"
                    + " SELECT ?, ?, label, qty, unit_cents FROM claim_line WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                    to, claimId, from, oldId);
            String tags = jdbc.queryForObject("SELECT tags FROM claim WHERE id = ?", String.class, claimId);
            if (tags != null)
                for (String t : tags.split(","))
                    if (!t.isBlank())
                        jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", to, t.trim());
            String number = (String) c.get("NUMBER");
            if (number != null) {
                List<java.sql.Date> opened = jdbc.queryForList("SELECT on_date FROM claim_log WHERE sheet_id = ?"
                        + " AND claim_id = ? AND status = 'OPEN' ORDER BY id FETCH FIRST 1 ROW ONLY",
                        java.sql.Date.class, from, oldId);
                java.time.LocalDate on = opened.isEmpty() ? ((java.sql.Date) c.get("CLAIM_DATE")).toLocalDate()
                        : opened.get(0).toLocalDate();
                moved.add(new Moved(oldId, claimId, number, on));
            }
        }
        moved.sort(java.util.Comparator.comparing(Moved::openedOn).thenComparingLong(Moved::oldId));
        // plans go on for the person on the other sheet, each date made still pointing at its claim
        List<Long> oldIds = claims.stream().map(c -> ((Number) c.get("ID")).longValue()).toList();
        for (int i = 0; i < oldIds.size(); i++)
            jdbc.update("UPDATE plan_claim SET claim_id = ? WHERE claim_id = ? AND plan_id IN"
                    + " (SELECT id FROM plan WHERE sheet_id = ? AND person_id = ?)", arrived.get(i), oldIds.get(i), from, personId);
        jdbc.update("UPDATE plan SET sheet_id = ?, person_id = ? WHERE sheet_id = ? AND person_id = ?", to, newId, from, personId);
        // the person leaves this sheet entirely
        List<Long> oldClaims = claims.stream().map(c -> ((Number) c.get("ID")).longValue()).toList();
        for (long claimId : oldClaims) {
            jdbc.update("DELETE FROM claim_log WHERE claim_id = ?", claimId);
            jdbc.update("DELETE FROM claim_comment WHERE claim_id = ?", claimId);
            jdbc.update("DELETE FROM claim_line WHERE claim_id = ?", claimId);
            jdbc.update("DELETE FROM claim_share WHERE claim_id = ?", claimId);
        }
        // shares this person held of other people's claims end with them leaving the sheet
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM claim WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", personId, personId);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ?", personId);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ?", personId);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", personId);
        jdbc.update("DELETE FROM opening_balance WHERE person_id = ?", personId);
        joinStatements(from, personId, to, newId);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", from, personId);
        jdbc.update("DELETE FROM person_grade WHERE person_id = ?", personId);
        jdbc.update("DELETE FROM person_terms_from WHERE person_id = ?", personId);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", from, personId);
        return new Transferred(newId, moved.stream().map(Moved::newId).toList(),
                moved.stream().map(Moved::number).toList(), List.copyOf(arrived));
    }
}
