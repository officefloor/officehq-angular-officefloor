package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.Locale;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the people of each sheet. */
@Repository
public class PersonRepository {

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's people in list order (by position, then id). */
    public List<PersonResponse> list(String sheetId) {
        return withGrades(sheetId, jdbc.query(selectPeople() + " WHERE p.sheet_id = ? ORDER BY p.position, p.id", ROW, sheetId));
    }

    /** SQL for the sheet's next position (one {@code ?} parameter: the sheet id): the end of its list. */
    private static final String NEXT_POSITION =
            "(SELECT COALESCE(MAX(o.position), 0) + 1 FROM person o WHERE o.sheet_id = ?)";

    /** The ids of the sheet's people in list order. */
    public List<Long> order(String sheetId) {
        return jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id", Long.class, sheetId);
    }

    /**
     * Swap two people's places in the sheet's list, so each takes the other's position. Positions are
     * first renumbered 1.. in list order, so the two never share one.
     */
    public void swap(String sheetId, long a, long b) {
        List<Long> ids = order(sheetId);
        for (int i = 0; i < ids.size(); i++) {
            long pid = ids.get(i);
            long pos = pid == a ? ids.indexOf(b) + 1 : pid == b ? ids.indexOf(a) + 1 : i + 1;
            jdbc.update("UPDATE person SET position = ? WHERE id = ? AND sheet_id = ? AND position <> ?",
                    pos, pid, sheetId, pos);
        }
    }

    /**
     * SQL for the grade in force on a date (one {@code ?} parameter) of the person aliased {@code p}:
     * the dated grade with the latest from-date on or before it, else the first grade.
     */
    public static final String GRADE_ON = gradeOn("?");

    private static String gradeOn(String date) {
        return "COALESCE((SELECT g.grade FROM person_grade g WHERE g.person_id = p.id"
                + " AND g.from_date <= " + date + " ORDER BY g.from_date DESC LIMIT 1), p.grade)";
    }

    /**
     * SQL for the person's own terms in force on a date (one {@code ?} parameter) of the person aliased {@code p}:
     * the dated terms with the latest from-date on or before it (null: none), else those from the beginning of time.
     */
    public static final String TERMS_ON = termsOn("?");

    private static String termsOn(String date) {
        // A dated record of none (null) reads as -1 here so it is told apart from no dated record at all.
        return "NULLIF(COALESCE((SELECT COALESCE(t.terms, -1) FROM person_terms t WHERE t.person_id = p.id"
                + " AND t.from_date <= " + date + " ORDER BY t.from_date DESC LIMIT 1), p.terms), -1)";
    }

    /** A person, with their first grade (column 3), the grade in force on the sheet's today (column 10) and their terms in force then (column 11). */
    private static String select(String today) {
        return "SELECT p.id, p.name, p.grade, p.version, p.statement_count, p.stated_total, p.statement_date,"
                + " p.retired_from, p.held, " + gradeOn(today)
                + ", " + termsOn(today) + ", p.contact, p.origin_sheet, p.tags FROM person p";
    }

    private static final String SELECT_STORED = select("(SELECT s.today FROM sheet s WHERE s.id = p.sheet_id)");

    /** The person select over the sheet's today: the preview date while a read is previewed, else the stored today. */
    private static String selectPeople() {
        java.time.LocalDate preview = net.officefloor.hq.app.preview.Preview.current();
        return preview == null ? SELECT_STORED : select("DATE '" + preview + "'");
    }

    /** The people (each with only their first grade) with every grade they have. */
    private List<PersonResponse> withGrades(String sheetId, List<PersonResponse> found) {
        if (found.isEmpty()) return found;
        Map<Long, List<GradeFrom>> dated = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, grade FROM person_grade WHERE sheet_id = ? ORDER BY from_date",
                (RowCallbackHandler) rs -> dated.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new GradeFrom(rs.getDate(2).toLocalDate().toString(), rs.getString(3))),
                sheetId);
        Map<Long, List<HoldInterval>> holds = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY from_date, id",
                (RowCallbackHandler) rs -> holds.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new HoldInterval(rs.getDate(2).toLocalDate().toString(),
                                rs.getDate(3) == null ? null : rs.getDate(3).toLocalDate().toString())),
                sheetId);
        Map<Long, List<String>> aliases = new HashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ? ORDER BY LOWER(alias), alias, id",
                (RowCallbackHandler) rs -> aliases.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(rs.getString(2)),
                sheetId);
        Map<Long, List<PastRetirement>> retirements = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY to_date, from_date, id",
                (RowCallbackHandler) rs -> retirements.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new PastRetirement(rs.getDate(2).toLocalDate().toString(), rs.getDate(3).toLocalDate().toString())),
                sheetId);
        Map<Long, List<String>> snapshots = new HashMap<>();
        jdbc.query("SELECT person_id, snapshot_date, due_total FROM person_snapshot WHERE sheet_id = ? ORDER BY id",
                (RowCallbackHandler) rs -> snapshots.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(rs.getDate(2).toLocalDate() + " " + (rs.getBigDecimal(3) == null ? "n/a"
                                : rs.getBigDecimal(3).setScale(2).toPlainString())),
                sheetId);
        Map<Long, List<String>> statements = new HashMap<>();
        jdbc.query("SELECT person_id, statement_date, due_total FROM statement WHERE sheet_id = ?"
                + " ORDER BY seq",
                (RowCallbackHandler) rs -> statements.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(rs.getDate(2).toLocalDate() + " " + (rs.getBigDecimal(3) == null ? "n/a"
                                : rs.getBigDecimal(3).setScale(2).toPlainString())),
                sheetId);
        Map<Long, String> flags = new HashMap<>();
        jdbc.query("SELECT p.id, p.flag_reason FROM person p JOIN sheet s ON s.id = p.sheet_id WHERE p.sheet_id = ?"
                + " AND p.flag_reason IS NOT NULL AND p.flag_until IS NOT NULL AND s.today IS NOT NULL AND s.today <= p.flag_until",
                (RowCallbackHandler) rs -> flags.put(rs.getLong(1), rs.getString(2)), sheetId);
        Map<Long, String> approvers = new HashMap<>();
        jdbc.query("SELECT id, approver FROM person WHERE sheet_id = ? AND approver IS NOT NULL",
                (RowCallbackHandler) rs -> approvers.put(rs.getLong(1), rs.getString(2)), sheetId);
        Set<String> treeNames = treeNames(sheetId);
        List<PersonResponse> out = new ArrayList<>(found.size());
        for (PersonResponse p : found) {
            List<String> own = aliases.getOrDefault(p.id(), List.of());
            boolean clashing = treeNames.contains(key(p.name()));
            for (String a : own) clashing |= treeNames.contains(key(a));
            List<GradeFrom> grades = new ArrayList<>(p.grades());
            grades.addAll(dated.getOrDefault(p.id(), List.of()));
            out.add(new PersonResponse(p.id(), p.name(), p.grade(), p.version(), p.statementCount(),
                    p.statedTotal(), p.statementDate(), p.retiredFrom(), holds.containsKey(p.id()), List.copyOf(grades),
                    List.copyOf(holds.getOrDefault(p.id(), List.of())), p.terms(), p.contact(),
                    List.copyOf(own), clashing, p.origin(), List.copyOf(retirements.getOrDefault(p.id(), List.of())), p.tags(),
                    List.copyOf(snapshots.getOrDefault(p.id(), List.of())),
                    List.copyOf(statements.getOrDefault(p.id(), List.of())), flags.getOrDefault(p.id(), ""),
                    approvers.getOrDefault(p.id(), "")));
        }
        return out;
    }

    /** Record a snapshot line for a person: the day being left and their due-total then (null: n/a). */
    public void recordSnapshot(String sheetId, long id, LocalDate day, BigDecimal dueTotal) {
        jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, snapshot_date, due_total) VALUES (?, ?, ?, ?)",
                sheetId, id, Date.valueOf(day), dueTotal);
    }

    /** Record a grade for a person on the sheet from a date, replacing one already from that date. */
    public void recordGrade(String sheetId, long id, LocalDate from, String grade) {
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ? AND from_date = ?",
                sheetId, id, Date.valueOf(from));
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, from_date, grade) VALUES (?, ?, ?, ?)",
                sheetId, id, Date.valueOf(from), grade);
    }

    /**
     * Make every grade record of a person's on one grade the other (their first grade and each dated one),
     * so the other grade applies on every date the first did.
     */
    public void regradeAll(String sheetId, long id, String from, String into) {
        jdbc.update("UPDATE person SET grade = ? WHERE sheet_id = ? AND id = ? AND grade = ?", into, sheetId, id, from);
        jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ? AND grade = ?",
                into, sheetId, id, from);
    }

    /**
     * Record a person's own terms (null: none). With a from-date they apply from it, replacing any already
     * from that date and keeping the rest; with none they are the terms from the beginning of time.
     */
    public void recordTerms(String sheetId, long id, LocalDate from, Integer terms) {
        if (from == null) {
            jdbc.update("UPDATE person SET terms = ? WHERE id = ? AND sheet_id = ?", terms, id, sheetId);
            return;
        }
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ? AND from_date = ?",
                sheetId, id, Date.valueOf(from));
        jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms) VALUES (?, ?, ?, ?)",
                sheetId, id, Date.valueOf(from), terms);
    }

    private static final RowMapper<PersonResponse> ROW = (rs, n) -> new PersonResponse(rs.getLong(1),
            rs.getString(2), rs.getString(10), rs.getLong(4), rs.getInt(5),
            rs.getDate(7) == null ? null
                    : rs.getBigDecimal(6) == null ? "n/a" : rs.getBigDecimal(6).setScale(2).toPlainString(),
            rs.getDate(7) == null ? null : rs.getDate(7).toLocalDate().toString(),
            rs.getDate(8) == null ? null : rs.getDate(8).toLocalDate().toString(), false,
            List.of(new GradeFrom(null, rs.getString(3))), List.of(),
            rs.getObject(11) == null ? null : rs.getInt(11), rs.getString(12), List.of(), false, rs.getString(13), List.of(),
            rs.getString(14) == null || rs.getString(14).isEmpty() ? List.of() : List.of(rs.getString(14).split(",")));

    /** A person on the sheet, or null when there is no such person there. */
    public PersonResponse find(String sheetId, long id) {
        List<PersonResponse> found = withGrades(sheetId,
                jdbc.query(selectPeople() + " WHERE p.id = ? AND p.sheet_id = ?", ROW, id, sheetId));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Record a statement taken for a person: one more, with its due-total (null: n/a) and date. */
    public void recordStatement(String sheetId, long id, BigDecimal total, LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", total, Date.valueOf(date), id, sheetId);
        jdbc.update("INSERT INTO statement (sheet_id, person_id, seq, due_total, statement_date)"
                + " SELECT ?, ?, statement_count, ?, ? FROM person WHERE id = ? AND sheet_id = ?",
                sheetId, id, total, Date.valueOf(date), id, sheetId);
    }

    /**
     * Cancel a person's last statement: one fewer, and the last one shown is the statement before it
     * (or none). The caller checks there is one to cancel.
     */
    public void cancelStatement(String sheetId, long id) {
        Integer count = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, id, sheetId);
        int left = count == null ? 0 : Math.max(0, count - 1);
        jdbc.update("DELETE FROM statement WHERE sheet_id = ? AND person_id = ? AND seq > ?", sheetId, id, left);
        List<Object[]> prior = jdbc.query(
                "SELECT due_total, statement_date FROM statement WHERE sheet_id = ? AND person_id = ? AND seq = ?",
                (rs, n) -> new Object[] { rs.getBigDecimal(1), rs.getDate(2) }, sheetId, id, left);
        Object[] before = prior.isEmpty() ? new Object[] { null, null } : prior.get(0);
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", left, before[0], before[1], id, sheetId);
    }

    /** Retire a person on the sheet from a date. */
    public void retire(String sheetId, long id, LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(from), id, sheetId);
    }

    /** Unretire a person on the sheet on a date: no longer retired, the retirement kept from its date to that day. */
    public void unretire(String sheetId, long id, LocalDate from, LocalDate on) {
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                sheetId, id, Date.valueOf(from), Date.valueOf(on));
        jdbc.update("UPDATE person SET retired_from = NULL WHERE id = ? AND sheet_id = ?", id, sheetId);
    }

    /** Set a person's approver on the sheet (null: none). */
    public void setApprover(String sheetId, long id, String user) {
        jdbc.update("UPDATE person SET approver = ? WHERE id = ? AND sheet_id = ?", user, id, sheetId);
    }

    /** Flag a person on the sheet with a reason until a date (inclusive), replacing any flag before. */
    public void flag(String sheetId, long id, String reason, LocalDate until) {
        jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ? AND sheet_id = ?",
                reason, Date.valueOf(until), id, sheetId);
    }

    /** Add a hold on a person on the sheet, from a date to an optional date (null: open-ended). */
    public void hold(String sheetId, long id, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                sheetId, id, Date.valueOf(from), to == null ? null : Date.valueOf(to));
    }

    /** The date a person on the sheet is retired from, or null when not retired (or no such person). */
    public LocalDate retiredFrom(String sheetId, long id) {
        List<Date> found = jdbc.query("SELECT retired_from FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getDate(1), id, sheetId);
        return found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate();
    }

    /** Refuses a claim dated after the person's retirement date, or after the from and before the to of a past retirement. */
    public void requireNotRetiredOn(String sheetId, long id, LocalDate date)
            throws InvalidSheetException {
        LocalDate from = retiredFrom(sheetId, id);
        if (from != null && date.isAfter(from))
            throw new InvalidSheetException(
                    "This person is retired from " + from + "; a claim cannot be dated after that.");
        List<Object[]> past = jdbc.query("SELECT from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date < ? AND to_date > ? ORDER BY from_date, id",
                (rs, n) -> new Object[] { rs.getDate(1).toLocalDate(), rs.getDate(2).toLocalDate() },
                sheetId, id, Date.valueOf(date), Date.valueOf(date));
        if (!past.isEmpty())
            throw new InvalidSheetException("This person was retired from " + past.get(0)[0] + " to " + past.get(0)[1]
                    + "; a claim cannot be dated within that.");
    }

    /** The version of a person on the sheet, or null when there is no such person there. */
    public Long version(String sheetId, long id) {
        List<Long> found = jdbc.query("SELECT version FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getLong(1), id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Whether another person on the sheet already has this name, or anyone there (the person too) has it
     * as an alias, ignoring case and surrounding spaces.
     */
    public boolean nameTaken(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?))"
                        + " AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, name, exceptId, exceptId);
        Integer a = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND LOWER(TRIM(alias)) = LOWER(TRIM(?))",
                Integer.class, sheetId, name);
        return (n != null && n > 0) || (a != null && a > 0);
    }

    private static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * The other sheets of the sheet's tree, among the sheets that exist: its ancestors (by the parent
     * setting) and its descendants and their descendants.
     */
    public List<String> tree(String sheetId) {
        Set<String> out = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        seen.add(sheetId);
        for (String a = parentOf(sheetId); a != null && seen.add(a); a = parentOf(a))
            if (exists(a)) out.add(a);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(sheetId);
        Set<String> visited = new HashSet<>();
        visited.add(sheetId);
        while (!queue.isEmpty()) {
            String s = queue.poll();
            for (String c : jdbc.queryForList("SELECT sheet_id FROM sheet_setting WHERE setting_key = 'parent'"
                    + " AND setting_val = ? ORDER BY sheet_id", String.class, s)) {
                if (!visited.add(c)) continue;
                queue.add(c);
                if (exists(c)) out.add(c);
            }
        }
        out.remove(sheetId);
        return List.copyOf(out);
    }

    private String parentOf(String sheetId) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'parent'", String.class, sheetId);
        return found.isEmpty() || found.get(0) == null || found.get(0).isEmpty() ? null : found.get(0);
    }

    private boolean exists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Every name and alias (trimmed, lower-cased) used on the other sheets of the sheet's tree. */
    public Set<String> treeNames(String sheetId) {
        Set<String> out = new HashSet<>();
        for (String s : tree(sheetId)) {
            for (String n : jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ?", String.class, s))
                out.add(key(n));
            for (String n : jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ?", String.class, s))
                out.add(key(n));
        }
        return out;
    }

    /** Whether another sheet of the sheet's tree uses this name as a name or alias (ignoring case and spaces). */
    public boolean treeNameTaken(String sheetId, String name) {
        return treeNames(sheetId).contains(key(name));
    }

    /** Add an alias (stored as given; the caller trims and checks it) to a person on the sheet. */
    public void addAlias(String sheetId, long personId, String alias) {
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", sheetId, personId, alias);
    }

    /** Set a person's tags (sorted; empty: none). */
    public void setTags(String sheetId, long id, List<String> tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), id, sheetId);
    }

    /** Whether another person on the sheet already has this contact (stored trimmed and lower-cased). */
    public boolean contactTaken(String sheetId, String contact, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, contact, exceptId, exceptId);
        return n != null && n > 0;
    }

    /**
     * The person on the sheet with this name or alias, ignoring case and surrounding spaces, or null when
     * none (a name found first).
     */
    public PersonResponse findByName(String sheetId, String name) {
        List<PersonResponse> found = withGrades(sheetId, jdbc.query(selectPeople()
                + " WHERE p.sheet_id = ? AND (LOWER(TRIM(p.name)) = LOWER(TRIM(?)) OR EXISTS (SELECT 1 FROM person_alias a"
                + " WHERE a.person_id = p.id AND LOWER(TRIM(a.alias)) = LOWER(TRIM(?))))"
                + " ORDER BY CASE WHEN LOWER(TRIM(p.name)) = LOWER(TRIM(?)) THEN 0 ELSE 1 END, p.id",
                ROW, sheetId, name, name, name));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The id of the person on the sheet with this name (case and surrounding spaces ignored; the first added), or null. */
    public Long idNamed(String sheetId, String name) {
        List<Long> found = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?))"
                + " ORDER BY id", Long.class, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    public long add(String sheetId, String name, String grade, Integer terms, String contact) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, terms, contact, position) VALUES (?, ?, ?, ?, ?, "
                            + NEXT_POSITION + ")", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            if (terms == null) ps.setNull(4, java.sql.Types.INTEGER);
            else ps.setInt(4, terms);
            ps.setString(5, contact);
            ps.setString(6, sheetId);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /**
     * Change a person on the sheet if it is still at the given version, moving it to the next one;
     * returns whether it was changed (false: no such person there, or saved since).
     */
    public boolean update(String sheetId, long id, long version, String name, String contact) {
        return jdbc.update("UPDATE person SET name = ?, contact = ?, version = version + 1"
                + " WHERE id = ? AND sheet_id = ? AND version = ?", name, contact, id, sheetId, version) > 0;
    }

    /**
     * Merge a person into another on the sheet. The merged person's claims move to the other (numbers and
     * dates kept, listed after the other's claims in the order they were added, each keeping any figure a
     * statement bound); the other's statement count becomes their own plus the merged person's, and the
     * other's last statement stays theirs (or, having none, becomes the merged person's); their name and aliases become aliases of the other; their patrons are added to
     * the other's (not the other themselves, no repeats); anyone naming them as patron names the other
     * instead (no repeats, never themselves); their pool memberships move to the other (shares added
     * when the other is already a member); their figures fixed for closed or soft-closed periods add to the
     * other's. The merged person is then removed, with their statements,
     * holds, watchers, grades and contact.
     */
    public void merge(String sheetId, long fromId, long intoId, String fromName) {
        // Claims: listed after the other's (each takes the sheet's next place), in the order they were added.
        List<Long> moved = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY list_order, id", Long.class, sheetId, fromId);
        for (Long claimId : moved)
            jdbc.update("UPDATE claim SET person_id = ?,"
                    + " list_order = (SELECT COALESCE(MAX(c.list_order), 0) + 1 FROM claim c WHERE c.sheet_id = ?)"
                    + " WHERE id = ? AND sheet_id = ?", intoId, sheetId, claimId, sheetId);
        // Statements: the other's count becomes their own plus the merged person's; the merged person's
        // statements come before the other's, so the other's last statement stays theirs (or, having none,
        // becomes the merged person's).
        Integer fromCount = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, fromId, sheetId);
        Integer intoCount = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, intoId, sheetId);
        int fc = fromCount == null ? 0 : fromCount;
        int ic = intoCount == null ? 0 : intoCount;
        if (fc > 0) {
            // Shift the other's statements past the merged person's (through negatives, keeping seqs unique).
            jdbc.update("UPDATE statement SET seq = -(seq + ?) WHERE sheet_id = ? AND person_id = ?", fc, sheetId, intoId);
            jdbc.update("UPDATE statement SET seq = -seq WHERE sheet_id = ? AND person_id = ? AND seq < 0", sheetId, intoId);
            jdbc.update("UPDATE statement SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
            if (ic > 0)
                jdbc.update("UPDATE person SET statement_count = statement_count + ? WHERE id = ? AND sheet_id = ?",
                        fc, intoId, sheetId);
            else
                jdbc.update("UPDATE person SET statement_count = ?,"
                        + " stated_total = (SELECT f.stated_total FROM person f WHERE f.id = ? AND f.sheet_id = ?),"
                        + " statement_date = (SELECT f.statement_date FROM person f WHERE f.id = ? AND f.sheet_id = ?)"
                        + " WHERE id = ? AND sheet_id = ?", fc, fromId, sheetId, fromId, sheetId, intoId, sheetId);
        }
        // Name and aliases.
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        addAlias(sheetId, intoId, fromName);
        // Patrons of the merged person join the other's.
        for (Long patronId : jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", Long.class, sheetId, fromId)) {
            if (patronId == intoId || hasPatron(sheetId, intoId, patronId)) continue;
            jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)",
                    sheetId, intoId, patronId);
        }
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        // Anyone naming the merged person as patron names the other instead.
        for (Map<String, Object> link : jdbc.queryForList("SELECT id, person_id FROM person_patron"
                + " WHERE sheet_id = ? AND patron_id = ? ORDER BY id", sheetId, fromId)) {
            long linkId = ((Number) link.get("ID")).longValue();
            long personId = ((Number) link.get("PERSON_ID")).longValue();
            if (personId == intoId || hasPatron(sheetId, personId, intoId))
                jdbc.update("DELETE FROM person_patron WHERE id = ?", linkId);
            else
                jdbc.update("UPDATE person_patron SET patron_id = ? WHERE id = ?", intoId, linkId);
        }
        // Pool memberships.
        for (Map<String, Object> m : jdbc.queryForList("SELECT id, pool_id, share FROM pool_member"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", sheetId, fromId)) {
            long memberId = ((Number) m.get("ID")).longValue();
            long poolId = ((Number) m.get("POOL_ID")).longValue();
            BigDecimal share = (BigDecimal) m.get("SHARE");
            if (jdbc.update("UPDATE pool_member SET share = share + ? WHERE sheet_id = ? AND pool_id = ? AND person_id = ?",
                    share, sheetId, poolId, intoId) > 0)
                jdbc.update("DELETE FROM pool_member WHERE id = ?", memberId);
            else
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE id = ?", intoId, memberId);
        }
        // Crews: a crew they lead is led by the other; their memberships move to the other (dropped where the
        // other already is in the crew or leads it).
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND crew_id IN"
                + " (SELECT id FROM crew WHERE sheet_id = ? AND lead_id = ?)", sheetId, intoId, sheetId, intoId);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND (crew_id IN"
                + " (SELECT crew_id FROM crew_member WHERE sheet_id = ? AND person_id = ?) OR crew_id IN"
                + " (SELECT id FROM crew WHERE sheet_id = ? AND lead_id = ?))", sheetId, fromId, sheetId, intoId, sheetId, intoId);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        // Figures fixed for closed or soft-closed periods: the merged person's add to the other's.
        for (Map<String, Object> t : jdbc.queryForList("SELECT period_name, total, carried FROM period_person_total"
                + " WHERE sheet_id = ? AND person_id = ?", sheetId, fromId)) {
            String period = (String) t.get("PERIOD_NAME");
            BigDecimal total = (BigDecimal) t.get("TOTAL");
            BigDecimal carried = (BigDecimal) t.get("CARRIED");
            List<Map<String, Object>> own = jdbc.queryForList("SELECT total, carried FROM period_person_total"
                    + " WHERE sheet_id = ? AND period_name = ? AND person_id = ?", sheetId, period, intoId);
            if (own.isEmpty()) {
                jdbc.update("INSERT INTO period_person_total (sheet_id, period_name, person_id, total, carried)"
                        + " VALUES (?, ?, ?, ?, ?)", sheetId, period, intoId, total, carried);
            } else {
                BigDecimal ownCarried = (BigDecimal) own.get(0).get("CARRIED");
                BigDecimal sumCarried = ownCarried == null && carried == null ? null
                        : (ownCarried == null ? BigDecimal.ZERO : ownCarried).add(carried == null ? BigDecimal.ZERO : carried);
                jdbc.update("UPDATE period_person_total SET total = ?, carried = ?"
                        + " WHERE sheet_id = ? AND period_name = ? AND person_id = ?",
                        ((BigDecimal) own.get(0).get("TOTAL")).add(total), sumCarried, sheetId, period, intoId);
            }
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        // The merged person leaves, with their statements, holds, watchers, grades and contact.
        jdbc.update("DELETE FROM statement WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        jdbc.update("DELETE FROM person WHERE id = ? AND sheet_id = ?", fromId, sheetId);
    }

    /** Where a transferred person came from: the sheet, and the name they had there. */
    public record Origin(String sheet, String name) {
    }

    /** The origins of the people on the sheet named so (case and surrounding spaces ignored) who were transferred here. */
    public List<Origin> originsOf(String sheetId, String name) {
        return jdbc.query("SELECT origin_sheet, origin_name FROM person WHERE sheet_id = ?"
                + " AND origin_sheet IS NOT NULL AND LOWER(TRIM(name)) = LOWER(TRIM(?)) ORDER BY id",
                (rs, n) -> new Origin(rs.getString(1), rs.getString(2)), sheetId, name);
    }

    /** A person transferred to another sheet: their id there, and each claim's id there by its id here. */
    public record Transferred(long personId, Map<Long, Long> claimIds) {
    }

    private static final String CLAIM_COPY_COLUMNS = "amount, claim_date, note, status, settled_due, opened_by,"
            + " corrects, due_by, deferred_until, proofs, proofs_photo, split_from, late_entry, reminded_on, tags, tags_used,"
            + " void_reason, edited_by, stated, stated_due, review_user";

    /**
     * Copy a person onto another sheet: their first grade and every dated grade, terms, contact, aliases
     * and holds, and their statements (count, last statement and history). Their claims are copied in the
     * order they were added here (each taking the other sheet's next place, so the newest stays the newest)
     * with their status, dates, note, tags, frozen figures, any figure a statement bound, status logs and comments, with
     * no number (the caller numbers them), no external reference, no lock and no batch. The person stays
     * on this sheet until {@link #removeTransferred}.
     */
    public Transferred transfer(String sheetId, long id, String toSheet) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO person (sheet_id, name, grade, terms, contact, tags, position, origin_sheet, origin_name,"
                    + " statement_count, stated_total, statement_date)"
                    + " SELECT ?, name, grade, terms, contact, tags, " + NEXT_POSITION + ", sheet_id, name,"
                    + " statement_count, stated_total, statement_date"
                    + " FROM person WHERE id = ? AND sheet_id = ?", new String[] { "ID" });
            ps.setString(1, toSheet);
            ps.setString(2, toSheet);
            ps.setLong(3, id);
            ps.setString(4, sheetId);
            return ps;
        }, keys);
        long newId = keys.getKey().longValue();
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, from_date, grade)"
                + " SELECT ?, ?, from_date, grade FROM person_grade WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                toSheet, newId, sheetId, id);
        jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms)"
                + " SELECT ?, ?, from_date, terms FROM person_terms WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                toSheet, newId, sheetId, id);
        jdbc.update("INSERT INTO statement (sheet_id, person_id, seq, due_total, statement_date)"
                + " SELECT ?, ?, seq, due_total, statement_date FROM statement WHERE sheet_id = ? AND person_id = ? ORDER BY seq",
                toSheet, newId, sheetId, id);
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias)"
                + " SELECT ?, ?, alias FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                toSheet, newId, sheetId, id);
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date)"
                + " SELECT ?, ?, from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                toSheet, newId, sheetId, id);
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date)"
                + " SELECT ?, ?, from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                toSheet, newId, sheetId, id);
        Map<Long, Long> claimIds = new java.util.LinkedHashMap<>();
        for (Long claimId : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY list_order, id", Long.class, sheetId, id)) {
            GeneratedKeyHolder ck = new GeneratedKeyHolder();
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement("INSERT INTO claim (sheet_id, person_id, list_order, "
                        + CLAIM_COPY_COLUMNS + ") SELECT ?, ?,"
                        + " (SELECT COALESCE(MAX(o.list_order), 0) + 1 FROM claim o WHERE o.sheet_id = ?), "
                        + CLAIM_COPY_COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ?", new String[] { "ID" });
                ps.setString(1, toSheet);
                ps.setLong(2, newId);
                ps.setString(3, toSheet);
                ps.setLong(4, claimId);
                ps.setString(5, sheetId);
                return ps;
            }, ck);
            long newClaim = ck.getKey().longValue();
            claimIds.put(claimId, newClaim);
            jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due)"
                    + " SELECT ?, ?, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                    toSheet, newClaim, sheetId, claimId);
            jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, text)"
                    + " SELECT ?, ?, by_user, on_date, text FROM claim_comment WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                    toSheet, newClaim, sheetId, claimId);
            jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit)"
                    + " SELECT ?, ?, label, qty, unit FROM claim_line WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                    toSheet, newClaim, sheetId, claimId);
        }
        return new Transferred(newId, claimIds);
    }

    /** Record the sheet's today the transferred person arrived on. */
    public void setArrivedOn(String sheetId, long id, LocalDate on) {
        jdbc.update("UPDATE person SET arrived_on = ? WHERE id = ? AND sheet_id = ?",
                on == null ? null : java.sql.Date.valueOf(on), id, sheetId);
    }

    /** How a person arrived by transfer: the sheet they came from and the day (null: not transferred here). */
    public record Arrival(String fromSheet, LocalDate on) {
    }

    /** How the person arrived on the sheet by transfer; null when they did not (or there is no such person). */
    public Arrival arrival(String sheetId, long id) {
        List<Arrival> found = jdbc.query("SELECT origin_sheet, arrived_on FROM person WHERE id = ? AND sheet_id = ?"
                + " AND origin_sheet IS NOT NULL AND arrived_on IS NOT NULL",
                (rs, n) -> new Arrival(rs.getString(1), rs.getDate(2).toLocalDate()), id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The sheet's today when each of a person's claims was first opened, by claim id (claims never opened: none). */
    public Map<Long, LocalDate> firstOpenedOn(String sheetId, long personId) {
        Map<Long, LocalDate> out = new HashMap<>();
        jdbc.query("SELECT l.claim_id, MIN(l.on_date) FROM claim_log l JOIN claim c ON c.id = l.claim_id"
                + " WHERE l.sheet_id = ? AND c.person_id = ? AND l.status = 'OPEN' GROUP BY l.claim_id",
                (RowCallbackHandler) rs -> out.put(rs.getLong(1), rs.getDate(2).toLocalDate()), sheetId, personId);
        return out;
    }

    /** Set the numbers a claim names (the claim it corrects, the claim it was split from). */
    public void setClaimLinks(String sheetId, long claimId, String corrects, String splitFrom) {
        jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ? AND sheet_id = ?",
                corrects, splitFrom, claimId, sheetId);
    }

    /**
     * A transferred person leaves the sheet entirely: their claims (with logs and comments), patron links
     * either way, pool memberships, watches, statements, holds, grades and aliases, then the person.
     */
    public void removeTransferred(String sheetId, long id) {
        String claimsOf = "SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?";
        // The tags the leaving claims ever carried stay listed as used on this sheet.
        java.util.Set<String> leaving = new java.util.TreeSet<>();
        for (String used : jdbc.queryForList("SELECT tags_used FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND tags_used IS NOT NULL", String.class, sheetId, id))
            for (String t : used.split(",")) if (!t.isBlank()) leaving.add(t.trim());
        for (String t : leaving)
            jdbc.update("MERGE INTO sheet_tag_used (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, t);
        jdbc.update("DELETE FROM claim_log WHERE sheet_id = ? AND claim_id IN (" + claimsOf + ")", sheetId, sheetId, id);
        jdbc.update("DELETE FROM claim_comment WHERE sheet_id = ? AND claim_id IN (" + claimsOf + ")", sheetId, sheetId, id);
        jdbc.update("DELETE FROM claim_line WHERE sheet_id = ? AND claim_id IN (" + claimsOf + ")", sheetId, sheetId, id);
        jdbc.update("DELETE FROM claim WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, id, id);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM statement WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        jdbc.update("DELETE FROM person WHERE id = ? AND sheet_id = ?", id, sheetId);
    }

    private boolean hasPatron(String sheetId, long personId, long patronId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_patron WHERE sheet_id = ? AND person_id = ? AND patron_id = ?",
                Integer.class, sheetId, personId, patronId);
        return n != null && n > 0;
    }
}
