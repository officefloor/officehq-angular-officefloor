package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the people on each sheet. */
@Repository
public class PersonRepository {

    private static final String COLUMNS =
            "id, sheet_id, origin_sheet_id, name, grade, version, terms, contact, tags, statement_count, stated_total_cents, statement_date, retired_from,"
                    + " (SELECT LISTAGG(CAST(pp.patron_id AS VARCHAR), ',')"
                    + " WITHIN GROUP (ORDER BY pp.named_seq) FROM person_patron pp"
                    + " WHERE pp.person_id = person.id) AS patron_ids,"
                    + " (SELECT LISTAGG(COALESCE(CAST(pg.from_date AS VARCHAR), '') || ':' || pg.grade, ',')"
                    + " FROM person_grade pg WHERE pg.person_id = person.id) AS grade_history,"
                    + " (SELECT LISTAGG(CAST(ph.from_date AS VARCHAR) || ':' || COALESCE(CAST(ph.to_date AS VARCHAR), ''), ',')"
                    + " WITHIN GROUP (ORDER BY ph.id) FROM person_hold ph WHERE ph.person_id = person.id) AS hold_list,"
                    + " (SELECT LISTAGG(pa.alias, '\n') WITHIN GROUP (ORDER BY pa.alias_key, pa.alias)"
                    + " FROM person_alias pa WHERE pa.person_id = person.id) AS alias_list,"
                    + " (SELECT LISTAGG(CAST(pr.from_date AS VARCHAR) || ':' || CAST(pr.to_date AS VARCHAR), ',')"
                    + " WITHIN GROUP (ORDER BY pr.id) FROM person_retirement pr WHERE pr.person_id = person.id) AS retirement_list,"
                    + " (SELECT LISTAGG(CAST(ps.left_date AS VARCHAR) || ' ' || COALESCE(CAST(ps.due_cents AS VARCHAR), 'n/a'), ',')"
                    + " WITHIN GROUP (ORDER BY ps.id) FROM person_snapshot ps WHERE ps.person_id = person.id) AS snapshot_list,"
                    + " (SELECT LISTAGG(CAST(st.statement_date AS VARCHAR) || ' ' || COALESCE(CAST(st.total_cents AS VARCHAR), 'n/a'), ',')"
                    + " WITHIN GROUP (ORDER BY st.taken_on, st.id) FROM person_statement st WHERE st.person_id = person.id) AS statement_list,"
                    + " (SELECT LISTAGG(CAST(pt.from_date AS VARCHAR) || ':' || COALESCE(CAST(pt.days AS VARCHAR), ''), ',')"
                    + " WITHIN GROUP (ORDER BY pt.from_date) FROM person_terms pt WHERE pt.person_id = person.id) AS terms_list,"
                    + " (SELECT s.today FROM sheet s WHERE s.id = person.sheet_id) AS sheet_today";

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Person map(ResultSet rs, int i) throws SQLException {
        java.sql.Date stated = rs.getDate("statement_date");
        java.sql.Date retired = rs.getDate("retired_from");
        java.sql.Date stored = rs.getDate("sheet_today");
        // a read made at the screen's preview date reads the sheet's today as that date
        java.sql.Date today = stored == null ? null
                : java.sql.Date.valueOf(net.officefloor.hq.app.history.PreviewView.orToday(stored.toLocalDate()));
        List<GradeFrom> grades = grades(rs.getString("grade_history"), rs.getString("grade"));
        String inForce = today == null ? null : GradeFrom.inForce(grades, today.toLocalDate());
        Integer baseTerms = rs.getObject("terms", Integer.class);
        List<TermsFrom> datedTerms = datedTerms(rs.getString("terms_list"));
        TermsFrom termsNow = today == null ? null : TermsFrom.inForce(datedTerms, today.toLocalDate());
        return new Person(rs.getLong("id"), rs.getString("sheet_id"), rs.getString("name"),
                inForce == null ? rs.getString("grade") : inForce, rs.getLong("version"), rs.getInt("statement_count"),
                rs.getObject("stated_total_cents", Long.class), stated == null ? null : stated.toLocalDate(),
                retired == null ? null : retired.toLocalDate(), holds(rs.getString("hold_list")), ids(rs.getString("patron_ids")), grades,
                termsNow == null ? baseTerms : termsNow.days(), rs.getString("contact"), aliases(rs.getString("alias_list")),
                rs.getString("origin_sheet_id"), holds(rs.getString("retirement_list")), rs.getString("tags"),
                snapshots(rs.getString("snapshot_list")), snapshots(rs.getString("statement_list")),
                baseTerms, datedTerms);
    }

    /** The person's dated own terms from "from:days" pairs (blank days: none of their own), oldest first. */
    private static List<TermsFrom> datedTerms(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        return java.util.Arrays.stream(joined.split(","))
                .map(String::trim)
                .map(pair -> {
                    int at = pair.indexOf(':');
                    String days = pair.substring(at + 1);
                    return new TermsFrom(days.isEmpty() ? null : Integer.valueOf(days),
                            java.time.LocalDate.parse(pair.substring(0, at)));
                })
                .sorted(java.util.Comparator.comparing(TermsFrom::from))
                .toList();
    }

    /** The person's dated grades from "from:grade" pairs (blank from: from the beginning of time), oldest first. */
    private static List<GradeFrom> grades(String joined, String first) {
        if (joined == null || joined.isBlank()) return List.of(new GradeFrom(first, null));
        return java.util.Arrays.stream(joined.split(","))
                .map(String::trim)
                .map(pair -> {
                    int at = pair.lastIndexOf(':');
                    String from = pair.substring(0, at);
                    return new GradeFrom(pair.substring(at + 1), from.isEmpty() ? null : java.time.LocalDate.parse(from));
                })
                .sorted(java.util.Comparator.comparing(GradeFrom::from,
                        java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())))
                .toList();
    }

    /** The person's snapshot lines from "day cents" entries (cents "n/a" when none), oldest first. */
    private static List<String> snapshots(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        return java.util.Arrays.stream(joined.split(","))
                .map(String::trim)
                .map(e -> {
                    int at = e.indexOf(' ');
                    String cents = e.substring(at + 1);
                    return e.substring(0, at) + " "
                            + (cents.equals("n/a") ? "n/a" : net.officefloor.hq.app.claim.Claim.money(Long.parseLong(cents)));
                })
                .toList();
    }

    /** Records a snapshot for the person: the day being left and their due-total on it (null: n/a). */
    public void addSnapshot(long personId, java.time.LocalDate day, Long dueCents) {
        jdbc.update("INSERT INTO person_snapshot (person_id, left_date, due_cents) VALUES (?, ?, ?)", personId, day, dueCents);
    }

    /** The person's holds from "from:to" pairs (blank to: open-ended), in the order they were added. */
    private static List<Hold> holds(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        return java.util.Arrays.stream(joined.split(","))
                .map(String::trim)
                .map(pair -> {
                    int at = pair.indexOf(':');
                    String to = pair.substring(at + 1);
                    return new Hold(java.time.LocalDate.parse(pair.substring(0, at)),
                            to.isEmpty() ? null : java.time.LocalDate.parse(to));
                })
                .toList();
    }

    /** The person's aliases, sorted as names are compared (ignoring case). */
    private static List<String> aliases(String joined) {
        if (joined == null || joined.isEmpty()) return List.of();
        return java.util.Arrays.stream(joined.split("\n"))
                .sorted(java.util.Comparator.comparing((String a) -> a.toLowerCase(java.util.Locale.ROOT))
                        .thenComparing(java.util.Comparator.naturalOrder()))
                .toList();
    }

    private static List<Long> ids(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        return java.util.Arrays.stream(joined.split(",")).map(String::trim).map(Long::valueOf).toList();
    }

    /** The sheet's people in list order (by position). */
    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? ORDER BY list_position, id",
                PersonRepository::map, sheetId);
    }

    /** The person with this id on this sheet, or null. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query(
                "SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ?",
                PersonRepository::map, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The person on the sheet with this name or alias (ignoring case and surrounding spaces), or null. */
    public Person findByName(String sheetId, String name) {
        List<Person> found = jdbc.query(
                "SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND (name_key = LOWER(TRIM(?))"
                        + " OR id IN (SELECT pa.person_id FROM person_alias pa WHERE pa.sheet_id = ?"
                        + " AND pa.alias_key = LOWER(TRIM(?)))) ORDER BY id",
                PersonRepository::map, sheetId, name, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Whether another person on the sheet already has this name, or any person has it as an alias,
     * ignoring case and surrounding spaces; {@code exceptId} (when given) is the person being renamed, who does not count.
     */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?))"
                        + " AND id <> ?",
                Integer.class, sheetId, name, exceptId == null ? -1L : exceptId);
        return (count != null && count > 0) || aliasInUse(sheetId, name);
    }

    /**
     * Whether any of these sheets has a person with this name or alias, ignoring case and surrounding spaces;
     * {@code exceptId} (when given) is a person who does not count.
     */
    public boolean nameInSheets(java.util.Collection<String> sheetIds, String name, Long exceptId) {
        long except = exceptId == null ? -1L : exceptId;
        for (String sheetId : sheetIds) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id <> ? AND (name_key = LOWER(TRIM(?))"
                            + " OR id IN (SELECT pa.person_id FROM person_alias pa WHERE pa.sheet_id = ?"
                            + " AND pa.alias_key = LOWER(TRIM(?))))",
                    Integer.class, sheetId, except, name, sheetId, name);
            if (count != null && count > 0) return true;
        }
        return false;
    }

    /** Every name and alias used on these sheets, case-folded and trimmed. */
    public java.util.Set<String> namesInSheets(java.util.Collection<String> sheetIds) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String sheetId : sheetIds) {
            out.addAll(jdbc.queryForList("SELECT LOWER(TRIM(name)) FROM person WHERE sheet_id = ?", String.class, sheetId));
            out.addAll(jdbc.queryForList("SELECT LOWER(TRIM(alias)) FROM person_alias WHERE sheet_id = ?", String.class, sheetId));
        }
        return out;
    }

    /** Whether any person on the sheet has this alias, ignoring case and surrounding spaces. */
    public boolean aliasInUse(String sheetId, String alias) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(TRIM(?))",
                Integer.class, sheetId, alias);
        return count != null && count > 0;
    }

    /**
     * Gives the person an alias (stored trimmed); false (nothing changed) when it equals, ignoring case and
     * surrounding spaces, any name or alias on the sheet.
     */
    public boolean addAlias(String sheetId, long personId, String alias) {
        if (nameInUse(sheetId, alias, null)) return false;
        jdbc.update("INSERT INTO person_alias (person_id, sheet_id, alias) VALUES (?, ?, ?)", personId, sheetId, alias.trim());
        return true;
    }

    /** Adds a person to the sheet. */
    public Person insert(String sheetId, String name, String grade, Integer terms) {
        return insert(sheetId, name, grade, terms, null);
    }

    /** Adds a person to the sheet with a contact (null: none). */
    public Person insert(String sheetId, String name, String grade, Integer terms, String contact) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, terms, contact, list_position) VALUES (?, ?, ?, ?, ?,"
                            + " (SELECT COALESCE(MAX(p.list_position), 0) + 1 FROM person p WHERE p.sheet_id = ?))",
                    new String[] {"id"});
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            ps.setObject(4, terms, java.sql.Types.INTEGER);
            ps.setString(5, contact);
            ps.setString(6, sheetId);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) VALUES (?, NULL, ?)", id, grade);
        return find(sheetId, id);
    }

    /**
     * Swaps the person with the one above (up) or below them in the list; gives back their new position counting
     * from 1, or -1 (nothing changed) when they are already at the top (up) or bottom (down).
     */
    public int move(String sheetId, long id, boolean up) {
        List<long[]> rows = jdbc.query("SELECT id, list_position FROM person WHERE sheet_id = ? ORDER BY list_position, id FOR UPDATE",
                (rs, i) -> new long[] {rs.getLong(1), rs.getLong(2)}, sheetId);
        int at = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0] == id) at = i;
        }
        int to = up ? at - 1 : at + 1;
        if (at < 0 || to < 0 || to >= rows.size()) return -1;
        // Renumber the whole list 1..n with the two swapped, so equal or gapped positions cannot leave them unmoved.
        java.util.Collections.swap(rows, at, to);
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[1] != i + 1) {
                jdbc.update("UPDATE person SET list_position = ? WHERE id = ?", i + 1, rows.get(i)[0]);
            }
        }
        return to + 1;
    }

    /**
     * Changes a person's name and bumps their version, only when they are still at {@code version};
     * false (nothing changed) when someone has saved them since.
     */
    public boolean update(long id, long version, String name) {
        return jdbc.update("UPDATE person SET name = ?, version = version + 1"
                + " WHERE id = ? AND version = ?", name, id, version) == 1;
    }

    /**
     * Whether another person on the sheet already has this contact; {@code exceptId} (when given) is the
     * person being edited, who does not count.
     */
    public boolean contactInUse(String sheetId, String contact, Long exceptId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, sheetId, contact, exceptId == null ? -1L : exceptId);
        return count != null && count > 0;
    }

    /** Sets the person's contact (null: none). */
    public void setContact(long id, String contact) {
        jdbc.update("UPDATE person SET contact = ? WHERE id = ?", contact, id);
    }

    /** Sets the person's tags (null: none), noting each as used on their sheet. */
    public void setTags(String sheetId, long id, String tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE id = ?", tags, id);
        noteTags(sheetId, tags);
    }

    /** Notes each of the tags (comma separated; null for none) as used on the sheet. */
    private void noteTags(String sheetId, String tags) {
        if (tags == null) return;
        for (String t : tags.split(",")) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, t);
        }
    }

    /** Records the person's own terms in days (null: none of their own) from a from-date, replacing one already recorded from that date. */
    public void setTerms(long id, Integer terms, java.time.LocalDate from) {
        jdbc.update("DELETE FROM person_terms WHERE person_id = ? AND from_date = ?", id, java.sql.Date.valueOf(from));
        jdbc.update("INSERT INTO person_terms (person_id, from_date, days) VALUES (?, ?, ?)",
                id, java.sql.Date.valueOf(from), terms);
    }

    /** Sets the person's own terms in days (null: none) from the beginning of time, before any dated ones. */
    public void setTerms(long id, Integer terms) {
        jdbc.update("UPDATE person SET terms = ? WHERE id = ?", terms, id);
    }

    /** Records the person's grade from a from-date, replacing one already recorded from that date. */
    public void setGrade(long id, String grade, java.time.LocalDate from) {
        jdbc.update("DELETE FROM person_grade WHERE person_id = ? AND from_date = ?", id, java.sql.Date.valueOf(from));
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) VALUES (?, ?, ?)",
                id, java.sql.Date.valueOf(from), grade);
    }

    /** Rewrites every grade record of the person on one grade to another, whatever its from-date (a retroactive grade merge). */
    public void regrade(long id, String from, String into) {
        jdbc.update("UPDATE person_grade SET grade = ? WHERE person_id = ? AND grade = ?", into, id, from);
        jdbc.update("UPDATE person SET grade = ? WHERE id = ? AND grade = ?", into, id, from);
    }

    /** Locks the person's row until the transaction ends, so two statements for them run one after the other. */
    public void lock(long id) {
        jdbc.queryForList("SELECT id FROM person WHERE id = ? FOR UPDATE", id);
    }

    /** Records a statement taken on the sheet's today: one more in the count, its due-total in cents (null when n/a) and its date. */
    public void recordStatement(long id, Long totalCents, java.time.LocalDate date) {
        recordStatement(id, totalCents, date, date);
    }

    /**
     * Records a statement: one more in the count, its due-total in cents (null when n/a) and its date, taken on the
     * sheet's today {@code takenOn} (later than its date when taken as of an earlier date).
     */
    public void recordStatement(long id, Long totalCents, java.time.LocalDate date, java.time.LocalDate takenOn) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total_cents = ?,"
                + " statement_date = ? WHERE id = ?", totalCents, java.sql.Date.valueOf(date), id);
        jdbc.update("INSERT INTO person_statement (person_id, total_cents, statement_date, taken_on) VALUES (?, ?, ?, ?)",
                id, totalCents, java.sql.Date.valueOf(date), java.sql.Date.valueOf(takenOn));
    }

    /**
     * Cancels the person's last statement: one fewer in the count, and the statement before it (its due-total
     * and date) shown again, or none when it was the only one kept.
     */
    public void cancelStatement(long id) {
        List<Long> last = jdbc.queryForList(
                "SELECT id FROM person_statement WHERE person_id = ? ORDER BY brought, id DESC LIMIT 1", Long.class, id);
        if (!last.isEmpty()) jdbc.update("DELETE FROM person_statement WHERE id = ?", last.get(0));
        List<java.util.Map<String, Object>> before = jdbc.queryForList(
                "SELECT total_cents, statement_date FROM person_statement WHERE person_id = ? ORDER BY brought, id DESC LIMIT 1", id);
        Object total = before.isEmpty() ? null : before.get(0).get("total_cents");
        Object date = before.isEmpty() ? null : before.get(0).get("statement_date");
        jdbc.update("UPDATE person SET statement_count = GREATEST(statement_count - 1, 0), stated_total_cents = ?,"
                + " statement_date = ? WHERE id = ?", total, date, id);
    }

    /** Retires the person from this date. */
    public void retire(long id, java.time.LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE id = ?", java.sql.Date.valueOf(from), id);
    }

    /** Unretires the person: their retirement from {@code from} is kept as a past one ending {@code on}. */
    public void unretire(long id, java.time.LocalDate from, java.time.LocalDate on) {
        jdbc.update("INSERT INTO person_retirement (person_id, from_date, to_date) VALUES (?, ?, ?)", id,
                java.sql.Date.valueOf(from), java.sql.Date.valueOf(on));
        jdbc.update("UPDATE person SET retired_from = NULL WHERE id = ?", id);
    }

    /** Sets the person's flag, replacing any they had. */
    public void setFlag(long id, PersonFlag flag) {
        jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ?", flag.reason(),
                java.sql.Date.valueOf(flag.until()), id);
    }

    /** The person's flag, or null when they have none. */
    public PersonFlag flag(long id) {
        List<PersonFlag> found = jdbc.query("SELECT flag_reason, flag_until FROM person WHERE id = ? AND flag_reason IS NOT NULL",
                (rs, i) -> new PersonFlag(rs.getString("flag_reason"), rs.getDate("flag_until").toLocalDate()), id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the person's approver (null = none). */
    public void setApprover(long id, String user) {
        jdbc.update("UPDATE person SET approver = ? WHERE id = ?", user, id);
    }

    /** The person's approver, or null when they have none. */
    public String approver(long id) {
        List<String> found = jdbc.query("SELECT approver FROM person WHERE id = ? AND approver IS NOT NULL",
                (rs, i) -> rs.getString("approver"), id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The sheet's approvers, by person id (only people who have one). */
    public java.util.Map<Long, String> approvers(String sheetId) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT id, approver FROM person WHERE sheet_id = ? AND approver IS NOT NULL",
                rs -> { out.put(rs.getLong("id"), rs.getString("approver")); }, sheetId);
        return out;
    }

    /** The reasons of the sheet's flags in force on the sheet's today, by person id. */
    public java.util.Map<Long, String> flagsInForce(String sheetId) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT p.id, p.flag_reason FROM person p JOIN sheet s ON s.id = p.sheet_id"
                + " WHERE p.sheet_id = ? AND p.flag_reason IS NOT NULL AND COALESCE(CAST(? AS DATE), s.today) <= p.flag_until",
                rs -> { out.put(rs.getLong("id"), rs.getString("flag_reason")); }, sheetId, previewDate());
        return out;
    }

    /** Adds a hold to the person. */
    public void addHold(long id, Hold hold) {
        jdbc.update("INSERT INTO person_hold (person_id, from_date, to_date) VALUES (?, ?, ?)", id,
                java.sql.Date.valueOf(hold.from()), hold.to() == null ? null : java.sql.Date.valueOf(hold.to()));
    }

    /** Names the patron for the person; false (nothing changed) when already one of their patrons. */
    public boolean addPatron(long personId, long patronId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_patron WHERE person_id = ? AND patron_id = ?",
                Integer.class, personId, patronId);
        if (count != null && count > 0) return false;
        jdbc.update("INSERT INTO person_patron (person_id, patron_id) VALUES (?, ?)", personId, patronId);
        return true;
    }

    /**
     * Merges a person into another (their claims already moved): the merged name and aliases become the other's
     * aliases; the merged person's patrons are added to the other's (not the other themselves, no repeats), and
     * anyone naming the merged person as patron names the other instead (no repeats); their pool memberships move
     * to the other (shares added when the other is already a member), as do their closed-period figures; their
     * statements, holds, watchers, grades and contact are dropped, and they leave the sheet.
     */
    public void merge(Person from, Person into) {
        long f = from.id();
        long t = into.id();
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE person_id = ?", t, f);
        List<Long> namers = jdbc.queryForList(
                "SELECT person_id FROM person_patron WHERE patron_id = ? ORDER BY person_id", Long.class, f);
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", f, f);
        for (Long patron : from.patronIds()) {
            if (patron != t && patron != f) addPatron(t, patron);
        }
        for (Long namer : namers) {
            if (namer != t && namer != f) addPatron(namer, t);
        }
        for (java.util.Map<String, Object> m : jdbc.queryForList(
                "SELECT id, pool_id, share_cents FROM pool_member WHERE person_id = ? ORDER BY id", f)) {
            long pool = ((Number) m.get("pool_id")).longValue();
            int share = ((Number) m.get("share_cents")).intValue();
            if (jdbc.update("UPDATE pool_member SET share_cents = share_cents + ? WHERE pool_id = ? AND person_id = ?",
                    share, pool, t) == 1) {
                jdbc.update("DELETE FROM pool_member WHERE id = ?", m.get("id"));
            } else {
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE id = ?", t, m.get("id"));
            }
        }
        // crews: the other takes over their lead and memberships (never a member of a crew they lead, nor twice)
        jdbc.update("UPDATE crew SET lead_id = ? WHERE lead_id = ?", t, f);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND (crew_id IN (SELECT id FROM crew WHERE lead_id = ?)"
                + " OR crew_id IN (SELECT crew_id FROM crew_member WHERE person_id = ?))", f, t, t);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE person_id = ?", t, f);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND crew_id IN (SELECT id FROM crew WHERE lead_id = ?)", t, t);
        for (java.util.Map<String, Object> m : jdbc.queryForList(
                "SELECT period_id, total_cents, carried_cents FROM period_person_total WHERE person_id = ?", f)) {
            Object period = m.get("period_id");
            Object total = m.get("total_cents");
            Object carried = m.get("carried_cents");
            if (jdbc.update("UPDATE period_person_total SET total_cents = total_cents + ?, carried_cents = carried_cents + ?"
                    + " WHERE period_id = ? AND person_id = ?", total, carried, period, t) != 1) {
                jdbc.update("INSERT INTO period_person_total (period_id, person_id, total_cents, carried_cents)"
                        + " VALUES (?, ?, ?, ?)", period, t, total, carried);
            }
        }
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", f);
        jdbc.update("UPDATE opening SET person_id = ? WHERE person_id = ?", t, f);
        combineStatements(f, t);
        jdbc.update("DELETE FROM person_hold WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_retirement WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_snapshot WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_watch WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_grade WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_terms WHERE person_id = ?", f);
        jdbc.update("UPDATE plan SET person_id = ? WHERE person_id = ?", t, f);
        jdbc.update("DELETE FROM person WHERE id = ?", f);
        jdbc.update("INSERT INTO person_alias (person_id, sheet_id, alias) VALUES (?, ?, ?)", t, from.sheetId(), from.name());
        jdbc.update("UPDATE person SET version = version + 1 WHERE id = ?", t);
    }

    /**
     * Combines the statements of a person leaving into the person receiving them: the receiving person's count
     * becomes their own plus the other's; their last statement stays theirs, or, having none, becomes the other's.
     * The other's statements (their history) are brought over to show among the receiving person's, by date; brought
     * to a person with statements of their own, they never become the last one.
     */
    private void combineStatements(long f, long t) {
        java.util.Map<String, Object> other = jdbc.queryForMap(
                "SELECT statement_count, stated_total_cents, statement_date FROM person WHERE id = ?", f);
        int count = ((Number) other.get("statement_count")).intValue();
        Integer own = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ?", Integer.class, t);
        if (own == null || own == 0) {
            jdbc.update("UPDATE person_statement SET person_id = ? WHERE person_id = ?", t, f);
            jdbc.update("UPDATE person SET statement_count = statement_count + ?, stated_total_cents = ?,"
                    + " statement_date = ? WHERE id = ?", count, other.get("stated_total_cents"),
                    other.get("statement_date"), t);
        } else {
            jdbc.update("UPDATE person_statement SET person_id = ?, brought = TRUE WHERE person_id = ?", t, f);
            jdbc.update("UPDATE person SET statement_count = statement_count + ? WHERE id = ?", count, t);
        }
    }

    /**
     * Moves the person to another sheet (their claims moved separately): their grades, terms, contact, aliases and plans
     * go with them; their patron links (both ways), pool memberships, crew memberships (and the crews they lead), closed-period figures, holds and watches are
     * dropped, while their statements go with them; they keep the sheet they came from.
     */
    /** The sheet-today on which the person arrived on their sheet by transfer; null when they did not arrive so. */
    public java.time.LocalDate arrivedOn(long id) {
        List<java.time.LocalDate> on = jdbc.query("SELECT arrived_on FROM person WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), id);
        return on.isEmpty() ? null : on.get(0);
    }

    public void transfer(Person person, String toSheetId) {
        long id = person.id();
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", id, id);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ?", id);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ?", id);
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE lead_id = ?", id);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", id);
        jdbc.update("DELETE FROM person_hold WHERE person_id = ?", id);
        jdbc.update("DELETE FROM opening WHERE person_id = ?", id);
        jdbc.update("DELETE FROM person_watch WHERE person_id = ?", id);
        jdbc.update("UPDATE person_alias SET sheet_id = ? WHERE person_id = ?", toSheetId, id);
        jdbc.update("UPDATE plan SET sheet_id = ? WHERE person_id = ?", toSheetId, id);
        Long end = jdbc.queryForObject("SELECT COALESCE(MAX(list_position), 0) + 1 FROM person WHERE sheet_id = ?",
                Long.class, toSheetId);
        jdbc.update("UPDATE person SET origin_sheet_id = sheet_id, sheet_id = ?,"
                + " arrived_on = (SELECT today FROM sheet WHERE id = ?),"
                + " version = version + 1, list_position = ? WHERE id = ?", toSheetId, toSheetId, end, id);
        noteTags(toSheetId, person.tags());
    }

    /**
     * Merges a person arriving from another sheet into a person on that sheet (the arriving person's claims already
     * moved to them): the arriving name and aliases become the other's aliases on that sheet, as a merge does (only
     * one exactly the other's name or one of their aliases is not repeated); everything else the arriving
     * person had (patron links, pool memberships, closed-period figures, holds, retirements, watches,
     * grades, contact and plans) is dropped, their statements combine into the other's, and they leave their sheet.
     */
    public void mergeArriving(Person from, Person into) {
        long f = from.id();
        long t = into.id();
        String to = into.sheetId();
        java.util.Set<String> taken = new java.util.HashSet<>();
        taken.add(into.name().trim());
        for (String a : into.aliases()) taken.add(a.trim());
        List<String> arriving = new java.util.ArrayList<>(from.aliases());
        arriving.add(from.name());
        jdbc.update("DELETE FROM person_alias WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", f, f);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ?", f);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", f);
        jdbc.update("DELETE FROM opening WHERE person_id = ?", f);
        combineStatements(f, t);
        jdbc.update("DELETE FROM person_hold WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_retirement WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_snapshot WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_watch WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_grade WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_terms WHERE person_id = ?", f);
        jdbc.update("DELETE FROM plan_claim WHERE plan_id IN (SELECT id FROM plan WHERE person_id = ?)", f);
        jdbc.update("DELETE FROM plan WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person WHERE id = ?", f);
        for (String alias : arriving) {
            String trimmed = alias.trim();
            if (taken.add(trimmed)) {
                jdbc.update("INSERT INTO person_alias (person_id, sheet_id, alias) VALUES (?, ?, ?)", t, to, trimmed);
            }
        }
        jdbc.update("UPDATE person SET version = version + 1 WHERE id = ?", t);
    }

    /** The screen's preview date of the read being answered, for SQL; null when none. */
    private static java.sql.Date previewDate() {
        java.time.LocalDate preview = net.officefloor.hq.app.history.PreviewView.current();
        return preview == null ? null : java.sql.Date.valueOf(preview);
    }
}
