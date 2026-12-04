package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/**
 * The stored people, kept per sheet and listed by their position (a new person goes to the end). A name is unique on its
 * sheet, compared without regard to case (names are stored already trimmed).
 */
@Service
public class PersonStore {

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public PersonStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    private static final String COLUMNS = "id, name, grade, version, statement_count, stated_total, statement_date, retired_from, terms, contact, origin, tags, flag_reason, flag_until, approver";

    private static Person row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.math.BigDecimal total = rs.getBigDecimal(6);
        java.sql.Date date = rs.getDate(7);
        java.sql.Date retired = rs.getDate(8);
        return new Person(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                total == null ? null : total.setScale(2).toPlainString(),
                date == null ? null : date.toLocalDate().toString(),
                retired == null ? null : retired.toLocalDate().toString(), false, List.of(), List.of(), List.of(),
                (Integer) rs.getObject(9, Integer.class), rs.getString(10), List.of(), false, rs.getString(11), List.of(), rs.getString(12), List.of(), List.of(),
                rs.getString(13), rs.getDate(14) == null ? null : rs.getDate(14).toLocalDate().toString(), rs.getString(15));
    }

    /** The sheet the person of this name (compared as names are) on the sheet was transferred from; null: none. */
    public String originOf(String sheetId, String name) {
        List<String> found = jdbc.queryForList("SELECT origin FROM person WHERE sheet_id = ? AND name_key = ?",
                String.class, sheetId, nameKey(name));
        return found.isEmpty() ? null : found.get(0);
    }

    public List<Person> list(String sheetId) {
        List<Person> people = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
                PersonStore::row, sheetId);
        java.util.Map<Long, List<Long>> patrons = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY person_id, named",
                (java.sql.ResultSet rs) -> {
                    patrons.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(rs.getLong(2));
                }, sheetId);
        java.util.Map<Long, List<GradeFrom>> grades = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ?"
                + " ORDER BY person_id, from_date NULLS FIRST, id",
                (java.sql.ResultSet rs) -> {
                    grades.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(grade(rs));
                }, sheetId);
        java.util.Map<Long, List<HoldSpan>> holds = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY person_id, id",
                (java.sql.ResultSet rs) -> {
                    holds.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(hold(rs));
                }, sheetId);
        java.util.Map<Long, List<String>> aliases = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ? ORDER BY person_id, alias_key, alias",
                (java.sql.ResultSet rs) -> {
                    aliases.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(rs.getString(2));
                }, sheetId);
        java.util.Map<Long, List<RetirementSpan>> retirements = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY person_id, id",
                (java.sql.ResultSet rs) -> {
                    retirements.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(retirement(rs));
                }, sheetId);
        java.util.Map<Long, List<String>> snapshots = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, day_left, due_total FROM person_snapshot WHERE sheet_id = ? ORDER BY person_id, id",
                (java.sql.ResultSet rs) -> {
                    snapshots.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(snapshot(rs));
                }, sheetId);
        java.util.Map<Long, List<String>> statements = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, statement_date, due_total FROM person_statement WHERE sheet_id = ?"
                + " ORDER BY person_id, seq, id",
                (java.sql.ResultSet rs) -> {
                    statements.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(statementLine(rs));
                }, sheetId);
        java.util.Map<Long, List<TermsFrom>> dated = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, terms FROM person_terms_dated WHERE sheet_id = ? ORDER BY person_id, from_date",
                (java.sql.ResultSet rs) -> {
                    dated.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(termsFrom(rs));
                }, sheetId);
        String today = sheets.today(sheetId).toString();
        java.util.Set<String> treeKeys = treeKeys(sheetId);
        return people.stream().map(p -> withTermsOn(complete(p, patrons.getOrDefault(p.id(), List.of()),
                grades.getOrDefault(p.id(), List.of()), holds.getOrDefault(p.id(), List.of()),
                aliases.getOrDefault(p.id(), List.of()), retirements.getOrDefault(p.id(), List.of()),
                snapshots.getOrDefault(p.id(), List.of()), statements.getOrDefault(p.id(), List.of()), today,
                treeKeys), dated.getOrDefault(p.id(), List.of()), today)).toList();
    }

    /** Terms recorded for a person from a date (yyyy-mm-dd); null terms: none from that date. */
    public record TermsFrom(String from, Integer terms) {
    }

    private static TermsFrom termsFrom(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new TermsFrom(rs.getDate(2).toLocalDate().toString(), (Integer) rs.getObject(3, Integer.class));
    }

    /** A person's dated terms, oldest from-date first. */
    private List<TermsFrom> datedTermsOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, from_date, terms FROM person_terms_dated WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date", (rs, i) -> termsFrom(rs), sheetId, personId);
    }

    /**
     * The person's own terms in force on a date (yyyy-mm-dd) given their terms from the beginning of time and
     * their dated terms: those with the latest from-date on or before it, else those from the beginning of time.
     */
    public static Integer termsOn(Integer always, List<TermsFrom> dated, String date) {
        TermsFrom best = null;
        for (TermsFrom t : dated) {
            if (t.from().compareTo(date) <= 0 && (best == null || best.from().compareTo(t.from()) <= 0)) {
                best = t;
            }
        }
        return best == null ? always : best.terms();
    }

    /** The person's own terms (whole days; null: none) in force on a date, as a claim dated on it is due by. */
    public Integer termsOn(String sheetId, long personId, java.time.LocalDate date) {
        List<Integer> always = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getObject(1, Integer.class), personId, sheetId);
        return termsOn(always.isEmpty() ? null : always.get(0), datedTermsOf(sheetId, personId), date.toString());
    }

    /**
     * Everything recorded of a person's own terms (from the beginning of time, and each from its date), so a
     * save can tell whether it changed them.
     */
    public String termsRecord(String sheetId, long personId) {
        List<Integer> always = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getObject(1, Integer.class), personId, sheetId);
        return (always.isEmpty() ? "-" : String.valueOf(always.get(0))) + " " + datedTermsOf(sheetId, personId);
    }

    /** The person showing the terms in force on the sheet's today (the row stores those from the beginning of time). */
    private static Person withTermsOn(Person p, List<TermsFrom> dated, String today) {
        if (p == null || dated.isEmpty()) {
            return p;
        }
        Integer terms = termsOn(p.terms(), dated, today);
        return new Person(p.id(), p.name(), p.grade(), p.version(), p.statementCount(), p.statedTotal(),
                p.statementDate(), p.retiredFrom(), p.held(), p.patronIds(), p.grades(), p.holds(), terms, p.contact(),
                p.aliases(), p.clashing(), p.origin(), p.retirements(), p.tags(), p.snapshots(), p.statements(),
                p.flagReason(), p.flagUntil(), p.approver());
    }

    /** Record a person's terms (null: none) from a date, replacing those recorded from that same date. */
    private void recordTerms(String sheetId, long personId, Integer terms, java.time.LocalDate from) {
        java.sql.Date date = java.sql.Date.valueOf(from);
        int n = jdbc.update("UPDATE person_terms_dated SET terms = ? WHERE sheet_id = ? AND person_id = ? AND from_date = ?",
                terms, sheetId, personId, date);
        if (n == 0) {
            jdbc.update("INSERT INTO person_terms_dated (sheet_id, person_id, from_date, terms) VALUES (?, ?, ?, ?)",
                    sheetId, personId, date, terms);
        }
    }

    private static GradeFrom grade(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate(3);
        return new GradeFrom(rs.getString(2), from == null ? null : from.toLocalDate().toString());
    }

    private static HoldSpan hold(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Date from = rs.getDate(2);
        java.sql.Date to = rs.getDate(3);
        return new HoldSpan(from == null ? null : from.toLocalDate().toString(),
                to == null ? null : to.toLocalDate().toString());
    }

    private static RetirementSpan retirement(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new RetirementSpan(rs.getDate(2).toLocalDate().toString(), rs.getDate(3).toLocalDate().toString());
    }

    private static String snapshot(java.sql.ResultSet rs) throws java.sql.SQLException {
        return rs.getDate(2).toLocalDate() + " " + rs.getString(3);
    }

    private static String statementLine(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.math.BigDecimal due = rs.getBigDecimal(3);
        return rs.getDate(2).toLocalDate() + " " + (due == null ? "n/a" : due.setScale(2).toPlainString());
    }

    /** A person's statement lines (each still standing), in the order taken. */
    private List<String> statementsOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, statement_date, due_total FROM person_statement WHERE sheet_id = ?"
                + " AND person_id = ? ORDER BY seq, id", (rs, i) -> statementLine(rs), sheetId, personId);
    }

    /** A person's snapshot lines, oldest first. */
    private List<String> snapshotsOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, day_left, due_total FROM person_snapshot WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", (rs, i) -> snapshot(rs), sheetId, personId);
    }

    /** Store one SNAPSHOT written for a person: the day being left and their due-total then ("n/a" kept as is). */
    public void recordSnapshot(String sheetId, long personId, java.time.LocalDate dayLeft, String dueTotal) {
        jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, day_left, due_total) VALUES (?, ?, ?, ?)",
                sheetId, personId, java.sql.Date.valueOf(dayLeft), dueTotal);
    }

    /** A person's past retirements, oldest first. */
    private List<RetirementSpan> retirementsOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", (rs, i) -> retirement(rs), sheetId, personId);
    }

    /** The person with their patrons, grades and holds, showing the grade in force on the sheet's today. */
    private static Person complete(Person p, List<Long> patronIds, List<GradeFrom> grades, List<HoldSpan> holds,
            List<String> aliases, List<RetirementSpan> retirements, List<String> snapshots, List<String> statements, String today,
            java.util.Set<String> treeKeys) {
        boolean clashing = treeKeys.contains(nameKey(p.name()))
                || aliases.stream().anyMatch(a -> treeKeys.contains(nameKey(a)));
        String grade = grades.isEmpty() ? p.grade() : GradeFrom.on(grades, today);
        return new Person(p.id(), p.name(), grade == null ? p.grade() : grade, p.version(), p.statementCount(),
                p.statedTotal(), p.statementDate(), p.retiredFrom(), !holds.isEmpty(), List.copyOf(patronIds),
                List.copyOf(grades), List.copyOf(holds), p.terms(), p.contact(), List.copyOf(aliases), clashing, p.origin(),
                List.copyOf(retirements), p.tags(), List.copyOf(snapshots), List.copyOf(statements),
                p.flagReason(), p.flagUntil(), p.approver());
    }

    /** A person's holds, oldest first. */
    private List<HoldSpan> holdsOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", (rs, i) -> hold(rs), sheetId, personId);
    }

    /** A person's aliases, sorted as names are compared. */
    private List<String> aliasesOf(String sheetId, long personId) {
        return jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY alias_key, alias", String.class, sheetId, personId);
    }

    static final String ALIAS_TAKEN = "That alias is already in use on this sheet.";

    /** Give a person an alias (trimmed); refused when it equals, as names are compared, any name or alias on the sheet. */
    public Person addAlias(String sheetId, Person person, String alias) throws InvalidSheetRequestException {
        String key = nameKey(alias);
        Integer n = jdbc.queryForObject("SELECT (SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ?)"
                + " + (SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ?)", Integer.class,
                sheetId, key, sheetId, key);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(ALIAS_TAKEN);
        }
        if (usedInTree(sheetId, key)) {
            throw new InvalidSheetRequestException(TREE_TAKEN);
        }
        try {
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, alias_key) VALUES (?, ?, ?, ?)",
                    sheetId, person.id(), alias.trim(), key);
        } catch (DuplicateKeyException e) {
            throw new InvalidSheetRequestException(ALIAS_TAKEN);
        }
        return find(sheetId, person.id());
    }

    /** A person's grades, by from-date (the one from the start first). */
    private List<GradeFrom> gradesOf(String sheetId, long personId) {
        return jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date NULLS FIRST, id", (rs, i) -> grade(rs), sheetId, personId);
    }

    private Person withPatrons(String sheetId, Person p) {
        return p == null ? null
                : withTermsOn(complete(p, jdbc.queryForList(
                        "SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ? ORDER BY named",
                        Long.class, sheetId, p.id()), gradesOf(sheetId, p.id()), holdsOf(sheetId, p.id()),
                        aliasesOf(sheetId, p.id()), retirementsOf(sheetId, p.id()), snapshotsOf(sheetId, p.id()), statementsOf(sheetId, p.id()), sheets.today(sheetId).toString(),
                        treeKeys(sheetId)), datedTermsOf(sheetId, p.id()), sheets.today(sheetId).toString());
    }

    /** Record a grade for a person from a date (null: from the start), replacing one from that same date. */
    private void recordGrade(String sheetId, long personId, String grade, java.time.LocalDate from) {
        java.sql.Date date = from == null ? null : java.sql.Date.valueOf(from);
        int n = jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date IS NOT DISTINCT FROM ?", grade, sheetId, personId, date);
        if (n == 0) {
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) VALUES (?, ?, ?, ?)",
                    sheetId, personId, grade, date);
        }
        jdbc.update("INSERT INTO person_grade_history (sheet_id, person_id, grade, from_date, made_on) VALUES (?, ?, ?, ?, ?)",
                sheetId, personId, grade, date, java.sql.Date.valueOf(sheets.today(sheetId)));
    }

    /**
     * A retroactive grade merge for one person: every grade record of theirs on the merged grade becomes the other
     * grade, whatever its from-date (each rewrite recorded in the as-of history as made on the sheet's today).
     */
    public void regradeAll(String sheetId, long personId, String from, String into) {
        java.sql.Date today = java.sql.Date.valueOf(sheets.today(sheetId));
        List<java.time.LocalDate> dates = jdbc.query("SELECT from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND grade = ? ORDER BY from_date NULLS FIRST, id", (rs, i) -> {
                    java.sql.Date d = rs.getDate(1);
                    return d == null ? null : d.toLocalDate();
                }, sheetId, personId, from);
        if (dates.isEmpty()) {
            return;
        }
        jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ? AND grade = ?",
                into, sheetId, personId, from);
        jdbc.update("UPDATE person SET grade = ? WHERE sheet_id = ? AND id = ? AND grade = ?",
                into, sheetId, personId, from);
        for (java.time.LocalDate d : dates) {
            jdbc.update("INSERT INTO person_grade_history (sheet_id, person_id, grade, from_date, made_on) VALUES (?, ?, ?, ?, ?)",
                    sheetId, personId, into, d == null ? null : java.sql.Date.valueOf(d), today);
        }
    }

    static final String SELF_PATRON ="A person cannot be their own patron.";
    static final String PATRON_TAKEN = "That person is already a patron.";

    /** Name another person on the sheet as the person's patron; refused for themselves or one already named. */
    public Person addPatron(String sheetId, Person person, Person patron) throws InvalidSheetRequestException {
        if (person.id() == patron.id()) {
            throw new InvalidSheetRequestException(SELF_PATRON);
        }
        try {
            int n = jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) SELECT ?, ?, ? FROM DUAL"
                    + " WHERE NOT EXISTS (SELECT 1 FROM person_patron WHERE person_id = ? AND patron_id = ?)",
                    sheetId, person.id(), patron.id(), person.id(), patron.id());
            if (n == 0) {
                throw new InvalidSheetRequestException(PATRON_TAKEN);
            }
        } catch (DuplicateKeyException e) {
            throw new InvalidSheetRequestException(PATRON_TAKEN);
        }
        return find(sheetId, person.id());
    }

    /** Each person's place in the sheet's list (0 for the top), by id. */
    public java.util.Map<Long, Integer> positions(String sheetId) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_pos, id", Long.class,
                sheetId);
        java.util.Map<Long, Integer> at = new java.util.HashMap<>();
        for (int i = 0; i < ids.size(); i++) at.put(ids.get(i), i);
        return at;
    }

    static final String TOP = "The top person cannot move up.";
    static final String BOTTOM = "The bottom person cannot move down.";

    /**
     * Swap a person with the one above (up) or below in the sheet's list; answers their new position,
     * counting from 1. Refused for the top person moving up or the bottom one moving down.
     */
    public int move(String sheetId, long id, boolean up) throws InvalidSheetRequestException {
        List<long[]> order = jdbc.query("SELECT id, list_pos FROM person WHERE sheet_id = ? ORDER BY list_pos, id FOR UPDATE",
                (rs, i) -> new long[] { rs.getLong(1), rs.getLong(2) }, sheetId);
        int at = -1;
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i)[0] == id) at = i;
        }
        if (at < 0) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        int other = up ? at - 1 : at + 1;
        if (other < 0) {
            throw new InvalidSheetRequestException(TOP);
        }
        if (other >= order.size()) {
            throw new InvalidSheetRequestException(BOTTOM);
        }
        long[] me = order.get(at);
        long[] them = order.get(other);
        long mine = me[1];
        long theirs = them[1];
        jdbc.update("UPDATE person SET list_pos = ? WHERE sheet_id = ? AND id = ?", theirs, sheetId, me[0]);
        jdbc.update("UPDATE person SET list_pos = ? WHERE sheet_id = ? AND id = ?", mine, sheetId, them[0]);
        return other + 1;
    }

    /** One person on the sheet as stored now; null when there is no such person. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ?",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : withPatrons(sheetId, found.get(0));
    }

    /**
     * The person on the sheet with this name or alias (compared trimmed, without regard to case); null
     * when none.
     */
    public Person findByName(String sheetId, String name) {
        String key = nameKey(name);
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND (name_key = ?"
                + " OR id IN (SELECT person_id FROM person_alias WHERE sheet_id = ? AND alias_key = ?))",
                PersonStore::row, sheetId, key, sheetId, key);
        return found.isEmpty() ? null : withPatrons(sheetId, found.get(0));
    }

    /** The sheet-today a transfer brought the person to the sheet; null when they did not arrive by transfer. */
    public java.time.LocalDate arrivedOn(String sheetId, long id) {
        List<java.sql.Date> found = jdbc.query("SELECT arrived_on FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> rs.getDate(1), sheetId, id);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** Flag a person with a reason until a date, replacing any flag they had; null when there is no such person. */
    public Person flag(String sheetId, long id, String reason, java.time.LocalDate until) {
        int n = jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ?, version = version + 1 WHERE id = ? AND sheet_id = ?",
                reason, java.sql.Date.valueOf(until), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }


    /** Set a person's approver (null: none); null when there is no such person. */
    public Person setApprover(String sheetId, long id, String approver) {
        int n = jdbc.update("UPDATE person SET approver = ?, version = version + 1 WHERE id = ? AND sheet_id = ?",
                approver, id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** A person's approver (null: none, or no such person). */
    public String approverOf(String sheetId, long id) {
        List<String> found = jdbc.query("SELECT approver FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> rs.getString(1), sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    public static final String NO_PERSON = "No such person on this sheet.";

    static final String CLAIM_IN_PAST_RETIREMENT = "This person was retired from %s to %s: a claim cannot be dated between.";

    static final String CLAIM_AFTER_RETIREMENT = "This person is retired from %s: a claim cannot be dated after that.";

    /**
     * Retire a person on the sheet from a date (a person with a date set counts as retired, whatever
     * the date); null when there is no such person.
     */
    public Person retire(String sheetId, long id, java.time.LocalDate from) {
        int n = jdbc.update("UPDATE person SET retired_from = ?, retired_on = ?, version = version + 1 WHERE id = ? AND sheet_id = ?",
                java.sql.Date.valueOf(from), java.sql.Date.valueOf(sheets.today(sheetId)), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /**
     * Unretire a retired person on a date: they are no longer retired, and the retirement is kept as a past one
     * from the date retired from to the date unretired.
     */
    public Person unretire(String sheetId, long id, java.time.LocalDate from, java.time.LocalDate on) {
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                sheetId, id, java.sql.Date.valueOf(from), java.sql.Date.valueOf(on));
        jdbc.update("UPDATE person SET retired_from = NULL, retired_on = NULL, version = version + 1"
                + " WHERE id = ? AND sheet_id = ?", id, sheetId);
        return find(sheetId, id);
    }

    /**
     * Add a hold on a person from a date to an optional date (null: open-ended); null when there is no
     * such person.
     */
    public Person addHold(String sheetId, long id, java.time.LocalDate from, java.time.LocalDate to) {
        int n = jdbc.update("UPDATE person SET version = version + 1 WHERE id = ? AND sheet_id = ?", id, sheetId);
        if (n == 0) {
            return null;
        }
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, made_on) VALUES (?, ?, ?, ?, ?)",
                sheetId, id, java.sql.Date.valueOf(from), to == null ? null : java.sql.Date.valueOf(to),
                java.sql.Date.valueOf(sheets.today(sheetId)));
        return find(sheetId, id);
    }

    /**
     * Refuse a claim for the person dated after the date they are retired from, or dated after the from and
     * before the to of one of their past retirements.
     */
    public void refuseIfRetiredBefore(String sheetId, long personId, java.time.LocalDate date)
            throws InvalidSheetRequestException {
        String day = date.toString();
        for (RetirementSpan r : retirementsOf(sheetId, personId)) {
            if (r.excludes(day)) {
                throw new InvalidSheetRequestException(String.format(CLAIM_IN_PAST_RETIREMENT, r.from(), r.to()));
            }
        }
        List<java.sql.Date> found = jdbc.query("SELECT retired_from FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> rs.getDate(1), sheetId, personId);
        if (found.isEmpty() || found.get(0) == null) {
            return;
        }
        java.time.LocalDate from = found.get(0).toLocalDate();
        if (date.isAfter(from)) {
            throw new InvalidSheetRequestException(String.format(CLAIM_AFTER_RETIREMENT, from));
        }
    }

    static final String NAME_TAKEN = "That name is already in use on this sheet.";

    /** The form a name is compared in: trimmed and lower-cased. */
    static String nameKey(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private void checkNameFree(String sheetId, String nameKey, Long exceptId) throws InvalidSheetRequestException {
        Integer n = exceptId == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ?",
                        Integer.class, sheetId, nameKey)
                : jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ? AND id <> ?",
                        Integer.class, sheetId, nameKey, exceptId);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
        Integer a = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ?",
                Integer.class, sheetId, nameKey);
        if (a != null && a > 0) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
        if (usedInTree(sheetId, nameKey)) {
            throw new InvalidSheetRequestException(TREE_TAKEN);
        }
    }

    static final String TREE_TAKEN = "That name is already a name or alias on another sheet of this sheet's tree.";
    static final String ALIAS_CLASHES = "An alias of this person is already a name or alias on another sheet of this sheet's tree.";

    /**
     * The other sheets of the sheet's tree, among those that exist: its ancestors and its descendants (and
     * theirs), stopping at a repeat.
     */
    public List<String> treeOf(String sheetId) {
        java.util.Map<String, String> parents = new java.util.HashMap<>();
        jdbc.query("SELECT id, parent FROM sheet", (java.sql.ResultSet rs) -> {
            String parent = rs.getString(2);
            parents.put(rs.getString(1), parent == null || parent.isEmpty() ? null : parent);
        });
        java.util.LinkedHashSet<String> tree = new java.util.LinkedHashSet<>();
        String at = parents.get(sheetId);
        while (at != null && !at.equals(sheetId) && parents.containsKey(at) && tree.add(at)) {
            at = parents.get(at);
        }
        java.util.Map<String, List<String>> children = new java.util.HashMap<>();
        parents.forEach((id, parent) -> {
            if (parent != null) {
                children.computeIfAbsent(parent, k -> new java.util.ArrayList<>()).add(id);
            }
        });
        java.util.Deque<String> todo = new java.util.ArrayDeque<>(children.getOrDefault(sheetId, List.of()));
        while (!todo.isEmpty()) {
            String c = todo.pop();
            if (!c.equals(sheetId) && tree.add(c)) {
                todo.addAll(children.getOrDefault(c, List.of()));
            }
        }
        return List.copyOf(tree);
    }

    /** Every name and alias (as names are compared) on the other sheets of the sheet's tree. */
    private java.util.Set<String> treeKeys(String sheetId) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String other : treeOf(sheetId)) {
            keys.addAll(jdbc.queryForList("SELECT name_key FROM person WHERE sheet_id = ?", String.class, other));
            keys.addAll(jdbc.queryForList("SELECT alias_key FROM person_alias WHERE sheet_id = ?", String.class, other));
        }
        return keys;
    }

    /** Whether the key (as names are compared) is a name or alias on another sheet of the sheet's tree. */
    public boolean usedInTree(String sheetId, String key) {
        return treeKeys(sheetId).contains(key);
    }

    static final String CONTACT_TAKEN = "That contact is already in use on this sheet.";

    private void checkContactFree(String sheetId, String contact, Long exceptId) throws InvalidSheetRequestException {
        if (contact == null) {
            return;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ?"
                + " AND id IS DISTINCT FROM ?", Integer.class, sheetId, contact, exceptId);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(CONTACT_TAKEN);
        }
    }

    /** The exception a duplicate key stands for: a contact taken when the contact is, else a name taken. */
    private InvalidSheetRequestException duplicate(DuplicateKeyException e) {
        String m = String.valueOf(e.getMessage()).toUpperCase(Locale.ROOT);
        return new InvalidSheetRequestException(m.contains("PERSON_SHEET_CONTACT") ? CONTACT_TAKEN : NAME_TAKEN);
    }

    /** Refuse, writing nothing, when the person's name or contact is already taken as an add would find it. */
    public void checkAddable(String sheetId, PersonFields fields) throws InvalidSheetRequestException {
        refuseRetiredGrade(sheetId, fields.grade());
        checkNameFree(sheetId, nameKey(fields.name()), null);
        checkContactFree(sheetId, fields.contact(), null);
    }

    /** Refuse, writing nothing, when an update of the person to these fields would be refused for a clash. */
    public void checkUpdatable(String sheetId, long id, PersonFields fields) throws InvalidSheetRequestException {
        Person current = find(sheetId, id);
        if (current == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        if (choosesGrade(current, fields)) {
            refuseRetiredGrade(sheetId, fields.grade());
        }
        checkNameFree(sheetId, nameKey(fields.name()), id);
        for (String alias : current.aliases()) {
            if (usedInTree(sheetId, nameKey(alias))) {
                throw new InvalidSheetRequestException(ALIAS_CLASHES);
            }
        }
        checkContactFree(sheetId, fields.contact(), id);
    }

    /** Whether a save chooses its grade: one with a from-date, or other than the grade the row shows. */
    private static boolean choosesGrade(Person current, PersonFields fields) {
        return fields.gradeFrom() != null || !fields.grade().equals(current.grade());
    }

    /** Refuse, writing nothing, a grade the sheet does not have, or one retired on it, as a choice for a person. */
    private void refuseRetiredGrade(String sheetId, String grade) throws InvalidSheetRequestException {
        if (grade == null || !(net.officefloor.hq.app.grade.GradeStore.GRADES.contains(grade)
                || jdbc.queryForObject("SELECT COUNT(*) FROM grade_added WHERE sheet_id = ? AND grade = ?",
                        Integer.class, sheetId, grade) > 0)) {
            throw new InvalidSheetRequestException("Choose one of the sheet's grades.");
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException("Grade " + grade + " is retired: choose another grade.");
        }
    }

    public Person add(String sheetId, PersonFields fields) throws InvalidSheetRequestException {
        String key = nameKey(fields.name());
        refuseRetiredGrade(sheetId, fields.grade());
        checkNameFree(sheetId, key, null);
        checkContactFree(sheetId, fields.contact(), null);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        java.sql.Date addedOn = java.sql.Date.valueOf(sheets.today(sheetId));
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO person (sheet_id, name, name_key, grade, terms, added_on, contact, tags) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        new String[] { "ID" }); // only the id: list_pos is generated too
                ps.setString(1, sheetId);
                ps.setString(2, fields.name());
                ps.setString(3, key);
                ps.setString(4, fields.grade());
                ps.setObject(5, fields.termsFrom() == null ? fields.terms() : null, java.sql.Types.INTEGER);
                ps.setDate(6, addedOn);
                ps.setString(7, fields.contact());
                ps.setString(8, fields.tags());
                return ps;
            }, keys);
        } catch (DuplicateKeyException e) {
            throw duplicate(e);
        }
        long id = keys.getKey().longValue();
        markTagsUsed(sheetId, fields.tagList());
        // the first grade a person is given applies from the beginning of time
        recordGrade(sheetId, id, fields.grade(), null);
        if (fields.termsFrom() != null) {
            recordTerms(sheetId, id, fields.terms(), fields.termsFrom());
        }
        return find(sheetId, id);
    }

    /**
     * Change a person on the sheet; null when the sheet has no such person. When the fields carry a
     * version, the change is made only if the person is still at that version; otherwise nothing is
     * written and the person as stored now is reported.
     */
    public Person update(String sheetId, long id, PersonFields fields)
            throws InvalidSheetRequestException, PersonConflictException {
        String key = nameKey(fields.name());
        Person current = find(sheetId, id);
        if (current == null) {
            return null;
        }
        if (fields.version() != null && fields.version() != current.version()) {
            throw new PersonConflictException(current);
        }
        if (choosesGrade(current, fields)) {
            refuseRetiredGrade(sheetId, fields.grade());
        }
        checkNameFree(sheetId, key, id);
        for (String alias : current.aliases()) {
            if (usedInTree(sheetId, nameKey(alias))) {
                throw new InvalidSheetRequestException(ALIAS_CLASHES);
            }
        }
        checkContactFree(sheetId, fields.contact(), id);
        // terms with no from-date apply from the beginning of time; left as the row showed them, they record nothing
        List<Integer> stored = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getObject(1, Integer.class), id, sheetId);
        Integer always = stored.isEmpty() ? null : stored.get(0);
        if (fields.termsFrom() == null && !java.util.Objects.equals(fields.terms(), current.terms())) {
            always = fields.terms();
        }
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, name_key = ?, terms = ?, contact = ?, tags = ?, version = version + 1"
                    + " WHERE id = ? AND sheet_id = ? AND version = ?",
                    fields.name(), key, always, fields.contact(), fields.tags(), id, sheetId, current.version());
        } catch (DuplicateKeyException e) {
            throw duplicate(e);
        }
        if (n == 0) {
            Person now = find(sheetId, id);
            if (now == null) {
                return null;
            }
            throw new PersonConflictException(now);
        }
        markTagsUsed(sheetId, fields.tagList());
        if (fields.termsFrom() != null) {
            recordTerms(sheetId, id, fields.terms(), fields.termsFrom());
        }
        // a save leaving the grade as the row showed it, with no from-date, records no grade
        if (choosesGrade(current, fields)) {
            recordGrade(sheetId, id, fields.grade(),
                    fields.gradeFrom() != null ? fields.gradeFrom() : sheets.today(sheetId));
        }
        return find(sheetId, id);
    }

    /**
     * Lock a person on the sheet for a statement and give them as stored now; null when there is no
     * such person.
     */
    public Person lockForStatement(String sheetId, long id) {
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : withPatrons(sheetId, found.get(0));
    }

    /** Record a statement taken for a person: one more, with its due-total (null = n/a) and date. */
    public Person recordStatement(String sheetId, Person person, java.math.BigDecimal dueTotal,
            java.time.LocalDate date) {
        return recordStatement(sheetId, person, dueTotal, date, sheets.today(sheetId));
    }

    /** Record a statement dated on the date, taken while the sheet's today was madeOn. */
    public Person recordStatement(String sheetId, Person person, java.math.BigDecimal dueTotal,
            java.time.LocalDate date, java.time.LocalDate madeOn) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", dueTotal, java.sql.Date.valueOf(date), person.id(), sheetId);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date, made_on)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, person.id(), person.statementCount() + 1, dueTotal,
                java.sql.Date.valueOf(date), java.sql.Date.valueOf(madeOn));
        return find(sheetId, person.id());
    }

    /**
     * Cancel a person's last statement: remove it, one fewer, and show the statement before it (its
     * due-total and date; none when there was none kept).
     */
    public Person cancelStatement(String sheetId, Person person) {
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ? AND seq >= ?", sheetId,
                person.id(), person.statementCount());
        List<Object[]> prev = jdbc.query("SELECT due_total, statement_date FROM person_statement"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY seq DESC FETCH FIRST 1 ROWS ONLY",
                (rs, i) -> new Object[] { rs.getBigDecimal(1), rs.getDate(2) }, sheetId, person.id());
        java.math.BigDecimal total = prev.isEmpty() ? null : (java.math.BigDecimal) prev.get(0)[0];
        java.sql.Date date = prev.isEmpty() ? null : (java.sql.Date) prev.get(0)[1];
        jdbc.update("UPDATE person SET statement_count = statement_count - 1, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ? AND statement_count > 0", total, date, person.id(), sheetId);
        return find(sheetId, person.id());
    }

    /**
     * Merge a person into another on the sheet: the merged person's claims move to the other (numbers and
     * dates kept, listed after the other's in the order they were added, each keeping any figure a statement
     * bound); their statements are counted with the other's (taken before the other's own, so the other's
     * last statement stays theirs, or, having none, becomes the merged person's); their name and aliases become aliases of the other; their patrons are added to the other's
     * (not the other themselves, no repeats) and anyone naming them as patron names the other instead (no
     * repeats); their pool memberships move to the other (shares added where the other is already a member).
     * Their holds, watchers, grades and contact are dropped, and they leave the sheet. Answers
     * with the person merged into as stored now.
     */
    public Person merge(String sheetId, Person from, Person into) {
        long f = from.id();
        long t = into.id();
        // claims, in the order they were added, each listed anew under the other
        List<Long> claimIds = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY listed, id", Long.class, sheetId, f);
        for (Long c : claimIds) {
            jdbc.update("UPDATE claim SET person_id = ?,"
                    + " listed = NEXT VALUE FOR claim_listed_seq WHERE id = ? AND sheet_id = ?", t, c, sheetId);
        }
        jdbc.update("UPDATE claim_lock SET person_id = ? WHERE sheet_id = ? AND person_id = ?", t, sheetId, f);
        // the merged name and aliases become the other's aliases
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?", t, sheetId, f);
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, alias_key) VALUES (?, ?, ?, ?)", sheetId, t,
                from.name(), nameKey(from.name()));
        // patrons: the merged person's are added to the other's; whoever named them names the other
        List<Long> theirPatrons = jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ?"
                + " AND person_id = ? ORDER BY named", Long.class, sheetId, f);
        List<Long> namingThem = jdbc.queryForList("SELECT person_id FROM person_patron WHERE sheet_id = ?"
                + " AND patron_id = ? ORDER BY person_id", Long.class, sheetId, f);
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, f, f);
        for (Long p : theirPatrons) {
            if (p != t) {
                insertPatron(sheetId, t, p);
            }
        }
        for (Long p : namingThem) {
            if (p != t) {
                insertPatron(sheetId, p, t);
            }
        }
        // pool memberships move, shares added where the other is already a member
        List<Object[]> pools = jdbc.query("SELECT pool, share FROM pool_member WHERE sheet_id = ? AND person_id = ?",
                (rs, i) -> new Object[] { rs.getString(1), rs.getBigDecimal(2) }, sheetId, f);
        for (Object[] m : pools) {
            int n = jdbc.update("UPDATE pool_member SET share = share + ? WHERE sheet_id = ? AND pool = ? AND person_id = ?",
                    m[1], sheetId, m[0], t);
            if (n == 0) {
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE sheet_id = ? AND pool = ? AND person_id = ?", t,
                        sheetId, m[0], f);
            }
        }
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        // crews they lead pass to the other; crew memberships move, unless the other leads or is in the crew
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", t, sheetId, f);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND crew IN (SELECT name FROM crew"
                + " WHERE sheet_id = ? AND lead_id = ?)", sheetId, t, sheetId, t);
        jdbc.update("UPDATE crew_member m SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND NOT EXISTS ("
                + "SELECT 1 FROM crew_member o WHERE o.sheet_id = m.sheet_id AND o.crew = m.crew AND o.person_id = ?)"
                + " AND crew NOT IN (SELECT name FROM crew WHERE sheet_id = ? AND lead_id = ?)", t, sheetId, f, t,
                sheetId, t);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        // a closed period's fixed due-totals and carried figures follow the claims
        List<Object[]> totals = jdbc.query("SELECT period_name, total, carried FROM period_person_total WHERE sheet_id = ?"
                + " AND person_id = ?", (rs, i) -> new Object[] { rs.getString(1), rs.getBigDecimal(2), rs.getBigDecimal(3) },
                sheetId, f);
        for (Object[] p : totals) {
            int n = jdbc.update("UPDATE period_person_total SET total = total + ?, carried = CASE WHEN carried IS NULL"
                    + " OR CAST(? AS DECIMAL(19, 2)) IS NULL THEN carried ELSE carried + ? END"
                    + " WHERE sheet_id = ? AND period_name = ? AND person_id = ?", p[1], p[2], p[2], sheetId, p[0], t);
            if (n == 0) {
                jdbc.update("UPDATE period_person_total SET person_id = ? WHERE sheet_id = ? AND period_name = ?"
                        + " AND person_id = ?", t, sheetId, p[0], f);
            }
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        // opening figures follow too, added to the other's for the same period
        List<Object[]> openings = jdbc.query("SELECT period_name, amount FROM opening_balance WHERE sheet_id = ?"
                + " AND person_id = ?", (rs, i) -> new Object[] { rs.getString(1), rs.getBigDecimal(2) }, sheetId, f);
        for (Object[] o : openings) {
            int n = jdbc.update("UPDATE opening_balance SET amount = amount + ? WHERE sheet_id = ? AND period_name = ?"
                    + " AND person_id = ?", o[1], sheetId, o[0], t);
            if (n == 0) {
                jdbc.update("UPDATE opening_balance SET person_id = ? WHERE sheet_id = ? AND period_name = ?"
                        + " AND person_id = ?", t, sheetId, o[0], f);
            }
        }
        jdbc.update("DELETE FROM opening_balance WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        moveStatements(sheetId, from, into);
        // dropped with the merged person
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_grade_history WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_terms_dated WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, f);
        jdbc.update("UPDATE person SET version = version + 1 WHERE sheet_id = ? AND id = ?", sheetId, t);
        return find(sheetId, t);
    }

    /** The tables of a merged person's own rows that a merge drops, kept to put back when it is undone. */
    private static final List<String> MERGE_DROPPED = List.of("person_hold", "person_retirement", "person_watch",
            "person_grade", "person_grade_history", "person_terms_dated");

    /**
     * Merge as {@link #merge(String, Person, Person)} does, made by the user: the merge is kept (who made it, the
     * sheet's today, and what of the merged person it dropped or moved) so it can be undone.
     */
    public Person merge(String sheetId, Person from, Person into, String by) {
        long f = from.id();
        java.util.HashMap<String, Object> saved = new java.util.HashMap<>();
        List<java.util.Map<String, Object>> self = jdbc.queryForList("SELECT * FROM person WHERE sheet_id = ? AND id = ?",
                sheetId, f);
        saved.put("person", new java.util.HashMap<>(self.get(0)));
        java.util.HashMap<String, Object> tables = new java.util.HashMap<>();
        for (String table : MERGE_DROPPED) {
            List<java.util.HashMap<String, Object>> rows = new java.util.ArrayList<>();
            for (java.util.Map<String, Object> r : jdbc.queryForList("SELECT * FROM " + table
                    + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", sheetId, f)) {
                rows.add(new java.util.HashMap<>(r));
            }
            tables.put(table, new java.util.ArrayList<>(rows));
        }
        saved.put("tables", tables);
        saved.put("claims", new java.util.ArrayList<>(jdbc.queryForList(
                "SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?", Long.class, sheetId, f)));
        saved.put("aliases", new java.util.ArrayList<>(jdbc.queryForList(
                "SELECT id FROM person_alias WHERE sheet_id = ? AND person_id = ?", Long.class, sheetId, f)));
        saved.put("statements", new java.util.ArrayList<>(jdbc.queryForList(
                "SELECT id FROM person_statement WHERE sheet_id = ? AND person_id = ?", Long.class, sheetId, f)));
        Person merged = merge(sheetId, from, into);
        List<Long> nameAlias = jdbc.queryForList("SELECT id FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " AND alias_key = ? ORDER BY id DESC", Long.class, sheetId, into.id(), nameKey(from.name()));
        saved.put("nameAlias", nameAlias.isEmpty() ? null : nameAlias.get(0));
        byte[] bytes;
        try (java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                java.io.ObjectOutputStream o = new java.io.ObjectOutputStream(out)) {
            o.writeObject(saved);
            o.flush();
            bytes = out.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        jdbc.update("INSERT INTO person_merge (sheet_id, into_id, from_id, made_by, made_on, saved) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, into.id(), f, by, java.sql.Date.valueOf(sheets.today(sheetId)), bytes);
        return merged;
    }

    /** A merge kept for undoing: who made it, the sheet's today when made, and whether it was undone. */
    public record MergeRecord(long id, long intoId, long fromId, String madeBy, java.time.LocalDate madeOn,
            boolean undone, byte[] saved) {
    }

    /** The last merge into the person on the sheet (undone or not); null when none was made. */
    public MergeRecord lastMergeInto(String sheetId, long intoId) {
        List<MergeRecord> found = jdbc.query("SELECT id, into_id, from_id, made_by, made_on, undone, saved FROM person_merge"
                + " WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC FETCH FIRST 1 ROWS ONLY",
                (rs, i) -> new MergeRecord(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                        rs.getDate(5).toLocalDate(), rs.getBoolean(6), rs.getBytes(7)), sheetId, intoId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Undo a merge into the person: the merged person is back (at the end of the list, with their grades, terms,
     * holds, retirements and watches) with the claims that came from them as they are now, their statements and
     * their own aliases, which leave the other's (the alias of their name goes); patron, pool and crew changes
     * stay. Refused, writing nothing, when their name is now a name or another alias on the sheet. Answers with
     * the person restored.
     */
    @SuppressWarnings("unchecked")
    public Person undoMerge(String sheetId, MergeRecord m) throws InvalidSheetRequestException {
        java.util.Map<String, Object> saved;
        try (java.io.ObjectInputStream in = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(m.saved()))) {
            saved = (java.util.Map<String, Object>) in.readObject();
        } catch (java.io.IOException | ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        long f = m.fromId();
        long t = m.intoId();
        java.util.Map<String, Object> person = (java.util.Map<String, Object>) saved.get("person");
        Long nameAlias = (Long) saved.get("nameAlias");
        List<Long> aliasIds = (List<Long>) saved.get("aliases");
        String name = (String) person.get("NAME");
        String key = nameKey(name);
        Integer taken = jdbc.queryForObject("SELECT (SELECT COUNT(*) FROM person WHERE sheet_id = ? AND (name_key = ? OR id = ?))"
                + " + (SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ? AND id <> ?)", Integer.class,
                sheetId, key, f, sheetId, key, nameAlias == null ? -1L : nameAlias);
        if (taken != null && taken > 0) {
            throw new InvalidSheetRequestException(name + " is already a name or alias on this sheet.");
        }
        if (nameAlias != null) {
            jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND id = ?", sheetId, nameAlias);
        }
        java.util.Map<String, Object> row = new java.util.LinkedHashMap<>(person);
        row.remove("LIST_POS"); // back at the end of the list
        insertRow("person", row);
        java.util.Map<String, Object> tables = (java.util.Map<String, Object>) saved.get("tables");
        for (String table : MERGE_DROPPED) {
            for (java.util.Map<String, Object> r : (List<java.util.Map<String, Object>>) tables.getOrDefault(table,
                    List.of())) {
                java.util.Map<String, Object> copy = new java.util.LinkedHashMap<>(r);
                copy.remove("ID");
                insertRow(table, copy);
            }
        }
        for (Long a : aliasIds) {
            jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND id = ? AND person_id = ?", f,
                    sheetId, a, t);
        }
        for (Long c : (List<Long>) saved.get("claims")) {
            int n = jdbc.update("UPDATE claim SET person_id = ? WHERE sheet_id = ? AND id = ? AND person_id = ?", f,
                    sheetId, c, t);
            if (n > 0) {
                jdbc.update("UPDATE claim_lock SET person_id = ? WHERE sheet_id = ? AND claim_id = ?", f, sheetId, c);
            }
        }
        List<Long> statementIds = (List<Long>) saved.get("statements");
        if (!statementIds.isEmpty()) {
            for (Long s : statementIds) {
                jdbc.update("UPDATE person_statement SET person_id = ? WHERE sheet_id = ? AND id = ? AND person_id = ?",
                        f, sheetId, s, t);
            }
            renumberStatements(sheetId, f);
            renumberStatements(sheetId, t);
        }
        jdbc.update("UPDATE person SET version = version + 1 WHERE sheet_id = ? AND id = ?", sheetId, t);
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", m.id());
        return find(sheetId, f);
    }

    /** Number the person's statements 1.. in the order taken, and keep their count and last statement with them. */
    private void renumberStatements(String sheetId, long personId) {
        List<Object[]> rows = jdbc.query("SELECT id, due_total, statement_date FROM person_statement WHERE sheet_id = ?"
                + " AND person_id = ? ORDER BY seq, id", (rs, i) -> new Object[] { rs.getLong(1), rs.getBigDecimal(2),
                        rs.getDate(3) }, sheetId, personId);
        for (int i = 0; i < rows.size(); i++) {
            jdbc.update("UPDATE person_statement SET seq = ? WHERE id = ?", i + 1, rows.get(i)[0]);
        }
        Object[] last = rows.isEmpty() ? new Object[3] : rows.get(rows.size() - 1);
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ?"
                + " AND id = ?", rows.size(), last[1], last[2], sheetId, personId);
    }

    /** Insert a row of the table from its columns, as read back by a SELECT *. */
    private void insertRow(String table, java.util.Map<String, Object> row) {
        String columns = String.join(", ", row.keySet());
        String marks = String.join(", ", java.util.Collections.nCopies(row.size(), "?"));
        jdbc.update("INSERT INTO " + table + " (" + columns + ") VALUES (" + marks + ")", row.values().toArray());
    }

    /**
     * Move the merged person's statements to the person merged into: they count first (seq 1..m) and the
     * other's own follow, so the other's last statement stays theirs; having none, it becomes the merged
     * person's.
     */
    private void moveStatements(String sheetId, Person from, Person into) {
        long m = from.statementCount();
        if (m <= 0) {
            return;
        }
        jdbc.update("UPDATE person_statement SET seq = seq + ? WHERE sheet_id = ? AND person_id = ?", m, sheetId,
                into.id());
        jdbc.update("UPDATE person_statement SET person_id = ? WHERE sheet_id = ? AND person_id = ?", into.id(),
                sheetId, from.id());
        if (into.statementCount() > 0) {
            jdbc.update("UPDATE person SET statement_count = statement_count + ? WHERE sheet_id = ? AND id = ?", m,
                    sheetId, into.id());
        } else {
            jdbc.update("UPDATE person SET statement_count = statement_count + ?, stated_total = ?,"
                    + " statement_date = ? WHERE sheet_id = ? AND id = ?", m,
                    from.statedTotal() == null ? null : new java.math.BigDecimal(from.statedTotal()),
                    from.statementDate() == null ? null : java.sql.Date.valueOf(from.statementDate()), sheetId,
                    into.id());
        }
    }

    static final String TRANSFER_NAME_TAKEN = "%s is already a name or alias on the sheet %s.";
    static final String TRANSFER_CONTACT_TAKEN = "The contact %s is already in use on the sheet %s.";

    /** Refuse a transfer of the person to the sheet when their name, an alias or their contact is already on it. */
    public void refuseTransferClash(String toSheet, Person person) throws InvalidSheetRequestException {
        List<String> names = new java.util.ArrayList<>();
        names.add(person.name());
        names.addAll(person.aliases());
        for (String name : names) {
            String key = nameKey(name);
            Integer n = jdbc.queryForObject("SELECT (SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ?)"
                    + " + (SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ?)", Integer.class,
                    toSheet, key, toSheet, key);
            if (n != null && n > 0) {
                throw new InvalidSheetRequestException(String.format(TRANSFER_NAME_TAKEN, name, toSheet));
            }
        }
        if (person.contact() != null) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ?",
                    Integer.class, toSheet, person.contact());
            if (n != null && n > 0) {
                throw new InvalidSheetRequestException(String.format(TRANSFER_CONTACT_TAKEN, person.contact(), toSheet));
            }
        }
    }

    /**
     * The person on the other sheet whose name or an alias equals (as names are compared) the arriving
     * person's name or one of their aliases, the name matched first; null when there is none.
     */
    public Person transferMatch(String toSheet, Person person) {
        List<String> names = new java.util.ArrayList<>();
        names.add(person.name());
        names.addAll(person.aliases());
        for (String name : names) {
            String key = nameKey(name);
            List<Long> ids = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND name_key = ?"
                    + " UNION ALL SELECT person_id FROM person_alias WHERE sheet_id = ? AND alias_key = ?",
                    Long.class, toSheet, key, toSheet, key);
            if (!ids.isEmpty()) {
                return find(toSheet, ids.get(0));
            }
        }
        return null;
    }

    /**
     * Transfer a person to another sheet where a person already has their name or an alias (see
     * {@link #transferMatch}): they arrive as a transfer does, then are merged into that person exactly as
     * {@link #merge} does. Answers with the person merged into as stored now.
     */
    public Person transferMerging(String sheetId, Person person, String toSheet, Person into,
            net.officefloor.hq.app.claim.ClaimStore claims) throws InvalidSheetRequestException {
        Person arrived = transfer(sheetId, person, toSheet, claims, true);
        return merge(toSheet, arrived, into);
    }

    public Person transfer(String sheetId, Person person, String toSheet,
            net.officefloor.hq.app.claim.ClaimStore claims) throws InvalidSheetRequestException {
        return transfer(sheetId, person, toSheet, claims, false);
    }

    /**
     * Transfer a person to another sheet: they arrive there with every grade they were given (and its
     * from-date), their terms, contact and aliases, and their claims (see
     * {@link net.officefloor.hq.app.claim.ClaimStore#transfer}) and their statements (count, last statement and
     * its history); no holds,
     * patrons, pools or watches go with them. They then leave this sheet entirely: their claims, patron links
     * (either way), pool memberships, closed periods' fixed totals, statements, holds, watches, grades and
     * aliases are dropped. Answers with the person as they now are on the other sheet.
     */
    private Person transfer(String sheetId, Person person, String toSheet,
            net.officefloor.hq.app.claim.ClaimStore claims, boolean merging) throws InvalidSheetRequestException {
        long f = person.id();
        // arriving to be merged, they pass through under a key no name has and without the contact merging drops
        String arrivingKey = merging ? "\u0000transfer:" + f : nameKey(person.name());
        String arrivingContact = merging ? null : person.contact();
        java.sql.Date addedOn = java.sql.Date.valueOf(sheets.today(toSheet));
        // the grade column holds the first grade they were given, as an add stores it
        List<GradeFrom> grades = gradesOf(sheetId, f);
        String firstGrade = grades.isEmpty() ? person.grade() : grades.get(0).grade();
        // their terms go with them as recorded: from the beginning of time, and each from its date
        List<Integer> storedTerms = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getObject(1, Integer.class), f, sheetId);
        Integer alwaysTerms = storedTerms.isEmpty() ? person.terms() : storedTerms.get(0);
        List<TermsFrom> datedTerms = datedTermsOf(sheetId, f);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO person (sheet_id, name, name_key, grade, terms, added_on, contact, origin, tags) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        new String[] { "ID" }); // only the id: list_pos is generated too
                ps.setString(1, toSheet);
                ps.setString(2, person.name());
                ps.setString(3, arrivingKey);
                ps.setString(4, firstGrade);
                ps.setObject(5, alwaysTerms, java.sql.Types.INTEGER);
                ps.setDate(6, addedOn);
                ps.setString(7, arrivingContact);
                ps.setString(8, sheetId);
                ps.setString(9, person.tags());
                return ps;
            }, keys);
        } catch (DuplicateKeyException e) {
            throw duplicate(e);
        }
        long t = keys.getKey().longValue();
        if (person.tags() != null) {
            markTagsUsed(toSheet, List.of(person.tags().split(",")));
        }
        for (GradeFrom g : grades) {
            java.sql.Date from = g.from() == null ? null : java.sql.Date.valueOf(g.from());
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) VALUES (?, ?, ?, ?)",
                    toSheet, t, g.grade(), from);
            jdbc.update("INSERT INTO person_grade_history (sheet_id, person_id, grade, from_date, made_on) VALUES (?, ?, ?, ?, ?)",
                    toSheet, t, g.grade(), from, addedOn);
        }
        for (TermsFrom d : datedTerms) {
            recordTerms(toSheet, t, d.terms(), java.time.LocalDate.parse(d.from()));
        }
        for (String alias : aliasesOf(sheetId, f)) {
            try {
                jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, alias_key) VALUES (?, ?, ?, ?)",
                        toSheet, t, alias, nameKey(alias));
            } catch (DuplicateKeyException e) {
                throw new InvalidSheetRequestException(String.format(TRANSFER_NAME_TAKEN, alias, toSheet));
            }
        }
        claims.transfer(sheetId, f, toSheet, t);
        // their statements go with them: count, last statement and its history
        if (!merging) {
            jdbc.update("UPDATE person SET arrived_on = ? WHERE id = ?", addedOn, t);
        }
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE id = ?",
                person.statementCount(),
                person.statedTotal() == null ? null : new java.math.BigDecimal(person.statedTotal()),
                person.statementDate() == null ? null : java.sql.Date.valueOf(person.statementDate()), t);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date, made_on)"
                + " SELECT ?, ?, seq, due_total, statement_date, made_on FROM person_statement"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY seq", toSheet, t, sheetId, f);
        // the person leaves this sheet entirely
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, f, f);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        // a crew they lead stays, without a lead
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE sheet_id = ? AND lead_id = ?", sheetId, f);
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM opening_balance WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_grade_history WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person_terms_dated WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, f);
        return find(toSheet, t);
    }

    private void insertPatron(String sheetId, long personId, long patronId) {
        jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) SELECT ?, ?, ? FROM DUAL"
                + " WHERE NOT EXISTS (SELECT 1 FROM person_patron WHERE person_id = ? AND patron_id = ?)",
                sheetId, personId, patronId, personId, patronId);
    }

    /** Remove every person (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM person_patron");
        jdbc.update("DELETE FROM person_alias");
        jdbc.update("DELETE FROM person_grade");
        jdbc.update("DELETE FROM person_grade_history");
        jdbc.update("DELETE FROM person_terms_dated");
        jdbc.update("DELETE FROM person_hold");
        jdbc.update("DELETE FROM person_retirement");
        jdbc.update("DELETE FROM person_statement");
        jdbc.update("DELETE FROM person");
    }

    /** Record a person's tags as used on the sheet, as a claim's are: every tag ever used is kept. */
    private void markTagsUsed(String sheetId, List<String> tags) {
        for (String tag : tags) {
            jdbc.update("MERGE INTO claim_tag_used (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }
}
