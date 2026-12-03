package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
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

    /** The columns of a person, with the grade and the own terms in force on the sheet's today. */
    private static final String COLUMNS = "SELECT p.id, p.name, (SELECT g.grade FROM person_grade g WHERE g.person_id = p.id"
            + " AND (g.from_date IS NULL OR g.from_date <= s.today) ORDER BY g.from_date DESC NULLS LAST"
            + " FETCH FIRST 1 ROW ONLY) AS grade, p.version, p.statement_count, p.stated_total, p.statement_date,"
            + " p.retired_from, CASE WHEN EXISTS (SELECT 1 FROM person_terms t WHERE t.person_id = p.id AND t.from_date <= s.today)"
            + " THEN (SELECT t.terms FROM person_terms t WHERE t.person_id = p.id AND t.from_date <= s.today"
            + " ORDER BY t.from_date DESC FETCH FIRST 1 ROW ONLY) ELSE p.terms END AS terms, p.contact, p.origin_sheet, p.tags,"
            + " CASE WHEN p.flag_until IS NOT NULL AND s.today <= p.flag_until THEN p.flag_reason END AS flag_shown, p.approver FROM person p JOIN sheet s ON s.id = p.sheet_id";

    private static final RowMapper<PersonResponse> ROW =
            (rs, n) -> new PersonResponse(rs.getLong("id"), rs.getString("name"), rs.getString("grade"),
                    rs.getLong("version"), rs.getInt("statement_count"), rs.getString("stated_total"),
                    rs.getDate("statement_date") == null ? null : rs.getDate("statement_date").toLocalDate().toString(),
                    rs.getDate("retired_from") == null ? null : rs.getDate("retired_from").toLocalDate().toString(),
                    false, List.of(), List.of(), rs.getObject("terms") == null ? null : rs.getInt("terms"), rs.getString("contact"), List.of(),
                    false, rs.getString("origin_sheet"), List.of(), rs.getString("tags"), List.of(), List.of(),
                    rs.getString("flag_shown"), rs.getString("approver"));

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's people in list order (by their positions; new people go to the end). */
    public List<PersonResponse> list(String sheetId) {
        return withGrades(sheetId, jdbc.query(COLUMNS + " WHERE p.sheet_id = ? ORDER BY p.list_position, p.id", ROW,
                sheetId));
    }

    /** The ids of the sheet's people in list order. */
    public List<Long> order(String sheetId) {
        return jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_position, id", Long.class,
                sheetId);
    }

    /** Swap the list positions of two people on the sheet. */
    public void swapPositions(String sheetId, long a, long b) {
        Long pa = jdbc.queryForObject("SELECT list_position FROM person WHERE sheet_id = ? AND id = ?", Long.class,
                sheetId, a);
        Long pb = jdbc.queryForObject("SELECT list_position FROM person WHERE sheet_id = ? AND id = ?", Long.class,
                sheetId, b);
        jdbc.update("UPDATE person SET list_position = ? WHERE sheet_id = ? AND id = ?", pb, sheetId, a);
        jdbc.update("UPDATE person SET list_position = ? WHERE sheet_id = ? AND id = ?", pa, sheetId, b);
    }

    /**
     * Whether another person on the sheet (other than {@code exceptId}, when given) has this name,
     * compared without regard to case and ignoring surrounding spaces.
     */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?)) AND id <> ?",
                Integer.class, sheetId, name, exceptId == null ? -1L : exceptId);
        return (n != null && n > 0) || aliasInUse(sheetId, name);
    }

    /**
     * The other sheets of the sheet's tree that exist: its ancestors (its parent, its parent's parent and so on)
     * and its descendants (its children, their children and so on), never the sheet itself.
     */
    public java.util.Set<String> treeSheets(String sheetId) {
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        seen.add(sheetId);
        String current = sheetId;
        while (true) {
            List<String> parent = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?",
                    String.class, current);
            if (parent.isEmpty() || !seen.add(parent.get(0))) {
                break;
            }
            current = parent.get(0);
        }
        java.util.Deque<String> pending = new java.util.ArrayDeque<>(List.of(sheetId));
        while (!pending.isEmpty()) {
            for (String child : jdbc.queryForList("SELECT child_id FROM sheet_parent WHERE parent_id = ?",
                    String.class, pending.pop())) {
                if (seen.add(child)) {
                    pending.add(child);
                }
            }
        }
        seen.remove(sheetId);
        java.util.Set<String> existing = new java.util.LinkedHashSet<>();
        for (String other : seen) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, other);
            if (n != null && n > 0) {
                existing.add(other);
            }
        }
        return existing;
    }

    /** Whether any other sheet of the sheet's tree uses this as a name or alias, compared as names are. */
    public boolean usedInTree(String sheetId, String name) {
        for (String other : treeSheets(sheetId)) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?))",
                    Integer.class, other, name);
            if ((n != null && n > 0) || aliasInUse(other, name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether this name is taken for the sheet: by another person on it (as {@link #nameInUse}) or as a name or
     * alias on any other sheet of its tree.
     */
    public boolean nameTaken(String sheetId, String name, Long exceptId) {
        return nameInUse(sheetId, name, exceptId) || usedInTree(sheetId, name);
    }

    /** The keys (as names are compared) of every name and alias on the other sheets of the sheet's tree. */
    private java.util.Set<String> treeKeys(String sheetId) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (String other : treeSheets(sheetId)) {
            keys.addAll(jdbc.queryForList("SELECT name_key FROM person WHERE sheet_id = ?", String.class, other));
            keys.addAll(jdbc.queryForList("SELECT alias_key FROM person_alias WHERE sheet_id = ?", String.class, other));
        }
        return keys;
    }

    /** Whether any person on the sheet has this alias, compared as names are. */
    public boolean aliasInUse(String sheetId, String alias) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(TRIM(?))",
                Integer.class, sheetId, alias);
        return n != null && n > 0;
    }

    /** Record a snapshot line for the person: the day being left and their due-total then ("n/a" when none). */
    public void addSnapshot(String sheetId, long personId, java.time.LocalDate day, String dueTotal) {
        jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, snapshot_day, due_total) VALUES (?, ?, ?, ?)", sheetId,
                personId, java.sql.Date.valueOf(day), dueTotal);
    }

    /** Give the person an alias (stored trimmed). */
    public void addAlias(String sheetId, long personId, String alias) {
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", sheetId, personId,
                alias.trim());
    }

    /**
     * The person on the sheet with this name or alias (ignoring case and surrounding spaces), when
     * there is one.
     */
    public Optional<PersonResponse> findByName(String sheetId, String name) {
        return withGrades(sheetId, jdbc.query(COLUMNS + " WHERE p.sheet_id = ? AND (p.name_key = LOWER(TRIM(?))"
                + " OR p.id IN (SELECT a.person_id FROM person_alias a WHERE a.sheet_id = p.sheet_id"
                + " AND a.alias_key = LOWER(TRIM(?))))", ROW, sheetId, name, name)).stream().findFirst();
    }

    /** Whether another person on the sheet (other than {@code exceptId}, when given) has this contact. */
    public boolean contactInUse(String sheetId, String contact, Long exceptId) {
        if (contact == null) {
            return false;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, sheetId, contact, exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    /** Set the person's tags (stored form "a,b"; null: none), and note them as used on the sheet. */
    public void setTags(String sheetId, long id, String tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE sheet_id = ? AND id = ?", tags, sheetId, id);
        for (String tag : net.officefloor.hq.app.claim.ClaimTags.split(tags)) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Set the person's contact (null: none). */
    public void setContact(String sheetId, long id, String contact) {
        jdbc.update("UPDATE person SET contact = ? WHERE sheet_id = ? AND id = ?", contact, sheetId, id);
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
        return add(sheetId, name, grade, null);
    }

    /** Add a person with their own terms (days; null: none). */
    public PersonResponse add(String sheetId, String name, String grade, Integer terms) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, terms) VALUES (?, ?, ?, ?)", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            if (terms == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, terms);
            }
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        setGrade(sheetId, id, grade, null);
        return find(sheetId, id).orElseThrow();
    }

    /** The person on the sheet with this id, as stored now, when there is one. */
    public Optional<PersonResponse> find(String sheetId, long id) {
        return withGrades(sheetId, jdbc.query(COLUMNS + " WHERE p.sheet_id = ? AND p.id = ?", ROW, sheetId, id))
                .stream().findFirst();
    }

    /** The people with their grades filled in (the one from the start first, then by from-date) and their holds. */
    private List<PersonResponse> withGrades(String sheetId, List<PersonResponse> found) {
        if (found.isEmpty()) {
            return found;
        }
        Map<Long, List<GradeFrom>> grades = new HashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ?"
                + " ORDER BY person_id, from_date NULLS FIRST", rs -> {
                    grades.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(new GradeFrom(
                            rs.getString("grade"),
                            rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString()));
                }, sheetId);
        Map<Long, List<HoldFrom>> holds = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY person_id, id",
                rs -> {
                    holds.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(new HoldFrom(
                            rs.getDate("from_date") == null ? null : rs.getDate("from_date").toLocalDate().toString(),
                            rs.getDate("to_date") == null ? null : rs.getDate("to_date").toLocalDate().toString()));
                }, sheetId);
        Map<Long, List<PastRetirement>> retirements = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY person_id, id",
                rs -> {
                    retirements.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(new PastRetirement(
                            rs.getDate("from_date").toLocalDate().toString(),
                            rs.getDate("to_date").toLocalDate().toString()));
                }, sheetId);
        Map<Long, List<String>> snapshots = new HashMap<>();
        jdbc.query("SELECT person_id, snapshot_day, due_total FROM person_snapshot WHERE sheet_id = ? ORDER BY person_id, id",
                rs -> {
                    snapshots.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("snapshot_day").toLocalDate() + " " + rs.getString("due_total"));
                }, sheetId);
        Map<Long, List<String>> statements = new HashMap<>();
        jdbc.query("SELECT person_id, statement_date, due_total FROM person_statement WHERE sheet_id = ?"
                + " ORDER BY person_id, id",
                rs -> {
                    String due = rs.getString("due_total");
                    statements.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add((rs.getDate("statement_date") == null ? "" : rs.getDate("statement_date").toLocalDate() + " ")
                                    + (due == null ? "n/a" : due));
                }, sheetId);
        Map<Long, List<String>> aliases = new HashMap<>();
        java.util.Set<String> treeKeys = treeKeys(sheetId);
        java.util.Set<Long> clashing = new java.util.HashSet<>();
        jdbc.query("SELECT person_id, alias, alias_key FROM person_alias WHERE sheet_id = ? ORDER BY person_id, alias_key, id",
                rs -> {
                    aliases.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(rs.getString("alias"));
                    if (treeKeys.contains(rs.getString("alias_key"))) {
                        clashing.add(rs.getLong("person_id"));
                    }
                }, sheetId);
        if (!treeKeys.isEmpty()) {
            jdbc.query("SELECT id, name_key FROM person WHERE sheet_id = ?", rs -> {
                if (treeKeys.contains(rs.getString("name_key"))) {
                    clashing.add(rs.getLong("id"));
                }
            }, sheetId);
        }
        return found.stream()
                .map(p -> p.with(grades.getOrDefault(p.id(), List.of()), holds.getOrDefault(p.id(), List.of()))
                        .withAliases(aliases.getOrDefault(p.id(), List.of())).withClashing(clashing.contains(p.id()))
                        .withRetirements(retirements.getOrDefault(p.id(), List.of()))
                        .withSnapshots(snapshots.getOrDefault(p.id(), List.of()))
                        .withStatements(statements.getOrDefault(p.id(), List.of())))
                .toList();
    }

    /**
     * Record the person's grade from a date (null: from the beginning of time), replacing one from that same date;
     * a grade recorded from a later date is kept and takes over from its own from-date.
     */
    /** Every grade record of the person on grade {@code from}, whatever its date, becomes grade {@code into}. */
    public void regrade(String sheetId, long id, String from, String into) {
        jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ? AND grade = ?",
                into, sheetId, id, from);
    }

    public void setGrade(String sheetId, long id, String grade, java.time.LocalDate from) {
        java.sql.Date fromDate = from == null ? null : java.sql.Date.valueOf(from);
        int updated = jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date IS NOT DISTINCT FROM CAST(? AS DATE)", grade, sheetId, id, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) VALUES (?, ?, ?, ?)",
                    sheetId, id, grade, fromDate);
        }
    }

    /**
     * Change a person's name and raise their version, only while the stored version is still
     * {@code version} (any version when null). False when the sheet has no such person or the version
     * has moved on; the caller tells the two apart with {@link #find}.
     */
    public boolean update(String sheetId, long id, String name, Long version) {
        int n = version == null
                ? jdbc.update("UPDATE person SET name = ?, version = version + 1 WHERE sheet_id = ? AND id = ?",
                        name, sheetId, id)
                : jdbc.update("UPDATE person SET name = ?, version = version + 1"
                        + " WHERE sheet_id = ? AND id = ? AND version = ?", name, sheetId, id, version);
        return n > 0;
    }

    /** Set the person's own terms (days; null: none). */
    public void setTerms(String sheetId, long id, Integer terms) {
        jdbc.update("UPDATE person SET terms = ? WHERE sheet_id = ? AND id = ?", terms, sheetId, id);
    }

    /**
     * Record the person's own terms (days; null: none) from a date, replacing those recorded from that same date;
     * terms recorded from other dates are kept.
     */
    public void setTermsFrom(String sheetId, long id, Integer terms, java.time.LocalDate from) {
        java.sql.Date fromDate = java.sql.Date.valueOf(from);
        int updated = jdbc.update("UPDATE person_terms SET terms = ? WHERE sheet_id = ? AND person_id = ? AND from_date = ?",
                terms, sheetId, id, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms) VALUES (?, ?, ?, ?)",
                    sheetId, id, fromDate, terms);
        }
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
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, due_total, statement_date) VALUES (?, ?, ?, ?)",
                sheetId, id, dueTotal, java.sql.Date.valueOf(date));
    }

    /**
     * Cancel the person's last statement: one statement fewer, and the person shows the statement before it
     * (its due-total and date), or none. False when no statement has been taken of the person.
     */
    public boolean cancelStatement(String sheetId, long id) {
        Integer count = jdbc.queryForList("SELECT statement_count FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, id).stream().findFirst().orElse(0);
        if (count == null || count <= 0) {
            return false;
        }
        jdbc.update("DELETE FROM person_statement WHERE id = (SELECT MAX(id) FROM person_statement"
                + " WHERE sheet_id = ? AND person_id = ?)", sheetId, id);
        List<Map<String, Object>> before = jdbc.queryForList("SELECT due_total, statement_date FROM person_statement"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY id DESC FETCH FIRST 1 ROW ONLY", sheetId, id);
        boolean shown = count > 1 && !before.isEmpty();
        jdbc.update("UPDATE person SET statement_count = statement_count - 1, stated_total = ?, statement_date = ?"
                + " WHERE sheet_id = ? AND id = ?", shown ? before.get(0).get("due_total") : null,
                shown ? before.get(0).get("statement_date") : null, sheetId, id);
        return true;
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

    /**
     * Unretire the person on this date: their retirement is kept as a past one, from its from-date to this date,
     * and they are no longer retired. False when the sheet has no such person or they are not retired.
     */
    public boolean unretire(String sheetId, long id, java.time.LocalDate on) {
        Optional<java.time.LocalDate> from = retiredFrom(sheetId, id);
        if (from.isEmpty()) {
            return false;
        }
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                sheetId, id, java.sql.Date.valueOf(from.get()), java.sql.Date.valueOf(on));
        return jdbc.update("UPDATE person SET retired_from = NULL WHERE sheet_id = ? AND id = ?", sheetId, id) > 0;
    }

    /** The person's past retirements (each a from-date and a to-date), in the order they ended. */
    public List<PastRetirement> pastRetirements(String sheetId, long id) {
        return jdbc.query("SELECT from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, n) -> new PastRetirement(rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString()), sheetId, id);
    }

    /** Add a hold on the person from a date to an optional to-date (null: without end). */
    public void addHold(String sheetId, long id, java.time.LocalDate from, java.time.LocalDate to) {
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)", sheetId,
                id, java.sql.Date.valueOf(from), to == null ? null : java.sql.Date.valueOf(to));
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

    /** Every patron named on the sheet, each person's in the order they were named. */
    public List<PatronResponse> patrons(String sheetId) {
        return jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY person_id, named, patron_id",
                (rs, n) -> new PatronResponse(rs.getLong("person_id"), rs.getLong("patron_id")), sheetId);
    }

    /** Whether the user watches the person. */
    public boolean watches(String sheetId, long personId, String user) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_watch WHERE sheet_id = ? AND person_id = ? AND watcher = ?",
                Integer.class, sheetId, personId, user);
        return n != null && n > 0;
    }

    /** Record that the user watches the person, after everyone already watching. */
    public void addWatch(String sheetId, long personId, String user) {
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, watcher) VALUES (?, ?, ?)", sheetId, personId, user);
    }

    /** Record that the user no longer watches the person. */
    public void removeWatch(String sheetId, long personId, String user) {
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND watcher = ?", sheetId, personId,
                user);
    }

    /** The users watching the person, in the order they started watching. */
    public List<String> watchers(String sheetId, long personId) {
        return jdbc.queryForList("SELECT watcher FROM person_watch WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                String.class, sheetId, personId);
    }

    /** Every watch on the sheet, in the order they were started. */
    public List<WatchResponse> watches(String sheetId) {
        return jdbc.query("SELECT person_id, watcher FROM person_watch WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new WatchResponse(rs.getLong("person_id"), rs.getString("watcher")), sheetId);
    }

    /**
     * Merge a person into another on the sheet. The merged person's claims move to the other, keeping their numbers
     * and dates, listed after the other's claims in the order they were added and losing any figure a statement bound;
     * their name and aliases become aliases of the other; their patrons are added to the other's (never the other
     * themselves, no repeats) and anyone naming them as patron names the other instead (no repeats); their pool
     * memberships move to the other (shares added where the other is already a member) and their fixed period figures
     * are added to the other's; their statements join the other's (see joinStatements). Their holds, watchers, grades and
     * contact are dropped, and they leave the sheet.
     */
    public void merge(String sheetId, long fromId, long intoId, String user) {
        // kept so the merge can be undone: who made it, on which sheet-today, and what it moved
        Map<String, Object> intoStatements = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date"
                + " FROM person WHERE sheet_id = ? AND id = ?", sheetId, intoId);
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement("INSERT INTO person_merge (sheet_id, from_id, into_id,"
                    + " by_user, made_on, into_statement_count, into_stated_total, into_statement_date)"
                    + " SELECT ?, ?, ?, ?, today, ?, ?, ? FROM sheet WHERE id = ?", new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setLong(2, fromId);
            ps.setLong(3, intoId);
            ps.setString(4, user);
            ps.setInt(5, intoStatements.get("statement_count") == null ? 0
                    : ((Number) intoStatements.get("statement_count")).intValue());
            ps.setObject(6, intoStatements.get("stated_total"));
            ps.setObject(7, intoStatements.get("statement_date"));
            ps.setString(8, sheetId);
            return ps;
        }, keys);
        long mergeId = keys.getKey().longValue();
        String park = "~merged:" + mergeId;
        jdbc.update("INSERT INTO sheet (id, created_by, today) SELECT ?, created_by, today FROM sheet WHERE id = ?",
                park, sheetId);
        jdbc.update("UPDATE person_merge SET park_sheet = ? WHERE id = ?", park, mergeId);
        jdbc.update("INSERT INTO person_merge_claim (merge_id, claim_id, listed) SELECT ?, id, listed FROM claim"
                + " WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, fromId);
        jdbc.update("INSERT INTO person_merge_alias (merge_id, alias_id) SELECT ?, id FROM person_alias"
                + " WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, fromId);
        jdbc.update("INSERT INTO person_merge_plan (merge_id, plan_id) SELECT ?, id FROM plan"
                + " WHERE sheet_id = ? AND person_id = ?", mergeId, sheetId, fromId);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, due_total, statement_date) SELECT ?, person_id,"
                + " due_total, statement_date FROM person_statement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                park, sheetId, fromId);
        // claims: in the order they were added, each listed as the other's newest
        for (Long claimId : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed, id",
                Long.class, sheetId, fromId)) {
            jdbc.update("UPDATE claim SET person_id = ?,"
                    + " listed = NEXT VALUE FOR claim_listed_seq WHERE sheet_id = ? AND id = ?", intoId, sheetId, claimId);
        }
        // the shares the merged person held become the other's, unless the other owns the claim or holds one of it;
        // a share the other held of a claim now theirs is dropped
        jdbc.update("DELETE FROM claim_share s WHERE s.sheet_id = ? AND s.person_id = ? AND (EXISTS (SELECT 1 FROM claim c"
                + " WHERE c.id = s.claim_id AND c.person_id = ?) OR EXISTS (SELECT 1 FROM claim_share o"
                + " WHERE o.claim_id = s.claim_id AND o.person_id = ?))", sheetId, fromId, intoId, intoId);
        jdbc.update("UPDATE claim_share SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM claim_share s WHERE s.sheet_id = ? AND s.person_id = ? AND EXISTS (SELECT 1 FROM claim c"
                + " WHERE c.id = s.claim_id AND c.person_id = ?)", sheetId, intoId, intoId);
        // name and aliases
        String name = name(sheetId, fromId).orElseThrow();
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        addAlias(sheetId, intoId, name);
        jdbc.update("UPDATE person_merge SET name_alias_id = (SELECT MAX(id) FROM person_alias WHERE sheet_id = ?"
                + " AND person_id = ?) WHERE id = ?", sheetId, intoId, mergeId);
        // the merged person's patrons become the other's
        for (Long patronId : jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ? ORDER BY named, patron_id",
                Long.class, sheetId, fromId)) {
            if (patronId != intoId && !hasPatron(sheetId, intoId, patronId)) {
                addPatron(sheetId, intoId, patronId);
            }
        }
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        // anyone naming the merged person names the other instead
        for (Long personId : jdbc.queryForList("SELECT person_id FROM person_patron WHERE sheet_id = ? AND patron_id = ?",
                Long.class, sheetId, fromId)) {
            if (personId != intoId && !hasPatron(sheetId, personId, intoId)) {
                // the other takes the merged person's place in the order the patrons were named
                jdbc.update("UPDATE person_patron SET patron_id = ? WHERE sheet_id = ? AND person_id = ? AND patron_id = ?",
                        intoId, sheetId, personId, fromId);
            }
        }
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND patron_id = ?", sheetId, fromId);
        // pool memberships
        for (Map<String, Object> m : jdbc.queryForList("SELECT id, pool_id, share FROM pool_member WHERE sheet_id = ? AND person_id = ?",
                sheetId, fromId)) {
            int added = jdbc.update("UPDATE pool_member SET share = share + ? WHERE sheet_id = ? AND pool_id = ? AND person_id = ?",
                    m.get("share"), sheetId, m.get("pool_id"), intoId);
            if (added > 0) {
                jdbc.update("DELETE FROM pool_member WHERE id = ?", m.get("id"));
            } else {
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE id = ?", intoId, m.get("id"));
            }
        }
        // crews: the other leads the crews the merged person led, and takes their crew memberships
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND (crew_id IN (SELECT id FROM crew"
                + " WHERE lead_id = ?) OR crew_id IN (SELECT crew_id FROM crew_member WHERE person_id = ?))",
                sheetId, fromId, intoId, intoId);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND crew_id IN (SELECT id FROM crew"
                + " WHERE lead_id = ?)", sheetId, intoId, intoId);
        // fixed period figures follow the claims
        for (Map<String, Object> t : jdbc.queryForList("SELECT period_id, total, carried FROM period_person_total WHERE person_id = ?", fromId)) {
            int added = jdbc.update("UPDATE period_person_total SET total = total + ? WHERE period_id = ? AND person_id = ?",
                    t.get("total"), t.get("period_id"), intoId);
            if (added > 0 && t.get("carried") != null) {
                jdbc.update("UPDATE period_person_total SET carried = COALESCE(carried, 0) + ? WHERE period_id = ? AND person_id = ?",
                        t.get("carried"), t.get("period_id"), intoId);
            }
            if (added == 0) {
                jdbc.update("INSERT INTO period_person_total (period_id, person_id, total, carried) VALUES (?, ?, ?, ?)",
                        t.get("period_id"), intoId, t.get("total"), t.get("carried"));
            }
        }
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", fromId);
        // opening balances are added to the other's
        for (Map<String, Object> o : jdbc.queryForList("SELECT period_id, amount FROM period_opening WHERE person_id = ?", fromId)) {
            int added = jdbc.update("UPDATE period_opening SET amount = amount + ? WHERE period_id = ? AND person_id = ?",
                    o.get("amount"), o.get("period_id"), intoId);
            if (added == 0) {
                jdbc.update("INSERT INTO period_opening (period_id, person_id, amount) VALUES (?, ?, ?)",
                        o.get("period_id"), intoId, o.get("amount"));
            }
        }
        jdbc.update("DELETE FROM period_opening WHERE person_id = ?", fromId);
        // statements join the other's
        joinStatements(sheetId, fromId, sheetId, intoId);
        // they leave the sheet: parked, with their holds, watchers, grades, terms and contact, so the merge can be undone
        for (String table : PARKED) {
            jdbc.update("UPDATE " + table + " SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", park, sheetId, fromId);
        }
        jdbc.update("UPDATE person SET sheet_id = ? WHERE sheet_id = ? AND id = ?", park, sheetId, fromId);
    }

    /** Whether a person on the sheet is named this (compared as names are compared). */
    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?))",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** The tables of a person's own rows that are parked with them when they are merged. */
    private static final List<String> PARKED = List.of("person_hold", "person_retirement", "person_snapshot",
            "person_watch", "person_grade", "person_terms");

    /** The last merge into a person on the sheet. */
    public record LastMerge(long id, long fromId, String byUser, java.time.LocalDate madeOn, boolean undone,
            String parkSheet, String fromName) {
    }

    /** The last merge into the person on the sheet, if there was one. */
    public java.util.Optional<LastMerge> lastMergeInto(String sheetId, long intoId) {
        return jdbc.query("SELECT m.id, m.from_id, m.by_user, m.made_on, m.undone, m.park_sheet, p.name FROM person_merge m"
                + " LEFT JOIN person p ON p.id = m.from_id AND p.sheet_id = m.park_sheet"
                + " WHERE m.sheet_id = ? AND m.into_id = ? ORDER BY m.id DESC LIMIT 1",
                (rs, n) -> new LastMerge(rs.getLong("id"), rs.getLong("from_id"), rs.getString("by_user"),
                        rs.getDate("made_on").toLocalDate(), rs.getBoolean("undone"), rs.getString("park_sheet"),
                        rs.getString("name")), sheetId, intoId).stream().findFirst();
    }

    /**
     * Undo a merge: the merged person is back on the sheet at the end of the list, with their own rows, the claims
     * that came from them (listed where they were) and their own aliases (their name leaves the other's aliases);
     * their plans are theirs again and the statements they brought leave the other's. Patron, pool, crew and period
     * changes stay.
     */
    public void undoMerge(String sheetId, long intoId, LastMerge m) {
        String park = m.parkSheet();
        long fromId = m.fromId();
        jdbc.update("UPDATE person SET sheet_id = ?, list_position = NEXT VALUE FOR person_position_seq"
                + " WHERE sheet_id = ? AND id = ?", sheetId, park, fromId);
        for (String table : PARKED) {
            jdbc.update("UPDATE " + table + " SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", sheetId, park, fromId);
        }
        jdbc.update("UPDATE claim c SET person_id = ?, listed = COALESCE((SELECT mc.listed FROM person_merge_claim mc"
                + " WHERE mc.merge_id = ? AND mc.claim_id = c.id), listed) WHERE c.sheet_id = ? AND c.person_id = ?"
                + " AND c.id IN (SELECT claim_id FROM person_merge_claim WHERE merge_id = ?)",
                fromId, m.id(), sheetId, intoId, m.id());
        // a share of a claim now theirs again is not theirs to hold
        jdbc.update("DELETE FROM claim_share s WHERE s.sheet_id = ? AND s.person_id = ? AND EXISTS (SELECT 1 FROM claim c"
                + " WHERE c.id = s.claim_id AND c.person_id = ?)", sheetId, fromId, fromId);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND id IN (SELECT alias_id FROM person_merge_alias WHERE merge_id = ?)", fromId, sheetId, intoId, m.id());
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " AND id = (SELECT name_alias_id FROM person_merge WHERE id = ?)", sheetId, intoId, m.id());
        jdbc.update("UPDATE plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND id IN (SELECT plan_id FROM person_merge_plan WHERE merge_id = ?)", fromId, sheetId, intoId, m.id());
        // the statements they brought leave the other's (theirs were kept first)
        List<Long> brought = jdbc.queryForList("SELECT id FROM person_statement WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", Long.class, park, fromId);
        List<Long> intoRows = jdbc.queryForList("SELECT id FROM person_statement WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id", Long.class, sheetId, intoId);
        for (int i = 0; i < brought.size() && i < intoRows.size(); i++) {
            jdbc.update("DELETE FROM person_statement WHERE id = ?", intoRows.get(i));
        }
        jdbc.update("UPDATE person_statement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", sheetId, park, fromId);
        Map<String, Object> was = jdbc.queryForMap("SELECT into_statement_count, into_stated_total, into_statement_date"
                + " FROM person_merge WHERE id = ?", m.id());
        int fromCount = jdbc.queryForObject("SELECT statement_count FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, fromId);
        int intoCount = jdbc.queryForObject("SELECT statement_count FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, intoId);
        int left = Math.max(intoCount - fromCount, 0);
        if (left == ((Number) was.get("into_statement_count")).intValue()) {
            jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                    left, was.get("into_stated_total"), was.get("into_statement_date"), sheetId, intoId);
        } else {
            jdbc.update("UPDATE person SET statement_count = ? WHERE sheet_id = ? AND id = ?", left, sheetId, intoId);
        }
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", m.id());
    }
    /**
     * Move a person to another sheet: they keep their grades (with their from-dates), terms, contact, tags, aliases and
     * statements. Their patron links (either way), pool memberships, holds, watchers and fixed period
     * figures stay behind and are dropped. Their claims are moved by the claim store.
     */
    public void transfer(String fromSheet, String toSheet, long id) {
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", fromSheet, id, id);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        // a crew outlives its lead leaving the sheet: it stays, lead-less
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE sheet_id = ? AND lead_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("UPDATE person_statement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", id);
        jdbc.update("DELETE FROM period_opening WHERE person_id = ?", id);
        jdbc.update("UPDATE person SET sheet_id = ?, origin_sheet = ?, arrived_on = (SELECT today FROM sheet WHERE id = ?),"
                + " list_position = NEXT VALUE FOR person_position_seq WHERE sheet_id = ? AND id = ?", toSheet, fromSheet, toSheet, fromSheet, id);
        jdbc.update("UPDATE person_grade SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("UPDATE person_terms SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("UPDATE person_alias SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("UPDATE person_retirement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);
        jdbc.update("UPDATE person_snapshot SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet, id);        // their tags go with them, noted as used on the other sheet
        for (String tags : jdbc.queryForList("SELECT tags FROM person WHERE id = ? AND tags IS NOT NULL", String.class, id)) {
            for (String tag : net.officefloor.hq.app.claim.ClaimTags.split(tags)) {
                jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", toSheet, tag);
            }
        }
    }

    /**
     * Move a person to another sheet by merging them into a person already there, as a merge does: their claims
     * (already moved to the other sheet by the claim store) are listed after the other's in the order they were
     * added; their name and aliases become aliases of the other. Their patron links, pool memberships, holds,
     * watchers, fixed period figures, grades and contact are dropped; their statements join the other's, and they leave their sheet.
     */
    public void transferInto(String fromSheet, String toSheet, long id, long intoId) {
        for (Long claimId : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed, id",
                Long.class, toSheet, id)) {
            jdbc.update("UPDATE claim SET person_id = ?,"
                    + " listed = NEXT VALUE FOR claim_listed_seq WHERE sheet_id = ? AND id = ?", intoId, toSheet, claimId);
        }
        String name = name(fromSheet, id).orElseThrow();
        jdbc.update("UPDATE person_alias SET sheet_id = ?, person_id = ? WHERE sheet_id = ? AND person_id = ?",
                toSheet, intoId, fromSheet, id);
        addAlias(toSheet, intoId, name);
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", fromSheet, id, id);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        // a crew outlives its lead leaving the sheet: it stays, lead-less
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE sheet_id = ? AND lead_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        joinStatements(fromSheet, id, toSheet, intoId);
        jdbc.update("DELETE FROM period_person_total WHERE person_id = ?", id);
        jdbc.update("DELETE FROM period_opening WHERE person_id = ?", id);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ?", fromSheet, id);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", fromSheet, id);
    }

    /**
     * A merged person's statements join the receiving person's: the receiving person's statement count becomes their
     * own plus the other's, and their last statement stays theirs (or, having none, becomes the other's). The other's
     * statements are kept before the receiving person's, so cancelling a statement cancels the receiving person's last.
     */
    private void joinStatements(String fromSheet, long fromId, String toSheet, long intoId) {
        Map<String, Object> from = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date FROM person"
                + " WHERE sheet_id = ? AND id = ?", fromSheet, fromId);
        Map<String, Object> into = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date FROM person"
                + " WHERE sheet_id = ? AND id = ?", toSheet, intoId);
        int fromCount = from.get("statement_count") == null ? 0 : ((Number) from.get("statement_count")).intValue();
        int intoCount = into.get("statement_count") == null ? 0 : ((Number) into.get("statement_count")).intValue();
        List<Map<String, Object>> rows = new java.util.ArrayList<>(jdbc.queryForList("SELECT due_total, statement_date"
                + " FROM person_statement WHERE sheet_id = ? AND person_id = ? ORDER BY id", fromSheet, fromId));
        rows.addAll(jdbc.queryForList("SELECT due_total, statement_date FROM person_statement"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", toSheet, intoId));
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ?", fromSheet, fromId);
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ?", toSheet, intoId);
        for (Map<String, Object> r : rows) {
            jdbc.update("INSERT INTO person_statement (sheet_id, person_id, due_total, statement_date) VALUES (?, ?, ?, ?)",
                    toSheet, intoId, r.get("due_total"), r.get("statement_date"));
        }
        Map<String, Object> shown = intoCount > 0 ? into : from;
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                intoCount + fromCount, shown.get("stated_total"), shown.get("statement_date"), toSheet, intoId);
    }

    /** The sheet's today on which the person arrived by transfer, if they did. */
    public java.util.Optional<java.time.LocalDate> arrivedOn(String sheetId, long id) {
        return jdbc.queryForList("SELECT arrived_on FROM person WHERE sheet_id = ? AND id = ? AND origin_sheet IS NOT NULL"
                + " AND arrived_on IS NOT NULL", java.sql.Date.class, sheetId, id).stream().findFirst().map(java.sql.Date::toLocalDate);
    }

    /** The sheet the person by this name (compared as names are compared) on this sheet was transferred from, if any. */
    public java.util.Optional<String> originOf(String sheetId, String name) {
        if (name == null || name.isBlank()) {
            return java.util.Optional.empty();
        }
        return jdbc.queryForList("SELECT origin_sheet FROM person WHERE sheet_id = ? AND name_key = LOWER(TRIM(?))"
                + " AND origin_sheet IS NOT NULL", String.class, sheetId, name)
                .stream().findFirst();
    }

    /** Flag the person with a reason until a date (inclusive), replacing any flag they had. */
    public void flag(String sheetId, long id, String reason, java.time.LocalDate until) {
        jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE sheet_id = ? AND id = ?", reason,
                java.sql.Date.valueOf(until), sheetId, id);
    }

    /** The reason of the person's flag while the sheet's today is on or before its until-date; empty otherwise. */
    public java.util.Optional<String> flagInForce(String sheetId, long id) {
        return jdbc.queryForList("SELECT p.flag_reason FROM person p JOIN sheet s ON s.id = p.sheet_id"
                + " WHERE p.sheet_id = ? AND p.id = ? AND p.flag_until IS NOT NULL AND s.today <= p.flag_until",
                String.class, sheetId, id).stream().findFirst();
    }

    /** Set the person's approver (null: none). */
    public void setApprover(String sheetId, long id, String approver) {
        jdbc.update("UPDATE person SET approver = ? WHERE sheet_id = ? AND id = ?", approver, sheetId, id);
    }

    /** The person's approver; empty when they have none. */
    public java.util.Optional<String> approverOf(String sheetId, long id) {
        return jdbc.queryForList("SELECT approver FROM person WHERE sheet_id = ? AND id = ? AND approver IS NOT NULL",
                String.class, sheetId, id).stream().findFirst();
    }
}
