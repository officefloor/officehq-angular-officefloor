package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the people on a sheet. */
@Repository
public class PersonRepository {

    private static final String SELECT =
            "SELECT id, sheet_id, name, version, approver, terms AS base_terms, contact, tags, origin_sheet,"
            + " CASE WHEN EXISTS (SELECT 1 FROM person_terms pt JOIN sheet s ON s.id = person.sheet_id"
            + " WHERE pt.person_id = person.id AND pt.from_date <= s.today)"
            + " THEN (SELECT pt.terms FROM person_terms pt JOIN sheet s ON s.id = person.sheet_id"
            + " WHERE pt.person_id = person.id AND pt.from_date <= s.today ORDER BY pt.from_date DESC LIMIT 1)"
            + " ELSE person.terms END AS today_terms,"
            + " (SELECT LISTAGG(CAST(pt.from_date AS VARCHAR) || ':' || COALESCE(CAST(pt.terms AS VARCHAR), ''), ',')"
            + " WITHIN GROUP (ORDER BY pt.from_date) FROM person_terms pt WHERE pt.person_id = person.id) AS dated_terms,"
            + " (SELECT pg.grade FROM person_grade pg JOIN sheet s ON s.id = person.sheet_id"
            + " WHERE pg.person_id = person.id AND (pg.from_date IS NULL OR pg.from_date <= s.today)"
            + " ORDER BY pg.from_date DESC NULLS LAST LIMIT 1) AS today_grade,"
            + " (SELECT LISTAGG(COALESCE(CAST(pg.from_date AS VARCHAR), '') || ':' || pg.grade, ',')"
            + " WITHIN GROUP (ORDER BY pg.from_date NULLS FIRST) FROM person_grade pg WHERE pg.person_id = person.id) AS grades,"
            + " statement_count, stated_total, statement_date, retired_from,"
            + " (SELECT LISTAGG(COALESCE(CAST(ph.from_date AS VARCHAR), '') || ':' || COALESCE(CAST(ph.to_date AS VARCHAR), ''), ',')"
            + " WITHIN GROUP (ORDER BY ph.id) FROM person_hold ph WHERE ph.person_id = person.id) AS holds,"
            + " (SELECT LISTAGG(CAST(pr.from_date AS VARCHAR) || ':' || CAST(pr.to_date AS VARCHAR), ',')"
            + " WITHIN GROUP (ORDER BY pr.id) FROM person_retirement pr WHERE pr.person_id = person.id) AS past_retirements,"
            + " (SELECT LISTAGG(CAST(ps.snapshot_day AS VARCHAR) || ' ' || COALESCE(CAST(ps.due_total AS VARCHAR), 'n/a'), ',')"
            + " WITHIN GROUP (ORDER BY ps.id) FROM person_snapshot ps WHERE ps.person_id = person.id) AS snapshots,"
            + " (SELECT LISTAGG(COALESCE(CAST(st.statement_date AS VARCHAR), '') || ' ' || COALESCE(CAST(st.due_total AS VARCHAR), 'n/a'), ',')"
            + " WITHIN GROUP (ORDER BY st.seq) FROM person_statement st WHERE st.person_id = person.id) AS statement_lines,"
            + " (SELECT LISTAGG(CAST(pp.patron_id AS VARCHAR), ',') WITHIN GROUP (ORDER BY pp.named, pp.patron_id)"
            + " FROM person_patron pp WHERE pp.person_id = person.id) AS patron_ids,"
            + " (SELECT CASE WHEN person.flag_until IS NOT NULL AND s.today <= person.flag_until THEN person.flag_reason END"
            + " FROM sheet s WHERE s.id = person.sheet_id) AS flag_shown ";

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Person map(ResultSet rs, int n) throws SQLException {
        return new Person(rs.getLong("id"), rs.getString("sheet_id"), rs.getString("name"), rs.getString("today_grade"), rs.getLong("version"),
                rs.getInt("statement_count"), rs.getBigDecimal("stated_total"), rs.getObject("statement_date", LocalDate.class),
                rs.getObject("retired_from", LocalDate.class), holds(rs.getString("holds")), ids(rs.getString("patron_ids")),
                grades(rs.getString("grades")), rs.getObject("today_terms", Integer.class), rs.getString("contact"))
                .withOrigin(rs.getString("origin_sheet")).withPastRetirements(pastRetirements(rs.getString("past_retirements"))).withTags(rs.getString("tags"))
                .withSnapshots(snapshots(rs.getString("snapshots"))).withStatementLines(snapshots(rs.getString("statement_lines")))
                .withTermsHistory(termsHistory(rs.getObject("base_terms", Integer.class), rs.getString("dated_terms")))
                .withFlagShown(rs.getString("flag_shown")).withApprover(rs.getString("approver"));
    }

    private static List<TermsFrom> termsHistory(Integer base, String csv) {
        List<TermsFrom> out = new ArrayList<>();
        out.add(new TermsFrom(base, null));
        if (csv != null && !csv.isBlank()) {
            for (String e : csv.split(",")) {
                String t = e.trim();
                int i = t.indexOf(':');
                String days = t.substring(i + 1);
                out.add(new TermsFrom(days.isEmpty() ? null : Integer.valueOf(days), LocalDate.parse(t.substring(0, i))));
            }
        }
        return out;
    }

    private static List<String> snapshots(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).toList();
    }

    /** Store one snapshot line for the person: the day being left and their due-total on it (null: n/a). */
    public void addSnapshot(long personId, LocalDate day, BigDecimal dueTotal) {
        jdbc.update("INSERT INTO person_snapshot (person_id, snapshot_day, due_total) VALUES (?, ?, ?)", personId, day,
                dueTotal == null ? null : dueTotal.setScale(2));
    }

    private static List<RetirementSpan> pastRetirements(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).map(e -> {
            int i = e.indexOf(':');
            return new RetirementSpan(LocalDate.parse(e.substring(0, i)), LocalDate.parse(e.substring(i + 1)));
        }).toList();
    }

    private static List<GradeFrom> grades(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).map(e -> {
            int i = e.indexOf(':');
            String from = e.substring(0, i);
            return new GradeFrom(e.substring(i + 1), from.isEmpty() ? null : LocalDate.parse(from));
        }).toList();
    }

    private static List<HoldSpan> holds(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).map(e -> {
            int i = e.indexOf(':');
            String from = e.substring(0, i);
            String to = e.substring(i + 1);
            return new HoldSpan(from.isEmpty() ? null : LocalDate.parse(from), to.isEmpty() ? null : LocalDate.parse(to));
        }).toList();
    }

    private static List<Long> ids(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).map(Long::parseLong).toList();
    }

    /** Each person's aliases on the sheet, sorted as names are compared. */
    private Map<Long, List<String>> aliases(String sheetId) {
        Map<Long, List<String>> out = new HashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ? ORDER BY alias_key, alias",
                (RowCallbackHandler) rs -> out.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                        .add(rs.getString("alias")),
                sheetId);
        return out;
    }

    private List<Person> withAliases(String sheetId, List<Person> found) {
        if (found.isEmpty()) return found;
        Map<Long, List<String>> all = aliases(sheetId);
        return found.stream().map(p -> p.withAliases(all.getOrDefault(p.id(), List.of()))).toList();
    }

    /** Everyone on the sheet, in list order (their positions). */
    public List<Person> list(String sheetId) {
        return withAliases(sheetId, jdbc.query(SELECT + "FROM person WHERE sheet_id = ? ORDER BY position, id",
                PersonRepository::map, sheetId));
    }

    /** The ids of everyone on the sheet, in list order. */
    public List<Long> orderedIds(String sheetId) {
        return jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id", Long.class, sheetId);
    }

    /** The next position at the end of the sheet's list. */
    private long endPosition(String sheetId) {
        Long max = jdbc.queryForObject("SELECT MAX(position) FROM person WHERE sheet_id = ?", Long.class, sheetId);
        return max == null ? 1 : max + 1;
    }

    /**
     * Swap the person with the one above ({@code up}) or below them in the list: their new place, counting from 1;
     * -1 when there is no one there to swap with (nothing changes).
     */
    public int move(String sheetId, long id, boolean up) {
        List<Long> order = orderedIds(sheetId);
        int at = order.indexOf(id);
        if (at < 0) return -1;
        int to = up ? at - 1 : at + 1;
        if (to < 0 || to >= order.size()) return -1;
        // Re-number the whole list contiguously with the two swapped, so positions stay distinct.
        Long other = order.get(to);
        order.set(to, id);
        order.set(at, other);
        for (int i = 0; i < order.size(); i++) {
            jdbc.update("UPDATE person SET position = ? WHERE sheet_id = ? AND id = ? AND position <> ?",
                    i + 1, sheetId, order.get(i), i + 1);
        }
        return to + 1;
    }

    public Optional<Person> find(String sheetId, long id) {
        return withAliases(sheetId, jdbc.query(SELECT + "FROM person WHERE sheet_id = ? AND id = ?",
                PersonRepository::map, sheetId, id)).stream().findFirst();
    }

    /** The person on the sheet with this name, ignoring case and surrounding spaces. */
    public Optional<Person> findByName(String sheetId, String name) {
        return withAliases(sheetId, jdbc.query(SELECT + "FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?)) ORDER BY id",
                PersonRepository::map, sheetId, name)).stream().findFirst();
    }

    /** The person on the sheet with this name or alias, as names are compared. */
    public Optional<Person> findByNameOrAlias(String sheetId, String name) {
        Optional<Person> byName = findByName(sheetId, name);
        if (byName.isPresent()) return byName;
        List<Long> ids = jdbc.queryForList("SELECT person_id FROM person_alias WHERE sheet_id = ? AND alias_key = ?",
                Long.class, sheetId, key(name));
        return ids.isEmpty() ? Optional.empty() : find(sheetId, ids.get(0));
    }

    /** A name or alias as names are compared: trimmed and lower-cased. */
    private static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    /** Whether any person on the sheet has this alias, as names are compared. */
    public boolean aliasTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** Give the person an alias (stored trimmed); the caller has checked it is not taken. */
    public void addAlias(String sheetId, long personId, String alias) {
        jdbc.update("INSERT INTO person_alias (person_id, alias_key, sheet_id, alias) VALUES (?, ?, ?, ?)",
                personId, key(alias), sheetId, alias.trim());
    }

    /** Pass as {@code exceptId} to {@link #nameTaken} when no existing person is being changed. */
    public static final long NO_PERSON = -1;

    /** Whether another person on the sheet has this name, ignoring case and surrounding spaces. */
    public boolean nameTaken(String sheetId, String name, long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?))"
                        + " AND id <> ?",
                Integer.class, sheetId, name, exceptId);
        return n != null && n > 0;
    }

    /** Whether another person on the sheet has this contact (null: none, never taken). */
    public boolean contactTaken(String sheetId, String contact, long exceptId) {
        if (contact == null) return false;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, sheetId, contact, exceptId);
        return n != null && n > 0;
    }

    /** Set the person's tags (sorted and comma separated; null: none). */
    public void setTags(String sheetId, long id, String tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE sheet_id = ? AND id = ?", tags, sheetId, id);
    }

    /** Set the person's contact (null: none). */
    public void setContact(String sheetId, long id, String contact) {
        jdbc.update("UPDATE person SET contact = ? WHERE sheet_id = ? AND id = ?", contact, sheetId, id);
    }

    public Person insert(String sheetId, String name, String grade, Integer terms) {
        return insert(sheetId, name, grade, terms, null);
    }

    public Person insert(String sheetId, String name, String grade, Integer terms, String contact) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        long position = endPosition(sheetId);
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, terms, contact, position) VALUES (?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            ps.setObject(4, terms, java.sql.Types.INTEGER);
            ps.setString(5, contact);
            ps.setLong(6, position);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) VALUES (?, NULL, ?)", id, grade);
        return new Person(id, sheetId, name, grade, 0, 0, null, null, null, List.of(), List.of(),
                List.of(new GradeFrom(grade, null)), terms, contact);
    }

    /** Record the person's grade from a date, replacing one already recorded from that date. */
    public void recordGrade(long id, String grade, LocalDate from) {
        jdbc.update("DELETE FROM person_grade WHERE person_id = ? AND from_date = ?", id, from);
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) VALUES (?, ?, ?)", id, from, grade);
    }

    /** A retroactive grade merge: every grade record of the person on {@code from} becomes {@code into}. */
    public void regrade(long id, String from, String into) {
        jdbc.update("UPDATE person_grade SET grade = ? WHERE person_id = ? AND grade = ?", into, id, from);
    }

    /**
     * Change a person's name, raising its version (grades are recorded with {@link #recordGrade});
     * the person is still at that version. False when there is no such person (at that version).
     */
    public boolean update(String sheetId, long id, String name, Long version) {
        if (version == null) {
            return jdbc.update("UPDATE person SET name = ?, version = version + 1"
                    + " WHERE sheet_id = ? AND id = ?", name, sheetId, id) == 1;
        }
        return jdbc.update("UPDATE person SET name = ?, version = version + 1"
                + " WHERE sheet_id = ? AND id = ? AND version = ?", name, sheetId, id, version) == 1;
    }

    /** Record the person's own terms from a date (null terms: none), replacing those already recorded from that date. */
    public void recordTerms(long id, Integer terms, LocalDate from) {
        jdbc.update("DELETE FROM person_terms WHERE person_id = ? AND from_date = ?", id, from);
        jdbc.update("INSERT INTO person_terms (person_id, from_date, terms) VALUES (?, ?, ?)", id, from, terms);
    }

    /** Set the person's own terms from the beginning of time (null: none). */
    public void setTerms(String sheetId, long id, Integer terms) {
        jdbc.update("UPDATE person SET terms = ? WHERE sheet_id = ? AND id = ?", terms, sheetId, id);
    }

    /** Retire the person from this date. */
    public void retire(String sheetId, long id, LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE sheet_id = ? AND id = ?", from, sheetId, id);
    }

    /** Unretire the person: no longer retired, the retirement kept as a past one from its date to {@code on}. */
    public void unretire(String sheetId, long id, LocalDate from, LocalDate on) {
        jdbc.update("INSERT INTO person_retirement (person_id, from_date, to_date) VALUES (?, ?, ?)", id, from, on);
        jdbc.update("UPDATE person SET retired_from = NULL WHERE sheet_id = ? AND id = ?", sheetId, id);
    }

    /** Name the user as the person's approver (null: none), replacing any they had. */
    public void setApprover(long id, String user) {
        jdbc.update("UPDATE person SET approver = ? WHERE id = ?", user, id);
    }

    /** Flag the person with a reason until a date (inclusive), replacing any flag they had. */
    public void setFlag(long id, String reason, LocalDate until) {
        jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ?", reason, until, id);
    }

    /** Add a hold on the person from a date to a date (null: no end). */
    public void addHold(long id, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO person_hold (person_id, from_date, to_date) VALUES (?, ?, ?)", id, from, to);
    }

    /** Record a statement taken for the person: one more, with its due-total (null: n/a) and date. */
    public void recordStatement(String sheetId, long id, BigDecimal dueTotal, LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE sheet_id = ? AND id = ?", dueTotal, date, sheetId, id);
        jdbc.update("INSERT INTO person_statement (person_id, seq, due_total, statement_date)"
                + " SELECT id, statement_count, stated_total, statement_date FROM person WHERE sheet_id = ? AND id = ?",
                sheetId, id);
    }

    /**
     * Cancel the person's last statement: one fewer, and the row shows the statement before it (none when it is
     * not recorded). The caller has checked the person has a statement.
     */
    public void cancelStatement(String sheetId, long id, int count) {
        jdbc.update("DELETE FROM person_statement WHERE person_id = ? AND seq = ?", id, count);
        var before = jdbc.queryForList("SELECT due_total, statement_date FROM person_statement WHERE person_id = ? AND seq = ?",
                id, count - 1);
        BigDecimal total = before.isEmpty() ? null : (BigDecimal) before.get(0).get("DUE_TOTAL");
        Object rawDate = before.isEmpty() ? null : before.get(0).get("STATEMENT_DATE");
        LocalDate date = rawDate instanceof java.sql.Date d ? d.toLocalDate() : rawDate instanceof LocalDate l ? l : null;
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                count - 1, total, date, sheetId, id);
    }

    /** Name another person as this person's patron; false when they already were. */
    public boolean addPatron(long personId, long patronId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_patron WHERE person_id = ? AND patron_id = ?",
                Integer.class, personId, patronId);
        if (n != null && n > 0) return false;
        return jdbc.update("INSERT INTO person_patron (person_id, patron_id) VALUES (?, ?)", personId, patronId) == 1;
    }

    /**
     * Merge {@code from} into {@code into}: from's claims move to into (numbers and dates kept, listed after into's in
     * the order they were added, keeping the figure a statement bound them to); from's statements join into's (see
     * {@link #joinStatements}); from's name and aliases become into's aliases;
     * from's patrons are added to into's and anyone naming from as patron names into instead (never into itself, no
     * repeats); from's pool memberships move to into (shares added where into is already a member, at most 100). Then
     * from leaves the sheet, with their holds, watchers and contact.
     */
    public void merge(String sheetId, Person from, Person into) {
        long f = from.id();
        long t = into.id();
        List<Long> moved = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed, id",
                Long.class, sheetId, f);
        for (Long claimId : moved) {
            jdbc.update("UPDATE claim SET person_id = ?,"
                    + " listed = NEXT VALUE FOR claim_listed_seq WHERE id = ?", t, claimId);
        }
        joinStatements(sheetId, f, t);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE person_id = ?", t, f);
        jdbc.update("INSERT INTO person_patron (person_id, patron_id) SELECT ?, pp.patron_id FROM person_patron pp"
                + " WHERE pp.person_id = ? AND pp.patron_id <> ? AND NOT EXISTS (SELECT 1 FROM person_patron x"
                + " WHERE x.person_id = ? AND x.patron_id = pp.patron_id) ORDER BY pp.named, pp.patron_id", t, f, t, t);
        jdbc.update("INSERT INTO person_patron (person_id, patron_id, named) SELECT pp.person_id, ?, pp.named FROM person_patron pp"
                + " WHERE pp.patron_id = ? AND pp.person_id <> ? AND NOT EXISTS (SELECT 1 FROM person_patron x"
                + " WHERE x.person_id = pp.person_id AND x.patron_id = ?)", t, f, t, t);
        var memberships = jdbc.queryForList("SELECT pool_name, share FROM pool_member WHERE sheet_id = ? AND person_id = ?",
                sheetId, f);
        for (var m : memberships) {
            String pool = (String) m.get("POOL_NAME");
            BigDecimal share = (BigDecimal) m.get("SHARE");
            int updated = jdbc.update("UPDATE pool_member SET share = LEAST(share + ?, 100) WHERE sheet_id = ? AND pool_name = ?"
                    + " AND person_id = ?", share, sheetId, pool, t);
            if (updated == 0) {
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE sheet_id = ? AND pool_name = ? AND person_id = ?",
                        t, sheetId, pool, f);
            }
        }
        // A crew is also a pool: the merged person's crew lead and crew memberships move to the other too (the other
        // leaving a crew's members when they become its lead, and a membership they already hold not doubled).
        jdbc.update("DELETE FROM crew_member m WHERE m.sheet_id = ? AND m.person_id = ? AND EXISTS (SELECT 1 FROM crew c"
                + " WHERE c.sheet_id = m.sheet_id AND c.name = m.crew_name AND c.lead_person_id = ?)", sheetId, t, f);
        jdbc.update("UPDATE crew SET lead_person_id = ? WHERE sheet_id = ? AND lead_person_id = ?", t, sheetId, f);
        jdbc.update("DELETE FROM crew_member m WHERE m.sheet_id = ? AND m.person_id = ? AND (EXISTS (SELECT 1 FROM crew c"
                + " WHERE c.sheet_id = m.sheet_id AND c.name = m.crew_name AND c.lead_person_id = ?) OR EXISTS (SELECT 1"
                + " FROM crew_member x WHERE x.sheet_id = m.sheet_id AND x.crew_name = m.crew_name AND x.person_id = ?))",
                sheetId, f, t, t);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE sheet_id = ? AND person_id = ?", t, sheetId, f);
        foldPeriodFigures(sheetId, f, t);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, f);
        if (!aliasTaken(sheetId, from.name())) addAlias(sheetId, t, from.name());
    }

    /** The last merge into a person on a sheet: who made it, on which sheet-today, and whether it has been undone. */
    public record MergeEntry(long id, long fromId, String fromName, String byUser, LocalDate mergedOn,
            boolean nameAliasAdded, boolean undone) {
    }

    /**
     * Merge {@code from} into {@code into} as {@link #merge} does, first logging what an undo needs: the merged
     * person's row, grades and terms as they are, the claims that move and the aliases that are theirs.
     */
    public void mergeLogged(String sheetId, Person from, Person into, String user, LocalDate today) {
        long f = from.id();
        boolean nameAliasAdded = !aliasTaken(sheetId, from.name());
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO merge_log (sheet_id, into_id, from_id, from_name,"
                    + " by_user, merged_on, name_alias_added) VALUES (?, ?, ?, ?, ?, ?, ?)", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, into.id());
            ps.setLong(3, f);
            ps.setString(4, from.name());
            ps.setString(5, user);
            ps.setObject(6, today);
            ps.setBoolean(7, nameAliasAdded);
            return ps;
        }, keys);
        long mergeId = keys.getKey().longValue();
        String cols = String.join(", ", copyableColumns());
        jdbc.update("INSERT INTO merge_log_person (merge_id, " + cols + ") SELECT ?, " + cols
                + " FROM person WHERE sheet_id = ? AND id = ?", mergeId, sheetId, f);
        jdbc.update("INSERT INTO merge_log_grade (merge_id, from_date, grade) SELECT ?, from_date, grade"
                + " FROM person_grade WHERE person_id = ?", mergeId, f);
        jdbc.update("INSERT INTO merge_log_terms (merge_id, from_date, terms) SELECT ?, from_date, terms"
                + " FROM person_terms WHERE person_id = ?", mergeId, f);
        jdbc.update("INSERT INTO merge_log_claim (merge_id, claim_id) SELECT ?, id FROM claim"
                + " WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, f);
        jdbc.update("INSERT INTO merge_log_alias (merge_id, alias) SELECT ?, alias FROM person_alias"
                + " WHERE person_id = ?", mergeId, f);
        merge(sheetId, from, into);
    }

    /** The last merge into the person on the sheet, if any. */
    public Optional<MergeEntry> lastMergeInto(String sheetId, long intoId) {
        return jdbc.query("SELECT id, from_id, from_name, by_user, merged_on, name_alias_added, undone FROM merge_log"
                + " WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC LIMIT 1",
                (rs, n) -> new MergeEntry(rs.getLong("id"), rs.getLong("from_id"), rs.getString("from_name"),
                        rs.getString("by_user"), rs.getObject("merged_on", LocalDate.class),
                        rs.getBoolean("name_alias_added"), rs.getBoolean("undone")),
                sheetId, intoId).stream().findFirst();
    }

    /**
     * Undo a merge into {@code intoId}: the merged person is back, with their own id, at the end of the list, with
     * their grades and terms, the claims that came from them (as they are now) and their own aliases, which leave
     * the other's (as does their name, when the merge made it an alias). Patron and pool changes stay.
     */
    public void undoMerge(String sheetId, long intoId, MergeEntry entry) {
        long f = entry.fromId();
        String cols = String.join(", ", copyableColumns());
        jdbc.update("INSERT INTO person (" + cols + ") SELECT " + cols + " FROM merge_log_person WHERE merge_id = ?",
                entry.id());
        jdbc.update("UPDATE person SET position = (SELECT COALESCE(MAX(q.position), 0) + 1 FROM person q"
                + " WHERE q.sheet_id = ? AND q.id <> ?) WHERE sheet_id = ? AND id = ?", sheetId, f, sheetId, f);
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) SELECT ?, from_date, grade"
                + " FROM merge_log_grade WHERE merge_id = ?", f, entry.id());
        jdbc.update("INSERT INTO person_terms (person_id, from_date, terms) SELECT ?, from_date, terms"
                + " FROM merge_log_terms WHERE merge_id = ?", f, entry.id());
        jdbc.update("UPDATE claim SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT claim_id FROM merge_log_claim WHERE merge_id = ?)", f, sheetId, intoId, entry.id());
        if (entry.nameAliasAdded()) {
            jdbc.update("DELETE FROM person_alias WHERE person_id = ? AND alias_key = ?", intoId, key(entry.fromName()));
        }
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE person_id = ? AND alias IN"
                + " (SELECT alias FROM merge_log_alias WHERE merge_id = ?)", f, intoId, entry.id());
        jdbc.update("UPDATE merge_log SET undone = TRUE WHERE id = ?", entry.id());
    }

    /** The person columns a merge log keeps and an undo writes back: stored (not generated) in both tables. */
    private List<String> copyableColumns() {
        return jdbc.queryForList("SELECT p.COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS p JOIN INFORMATION_SCHEMA.COLUMNS m"
                + " ON m.TABLE_SCHEMA = p.TABLE_SCHEMA AND m.TABLE_NAME = 'MERGE_LOG_PERSON' AND m.COLUMN_NAME = p.COLUMN_NAME"
                + " WHERE p.TABLE_SCHEMA = 'PUBLIC' AND p.TABLE_NAME = 'PERSON' AND p.IS_GENERATED = 'NEVER'"
                + " AND m.IS_GENERATED = 'NEVER' ORDER BY p.ORDINAL_POSITION", String.class);
    }

    /**
     * Fold {@code from}'s figures fixed for closed (or soft-closed) periods, and their pasted opening balances, into
     * {@code into}'s: each period's figure becomes the sum of both (a row only {@code from} has moves to {@code into}).
     */
    private void foldPeriodFigures(String sheetId, long from, long into) {
        String[][] tables = { { "period_person_total", "total" }, { "period_person_carried", "carried" },
                { "period_person_opening", "amount" } };
        for (String[] t : tables) {
            String table = t[0];
            String col = t[1];
            jdbc.update("UPDATE " + table + " x SET " + col + " = " + col + " + (SELECT y." + col + " FROM " + table + " y"
                    + " WHERE y.sheet_id = x.sheet_id AND y.period_name = x.period_name AND y.person_id = ?)"
                    + " WHERE x.sheet_id = ? AND x.person_id = ? AND EXISTS (SELECT 1 FROM " + table + " y"
                    + " WHERE y.sheet_id = x.sheet_id AND y.period_name = x.period_name AND y.person_id = ?)",
                    from, sheetId, into, from);
            jdbc.update("UPDATE " + table + " x SET person_id = ? WHERE x.sheet_id = ? AND x.person_id = ?"
                    + " AND NOT EXISTS (SELECT 1 FROM " + table + " y WHERE y.sheet_id = x.sheet_id"
                    + " AND y.period_name = x.period_name AND y.person_id = ?)", into, sheetId, from, into);
        }
    }

    /**
     * Join {@code from}'s statements to {@code into}'s: into's count becomes their own plus from's, from's statements
     * numbered before into's; into's last statement stays theirs (or, having none, becomes from's).
     */
    private void joinStatements(String sheetId, long from, long into) {
        var counts = jdbc.queryForList("SELECT id, statement_count, stated_total, statement_date FROM person"
                + " WHERE sheet_id = ? AND id IN (?, ?)", sheetId, from, into);
        int fc = 0;
        int ic = 0;
        for (var r : counts) {
            int c = ((Number) r.get("STATEMENT_COUNT")).intValue();
            if (((Number) r.get("ID")).longValue() == from) fc = c; else ic = c;
        }
        if (fc == 0) return;
        jdbc.update("UPDATE person_statement SET seq = -(seq + ?) WHERE person_id = ?", fc, into);
        jdbc.update("UPDATE person_statement SET person_id = ? WHERE person_id = ?", into, from);
        jdbc.update("UPDATE person_statement SET seq = -seq WHERE person_id = ? AND seq < 0", into);
        if (ic > 0) {
            jdbc.update("UPDATE person SET statement_count = ? WHERE sheet_id = ? AND id = ?", ic + fc, sheetId, into);
        } else {
            jdbc.update("UPDATE person p SET statement_count = ?, stated_total = (SELECT f.stated_total FROM person f"
                    + " WHERE f.id = ?), statement_date = (SELECT f.statement_date FROM person f WHERE f.id = ?)"
                    + " WHERE p.sheet_id = ? AND p.id = ?", fc, from, from, sheetId, into);
        }
    }

    /**
     * Merge a person who has just arrived by transfer into {@code into}, as {@link #merge} does, joining their names:
     * every alias and the name of {@code from} become aliases of {@code into} even where one compares equal to an alias
     * {@code into} already has (only exact repeats, and anything equal to into's own name as names are compared, are
     * left out).
     */
    public void mergeJoining(String sheetId, Person from, Person into) {
        String intoKey = key(into.name());
        List<String> held = new ArrayList<>(into.aliases());
        for (String alias : from.aliases()) {
            if (held.contains(alias.trim()) || key(alias).equals(intoKey)) {
                jdbc.update("DELETE FROM person_alias WHERE person_id = ? AND alias = ?", from.id(), alias.trim());
            } else {
                held.add(alias.trim());
            }
        }
        merge(sheetId, from, into);
        String name = from.name().trim();
        if (!key(name).equals(intoKey) && !held.contains(name)) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE person_id = ? AND alias = ?",
                    Integer.class, into.id(), name);
            if (n == null || n == 0) addAlias(sheetId, into.id(), name);
        }
    }

    /**
     * The person's numbered claims on the sheet, in the order they were opened: by the sheet's today on the first
     * OPEN row of each claim's log (its date when it has none), then by the order they were added.
     */
    public List<Long> numberedClaimsInOpenOrder(String sheetId, long personId) {
        return jdbc.queryForList("SELECT c.id FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? AND c.claim_number IS NOT NULL"
                + " ORDER BY COALESCE((SELECT l.log_date FROM claim_log l WHERE l.claim_id = c.id AND l.status = 'OPEN'"
                + " ORDER BY l.id LIMIT 1), c.claim_date), c.id", Long.class, sheetId, personId);
    }

    /**
     * Move the person from {@code fromSheet} to {@code toSheet}: their grades, terms, contact and aliases go with them,
     * and their claims with status, dates, notes, frozen figures, tags and logs. Claims lose their number (the caller
     * renumbers them), their reference, lock and settle batch, but keep the figure a statement bound them to; the person
     * keeps their statements. Patron links, pool memberships, holds, watches and closed-period figures stay behind (dropped).
     */
    public void transfer(String fromSheet, String toSheet, long id) {
        transfer(fromSheet, toSheet, id, false);
    }

    /**
     * Move the person as {@link #transfer(String, String, long)} does; when {@code toMerge}, they arrive under a
     * placeholder name (their name may already be held there, as names are compared) to be merged straight away.
     */
    public void transfer(String fromSheet, String toSheet, long id, boolean toMerge) {
        if (toMerge) {
            jdbc.update("UPDATE person SET name = ? WHERE sheet_id = ? AND id = ?", "\u0000transfer-" + id, fromSheet, id);
        }
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", id, id);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("UPDATE crew SET lead_person_id = NULL WHERE sheet_id = ? AND lead_person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_watch WHERE person_id = ?", id);
        jdbc.update("DELETE FROM person_hold WHERE person_id = ?", id);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", id);
        jdbc.update("DELETE FROM period_person_carried WHERE person_id = ?", id);
        jdbc.update("DELETE FROM period_person_opening WHERE person_id = ?", id);
        jdbc.update("UPDATE person SET sheet_id = ?,"
                + " version = version + 1, position = ?, origin_sheet = ?, arrived_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND id = ?", toSheet, endPosition(toSheet), fromSheet, toSheet, fromSheet, id);
        jdbc.update("UPDATE person_alias SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("UPDATE claim SET sheet_id = ?, claim_number = NULL, ext_ref = NULL,"
                + " locked_by = NULL, settle_batch = NULL WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        List<String> tags = jdbc.queryForList("SELECT tags FROM claim WHERE sheet_id = ? AND person_id = ? AND tags IS NOT NULL",
                String.class, toSheet, id);
        for (String csv : tags) {
            for (String tag : csv.split(",")) {
                if (!tag.isEmpty()) {
                    jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", toSheet, tag);
                }
            }
        }
    }

    /** The sheet's today on which the person arrived on it by transfer (empty: they did not arrive by transfer). */
    public java.util.Optional<java.time.LocalDate> arrivedOn(String sheetId, long id) {
        return jdbc.query("SELECT arrived_on FROM person WHERE sheet_id = ? AND id = ? AND origin_sheet IS NOT NULL",
                (rs, n) -> rs.getObject("arrived_on", java.time.LocalDate.class), sheetId, id)
                .stream().filter(java.util.Objects::nonNull).findFirst();
    }

    /** Remap the person's claims' corrects and split-from numbers through {@code numbers} (old to new; unknown: none). */
    public void renumberReferences(String sheetId, long personId, Map<String, String> numbers) {
        var rows = jdbc.queryForList("SELECT id, corrects, split_from FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND (corrects IS NOT NULL OR split_from IS NOT NULL)", sheetId, personId);
        for (var r : rows) {
            String corrects = (String) r.get("CORRECTS");
            String splitFrom = (String) r.get("SPLIT_FROM");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                    corrects == null ? null : numbers.get(corrects), splitFrom == null ? null : numbers.get(splitFrom),
                    r.get("ID"));
        }
    }
}
