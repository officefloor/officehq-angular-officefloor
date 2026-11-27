package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The store of sheets. A sheet that was never loaded is created empty on first load. */
@Repository
public class SheetStore {

    /** The statuses whose claims count toward claimed and the totals. */
    private static final Set<String> COUNTED = Set.of("OPEN", "PENDING", "SETTLED");

    /** The statuses of claims still open: they go overdue, bear the late charge and are taken out by a retirement. */
    private static final Set<String> UNSETTLED = Set.of("OPEN", "PENDING");

    /** Whether a statement's binding holds for a claim of this status: it holds for every claim a statement bound, PENDING included. */
    static boolean bound(String status, boolean stated) {
        return stated;
    }

    private final JdbcTemplate jdbc;

    /** The date standing in for the sheet's today in a view as of a date (see {@link #asOf}); null = the stored one. */
    private final LocalDate fixedToday;

    /** The store of the sheets as they stand, which this view (as of a date, or of the snapshots) was made from; null = this one. */
    private final SheetStore root;

    /** Whether this view is a preview (see {@link #preview}): other sheets are read as they stand, not as of a date. */
    private final boolean preview;

    @Autowired
    public SheetStore(JdbcTemplate jdbc) {
        this(jdbc, null, null);
    }

    private SheetStore(JdbcTemplate jdbc, LocalDate fixedToday, SheetStore root) {
        this(jdbc, fixedToday, root, false);
    }

    private SheetStore(JdbcTemplate jdbc, LocalDate fixedToday, SheetStore root, boolean preview) {
        this.jdbc = jdbc;
        this.fixedToday = fixedToday;
        this.root = root;
        this.preview = preview;
    }

    /**
     * A preview of the sheet: its records as they stand now, with {@code date} standing in for the sheet's today in
     * every figure (its tree's sheets likewise). Only for reading: nothing a change of today does happens.
     */
    public View preview(String id, LocalDate date) {
        return new View(new SheetStore(live().jdbc, date, live(), true), id);
    }

    /** A read-only view of a sheet: the store to read it from and the sheet's id in that store. */
    public record View(SheetStore store, String id) {
    }

    /**
     * The sheet as it stood at the end of {@code date}: every change made while the sheet's today was on or before
     * it, with {@code date} standing in for the sheet's today in every figure. On or after the sheet's today that is
     * the sheet as it stands; before it, the latest snapshot taken at the end of a today on or before the date
     * (none = the sheet then held nothing). Only for reading.
     */
    public View asOf(String id, LocalDate date) {
        if (!date.isBefore(today(id))) {
            return new View(new SheetStore(jdbc, date, live()), id);
        }
        String snap = snapshotOn(id, date);
        return new View(new SheetStore(past().jdbc, date, live()), snap == null ? id + "~0" : snap);
    }

    /** Make sure the sheet exists, creating it empty (today = the real date) when never loaded. */
    public synchronized void ensure(String id) {
        jdbc.update("INSERT INTO sheet (id, today) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, Date.valueOf(LocalDate.now()), id);
    }

    /** Whether the sheet is archived (false for a sheet never loaded). */
    public boolean archived(String id) {
        List<Boolean> r = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, id);
        return !r.isEmpty() && Boolean.TRUE.equals(r.get(0));
    }

    /** Archive the sheet. */
    public synchronized void archive(String id) {
        jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ?", id);
    }

    /** The sheet's today: the date every date decision and default date in the sheet uses. */
    public LocalDate today(String id) {
        if (fixedToday != null) {
            return fixedToday;
        }
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, id).toLocalDate();
    }

    /**
     * Change the sheet's today. Moving it keeps a snapshot of the sheet as it stands at the end of the old today,
     * so a statement can later be taken as of that date.
     */
    public synchronized void setToday(String id, LocalDate today) {
        LocalDate was = today(id);
        if (!today.equals(was)) {
            snapshot(id, was);
            jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ?", id); // a new today frees every lock
        }
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** Keep a snapshot line for a person: their due-total (null = n/a) on the day being left. */
    public synchronized void addPersonSnapshot(String id, long personId, LocalDate takenOn, String dueTotal) {
        jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, taken_on, due_total) VALUES (?, ?, ?, ?)", id,
                personId, Date.valueOf(takenOn), dueTotal == null ? null : new BigDecimal(dueTotal));
    }

    /** The schema holding the snapshots (see migration V48): it mirrors every table kept per sheet. */
    private static final String SNAPSHOT_SCHEMA = "ASOF";

    /** The columns of each table in the snapshot schema, in order (read once). */
    private volatile Map<String, List<String>> snapshotColumns;

    /** The store reading the snapshots: this store's queries run against the snapshot schema. */
    private SheetStore past;

    private Map<String, List<String>> snapshotColumns() {
        Map<String, List<String>> cols = snapshotColumns;
        if (cols == null) {
            Map<String, List<String>> m = new LinkedHashMap<>();
            jdbc.query("SELECT TABLE_NAME, COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = ? "
                    + "ORDER BY TABLE_NAME, ORDINAL_POSITION", rs -> {
                        m.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                    }, SNAPSHOT_SCHEMA);
            snapshotColumns = cols = m;
        }
        return cols;
    }

    /** Copy every row the sheet has into the snapshot schema, as the snapshot at the end of {@code takenOn}. */
    private void snapshot(String id, LocalDate takenOn) {
        jdbc.update("INSERT INTO sheet_snapshot (sheet_id, taken_on) VALUES (?, ?)", id, Date.valueOf(takenOn));
        long seq = jdbc.queryForObject("SELECT MAX(seq) FROM sheet_snapshot WHERE sheet_id = ?", Long.class, id);
        String snap = id + "~" + seq;
        snapshotColumns().forEach((table, cols) -> {
            String key = "SHEET".equals(table) ? "ID" : "SHEET_ID";
            String into = String.join(", ", cols.stream().map(c -> "\"" + c + "\"").toList());
            String from = String.join(", ", cols.stream()
                    .map(c -> c.equals(key) ? "CAST(? AS VARCHAR(400))" : "\"" + c + "\"").toList());
            jdbc.update("INSERT INTO " + SNAPSHOT_SCHEMA + ".\"" + table + "\" (" + into + ") SELECT " + from
                    + " FROM PUBLIC.\"" + table + "\" WHERE \"" + key + "\" = ?", snap, id);
        });
    }

    /**
     * The id (in the snapshot store) of the sheet as it stood at the end of {@code date}: the latest snapshot
     * taken at the end of a today on or before it; null when there is none (the sheet then held nothing).
     */
    private String snapshotOn(String id, LocalDate date) {
        List<Long> seq = jdbc.queryForList("SELECT seq FROM sheet_snapshot WHERE sheet_id = ? AND taken_on <= ? "
                + "ORDER BY seq DESC LIMIT 1", Long.class, id, Date.valueOf(date));
        return seq.isEmpty() ? null : id + "~" + seq.get(0);
    }

    /** The store reading the snapshot schema (with its own connections: snapshots are written before). */
    private synchronized SheetStore past() {
        if (past == null) {
            past = new SheetStore(new JdbcTemplate(SchemaDataSource.of(jdbc.getDataSource(), SNAPSHOT_SCHEMA)), null,
                    live());
        }
        return past;
    }

    /** The user whose open editor locks a claim; null when it is not locked (or there is no such claim). */
    public String claimLockedBy(String id, long claimId) {
        List<String> s = jdbc.queryForList("SELECT locked_by FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, claimId, id);
        return s.isEmpty() ? null : s.get(0);
    }

    /** Lock a claim for the user; false when another user holds its lock. */
    public synchronized boolean lockClaim(String id, long claimId, String user) {
        return jdbc.update("UPDATE claim SET locked_by = ? WHERE id = ? AND sheet_id = ? "
                + "AND (locked_by IS NULL OR locked_by = ?)", user, claimId, id, user) == 1;
    }

    /** Release the user's lock on a claim; a lock held by another user is kept. */
    public synchronized void unlockClaim(String id, long claimId, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE id = ? AND sheet_id = ? AND locked_by = ?",
                claimId, id, user);
    }

    /** The roles set on the sheet, by user name. A name with none is a clerk. */
    public List<RoleResponse> roles(String id) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), id);
    }

    /** The permission matrix entries set on the sheet: the roles (comma separated) by action. */
    public Map<String, String> permissions(String id) {
        Map<String, String> map = new java.util.HashMap<>();
        jdbc.query("SELECT action_name, roles FROM sheet_permission WHERE sheet_id = ?",
                rs -> {
                    map.put(rs.getString("action_name"), rs.getString("roles"));
                }, id);
        return map;
    }

    /** Set the roles that may take an action on the sheet; blank removes the entry (the standing rule). */
    public synchronized void setPermission(String id, String action, String roles) {
        jdbc.update("DELETE FROM sheet_permission WHERE sheet_id = ? AND action_name = ?", id, action);
        if (roles != null && !roles.isBlank()) {
            jdbc.update("INSERT INTO sheet_permission (sheet_id, action_name, roles) VALUES (?, ?, ?)", id, action,
                    roles);
        }
    }

    /**
     * The role a user name acts in on the sheet: steward while a delegation to it covers the sheet's today,
     * otherwise the role set (clerk unless another was set).
     */
    public String role(String id, String user) {
        String role = assignedRole(id, user);
        if (!"steward".equals(role) && delegator(id, user) != null) {
            return "steward";
        }
        return role;
    }

    /** The steward who delegated the steward role to the user for a range covering the sheet's today (the
     *  latest such delegation), or null when none does. */
    public String delegator(String id, String user) {
        if (user == null) {
            return null;
        }
        List<String> r = jdbc.queryForList("SELECT d.steward_name FROM sheet_delegation d JOIN sheet s ON s.id = d.sheet_id"
                + " WHERE d.sheet_id = ? AND d.user_name = ? AND d.from_date <= s.today AND d.to_date >= s.today"
                + " ORDER BY d.id DESC", String.class, id, user.trim());
        return r.isEmpty() ? null : r.get(0);
    }

    /** Record that the steward delegates the steward role to the user from the from-date to the to-date. */
    public synchronized void addDelegation(String id, String user, String steward, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, steward_name, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?)", id, user, steward, Date.valueOf(from), Date.valueOf(to));
    }

    /** The sheet's delegations of the steward role, in the order they were made. */
    public List<DelegationResponse> delegations(String id) {
        return jdbc.query("SELECT user_name, steward_name, from_date, to_date FROM sheet_delegation"
                + " WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new DelegationResponse(rs.getString("user_name"), rs.getString("steward_name"),
                        rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString()), id);
    }

    /** The role set for a user name on the sheet: clerk unless another was set (a delegation aside). */
    public String assignedRole(String id, String user) {
        if (user == null) {
            return "clerk";
        }
        List<String> r = jdbc.queryForList("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                String.class, id, user);
        return r.isEmpty() ? "clerk" : r.get(0);
    }

    /** Set a user name's role on the sheet, replacing any it had. */
    public synchronized void setRole(String id, String user, String role) {
        jdbc.update("DELETE FROM sheet_role WHERE sheet_id = ? AND user_name = ?", id, user);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role) VALUES (?, ?, ?)", id, user, role);
    }

    /** The sheet's dated settings: each key's values by from-date. */
    DatedSettings dated(String id) {
        DatedSettings d = new DatedSettings();
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting WHERE sheet_id = ?",
                rs -> {
                    d.put(rs.getString("setting_key"), rs.getDate("from_date").toLocalDate(),
                            rs.getString("setting_value"));
                }, id);
        return d;
    }

    /**
     * Record a dated setting's value (null = none) from a from-date, replacing any recorded for that from-date
     * and keeping the others.
     */
    public synchronized void setDated(String id, String key, LocalDate from, String value) {
        jdbc.update("DELETE FROM sheet_setting WHERE sheet_id = ? AND setting_key = ? AND from_date = ?",
                id, key, Date.valueOf(from));
        jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value) VALUES (?, ?, ?, ?)",
                id, key, Date.valueOf(from), value);
    }

    /** The settings versioned together as the sheet's policy: every change to one of them is a new version. */
    static final Set<String> POLICY_KEYS = Set.of("rounding", "floor", "cap", "terms", "late-pct", "clerk-limit");

    /** Record a new policy version (numbered after the last) for a change to a policy setting from a from-date. */
    public synchronized void addPolicyVersion(String id, String key, LocalDate from, String value) {
        jdbc.update("INSERT INTO policy_version (sheet_id, version, setting_key, from_date, setting_value) "
                + "SELECT ?, COALESCE(MAX(version), 0) + 1, ?, ?, ? FROM policy_version WHERE sheet_id = ?",
                id, key, from == null ? null : Date.valueOf(from), value, id);
    }

    /** A policy version as recorded: its number, from-date (null = always), setting key and value (null = cleared). */
    public record PolicyVersion(int version, LocalDate from, String key, String value) {
    }

    /** The sheet's policy versions, oldest first. */
    public List<PolicyVersion> policyVersions(String id) {
        return jdbc.query("SELECT version, from_date, setting_key, setting_value FROM policy_version "
                + "WHERE sheet_id = ? ORDER BY version", (rs, i) -> {
                    Date d = rs.getDate("from_date");
                    return new PolicyVersion(rs.getInt("version"), d == null ? null : d.toLocalDate(),
                            rs.getString("setting_key"), rs.getString("setting_value"));
                }, id);
    }

    /** The sheet's current policy version: how many have been made (0 = none). */
    public int policyVersion(String id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM policy_version WHERE sheet_id = ?", Integer.class, id);
        return n == null ? 0 : n;
    }

    /** The from-dates of the sheet's policy versions (null = no from-date: in force always). */
    private List<LocalDate> policyFroms(String id) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ?", (rs, i) -> {
            Date d = rs.getDate("from_date");
            return d == null ? null : d.toLocalDate();
        }, id);
    }

    /** The policy version in force on a date: how many versions have no from-date or one on or before it. */
    static int policyVersionOn(List<LocalDate> froms, LocalDate date) {
        return (int) froms.stream().filter(f -> f == null || !f.isAfter(date)).count();
    }

    /** The date a person's cap is taken on: the date of their latest claim that counts; null when none counts. */
    static LocalDate capDate(List<ClaimResponse> claims) {
        LocalDate latest = null;
        for (ClaimResponse c : claims) {
            LocalDate d = LocalDate.parse(c.date());
            if (c.counted() && (latest == null || d.isAfter(latest))) {
                latest = d;
            }
        }
        return latest;
    }

    /** A person's cap: the one in force on the date of their latest claim that counts (else on the sheet's today). */
    BigDecimal capFor(String id, List<ClaimResponse> claims) {
        LocalDate on = capDate(claims);
        return dated(id).amountOn("cap", on == null ? today(id) : on);
    }

    /** The sheet's clerk limit in force on its today; null when there is none. */
    public BigDecimal clerkLimit(String id) {
        return dated(id).amountOn("clerk-limit", today(id));
    }

    /**
     * The clerk limit in force for a claim: its person's grade's (the grade on the sheet's today) on the claim's
     * date when one is set, else the sheet's on the claim's date; null when there is none.
     */
    public BigDecimal claimClerkLimit(String id, long claimId) {
        LocalDate today = today(id);
        LocalDate date = claimDate(id, claimId);
        LocalDate on = date == null ? today : date;
        Long personId = claimPersonId(id, claimId);
        String grade = personId == null ? null : gradeOn(id, personId, today);
        DatedSettings d = dated(id);
        BigDecimal own = grade == null ? null : d.amountOn("clerk-limit-" + grade, on);
        return own != null ? own : d.amountOn("clerk-limit", on);
    }

    /** Each grade's own clerk limit in force on the sheet's today, two decimals (grades without are absent). */
    public Map<String, String> gradeClerkLimit(String id) {
        DatedSettings d = dated(id);
        LocalDate today = today(id);
        Map<String, String> out = new TreeMap<>();
        for (String g : gradeList(id)) {
            BigDecimal own = d.amountOn("clerk-limit-" + g, today);
            if (own != null) {
                out.put(g, own.toPlainString());
            }
        }
        return out;
    }

    /** The sheet's rounding mode in force on its today (half-up or half-even); null when there is none. */
    public String rounding(String id) {
        return dated(id).roundingTextOn(today(id));
    }

    /** The sheet's cap in force on its today: a person's due-total is at most it; null when there is none. */
    public BigDecimal cap(String id) {
        return dated(id).amountOn("cap", today(id));
    }

    /** The sheet's floor in force on its today: a claim's live due is at least the floor in force on its date. */
    public BigDecimal floor(String id) {
        return dated(id).floorOn(today(id));
    }

    /** The sheet's terms in force on its today: a claim's due-by is its date plus the terms in force on it. */
    public int terms(String id) {
        return dated(id).termsOn(today(id));
    }

    /** Each grade's own terms in force on the sheet's today (grades without their own terms are absent). */
    public Map<String, Integer> gradeTerms(String id) {
        DatedSettings d = dated(id);
        LocalDate today = today(id);
        Map<String, Integer> terms = new TreeMap<>();
        for (String g : gradeList(id)) {
            Integer own = d.gradeTermsOn(g, today);
            if (own != null) {
                terms.put(g, own);
            }
        }
        return terms;
    }

    /** Each grade's grace days in force on the sheet's today (grades without grace are absent). */
    public Map<String, Integer> gradeGrace(String id) {
        DatedSettings d = dated(id);
        LocalDate today = today(id);
        Map<String, Integer> grace = new TreeMap<>();
        for (String g : gradeList(id)) {
            Integer own = d.gradeGraceOn(g, today);
            if (own != null) {
                grace.put(g, own);
            }
        }
        return grace;
    }

    /** The terms in force for a grade on a date: its own, else the sheet's. */
    public int termsFor(String id, String grade, LocalDate date) {
        return dated(id).termsFor(grade, date);
    }

    /** The sheet's late percent in force on its today. */
    public BigDecimal latePct(String id) {
        return dated(id).latePctOn(today(id));
    }

    /** The sheet's policy date as set; null when blank (the policy date is then the sheet's today). */
    public LocalDate policyDateSet(String id) {
        List<Date> d = jdbc.queryForList("SELECT policy_date FROM sheet WHERE id = ?", Date.class, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** The sheet's policy date in force: the one set, else the sheet's today. */
    public LocalDate policyDate(String id) {
        return policyDate(id, today(id));
    }

    /** The sheet's policy date in force with {@code today} standing in for the sheet's today. */
    private LocalDate policyDate(String id, LocalDate today) {
        LocalDate set = policyDateSet(id);
        return set == null ? today : set;
    }

    /** Change the sheet's policy date (null = blank, the sheet's today). */
    public synchronized void setPolicyDate(String id, LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?", date == null ? null : Date.valueOf(date), id);
    }

    /** The sheet's grace days; null when off. */
    public Integer graceDays(String id) {
        List<Integer> d = jdbc.queryForList("SELECT grace_days FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** Change the sheet's grace days (null = off). */
    public synchronized void setGraceDays(String id, Integer days) {
        jdbc.update("UPDATE sheet SET grace_days = ? WHERE id = ?", days, id);
    }

    /** The sheet's escalation gap (whole days); null when off. */
    public Integer escalateAfter(String id) {
        List<Integer> d = jdbc.queryForList("SELECT escalate_after FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** The sheet's default grade (A, B or C): the grade a quick-added person, or an import line with a blank grade, gets. */
    public String defaultGrade(String id) {
        List<String> d = jdbc.queryForList("SELECT default_grade FROM sheet WHERE id = ?", String.class, id);
        // a retired default grade falls back to A
        return d.isEmpty() || d.get(0) == null || d.get(0).isBlank() || isGradeRetired(id, d.get(0)) ? "A" : d.get(0);
    }

    /** The grades every sheet starts with. */
    public static final List<String> BUILT_IN_GRADES = List.of("A", "B", "C");

    /**
     * The sheet's grades: the built-in A, B and C, then those added to it, in code order. Not dated: a view as of a
     * date, or a preview, shows the grades the sheet has now.
     */
    public List<String> gradeList(String id) {
        if (root != null) {
            int snap = id.lastIndexOf('~');
            // a snapshot's id is the sheet's id then ~seq
            return root.gradeList(snap < 0 || root.exists(id) ? id : id.substring(0, snap));
        }
        List<String> grades = new ArrayList<>(BUILT_IN_GRADES);
        grades.addAll(jdbc.queryForList("SELECT grade FROM sheet_grade WHERE sheet_id = ? ORDER BY grade",
                String.class, id));
        return grades;
    }

    /** Whether {@code grade} is one of the sheet's grades. */
    public boolean isGrade(String id, String grade) {
        return grade != null && gradeList(id).contains(grade);
    }

    /** Add a grade to the sheet; false (nothing changes) when it is already one of its grades. */
    public synchronized boolean addGrade(String id, String grade) {
        if (isGrade(id, grade)) {
            return false;
        }
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade) VALUES (?, ?)", id, grade);
        return true;
    }

    /** The sheet's retired grades, in grade order. */
    public List<String> retiredGrades(String id) {
        return jdbc.queryForList("SELECT grade FROM sheet_grade_retired WHERE sheet_id = ? ORDER BY grade",
                String.class, id);
    }

    /** Whether the grade is retired on the sheet. */
    public boolean isGradeRetired(String id, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, id, grade);
        return n != null && n > 0;
    }

    /** Retire a grade on the sheet; false (nothing changes) when it is already retired. */
    public synchronized boolean retireGrade(String id, String grade) {
        if (isGradeRetired(id, grade)) {
            return false;
        }
        jdbc.update("INSERT INTO sheet_grade_retired (sheet_id, grade) VALUES (?, ?)", id, grade);
        return true;
    }

    /** Refuse a retired grade chosen for a new person. */
    public void checkGradeForNewPerson(String id, String grade) throws InvalidSheetException {
        if (isGradeRetired(id, grade)) {
            throw new InvalidSheetException("The grade " + grade + " is retired.");
        }
    }

    /**
     * Refuse a retired grade chosen in an edit of a person: a save leaving the grade as in force on the sheet's
     * today, with no from-date, is not a choice of it.
     */
    public void checkGradeForEdit(String id, long personId, String grade, LocalDate from)
            throws InvalidSheetException {
        if (isGradeRetired(id, grade) && (from != null || !grade.equals(gradeOn(id, personId, today(id))))) {
            throw new InvalidSheetException("The grade " + grade + " is retired.");
        }
    }

    /** The sheet's default grade as set; '' when not set (A). */
    public String defaultGradeSetting(String id) {
        List<String> d = jdbc.queryForList("SELECT default_grade FROM sheet WHERE id = ?", String.class, id);
        return d.isEmpty() || d.get(0) == null ? "" : d.get(0);
    }

    /** Change the sheet's default grade (null or blank = A). */
    public synchronized void setDefaultGrade(String id, String grade) {
        jdbc.update("UPDATE sheet SET default_grade = ? WHERE id = ?", grade == null || grade.isBlank() ? null : grade, id);
    }

    /** The sheet's maximum of OPEN or PENDING claims per person; null when none. */
    public Integer maxOpen(String id) {
        List<Integer> d = jdbc.queryForList("SELECT max_open FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** Change the sheet's maximum of open claims per person (null = none). */
    public synchronized void setMaxOpen(String id, Integer max) {
        jdbc.update("UPDATE sheet SET max_open = ? WHERE id = ?", max, id);
    }

    /** How many OPEN or PENDING claims the person has on the sheet. */
    public int openClaimsOf(String id, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND status IN ('OPEN', 'PENDING')", Integer.class, id, personId);
        return n == null ? 0 : n;
    }

    /** The sheet's review SLA (whole days); null when none. */
    public Integer reviewSla(String id) {
        List<Integer> d = jdbc.queryForList("SELECT review_sla FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** The sheet's pending SLA (whole days); null when none. */
    public Integer pendingSla(String id) {
        List<Integer> d = jdbc.queryForList("SELECT pending_sla FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** Change the sheet's pending SLA (null = none). */
    public synchronized void setPendingSla(String id, Integer days) {
        jdbc.update("UPDATE sheet SET pending_sla = ? WHERE id = ?", days, id);
    }

    /** Change the sheet's review SLA (null = none). */
    public synchronized void setReviewSla(String id, Integer days) {
        jdbc.update("UPDATE sheet SET review_sla = ? WHERE id = ?", days, id);
    }

    /** The sheet's mid score threshold; null when blank. */
    public Integer scoreMid(String id) {
        List<Integer> d = jdbc.queryForList("SELECT score_mid FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** The sheet's high score threshold; null when blank. */
    public Integer scoreHigh(String id) {
        List<Integer> d = jdbc.queryForList("SELECT score_high FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /** Whether the sheet's score log switch is on. */
    public boolean scoreLog(String id) {
        List<Boolean> d = jdbc.queryForList("SELECT score_log FROM sheet WHERE id = ?", Boolean.class, id);
        return !d.isEmpty() && Boolean.TRUE.equals(d.get(0));
    }

    /** Turn the sheet's score log switch on or off. */
    public synchronized void setScoreLog(String id, boolean on) {
        jdbc.update("UPDATE sheet SET score_log = ? WHERE id = ?", on, id);
    }

    /** Change the sheet's mid score threshold (null = blank). */
    public synchronized void setScoreMid(String id, Integer value) {
        jdbc.update("UPDATE sheet SET score_mid = ? WHERE id = ?", value, id);
    }

    /** Change the sheet's high score threshold (null = blank). */
    public synchronized void setScoreHigh(String id, Integer value) {
        jdbc.update("UPDATE sheet SET score_high = ? WHERE id = ?", value, id);
    }

    /** Change the sheet's escalation gap (null = off). */
    public synchronized void setEscalateAfter(String id, Integer days) {
        jdbc.update("UPDATE sheet SET escalate_after = ? WHERE id = ?", days, id);
    }

    /** The sheet's entry date; null when off. */
    public LocalDate entryDate(String id) {
        List<Date> d = jdbc.queryForList("SELECT entry_date FROM sheet WHERE id = ?", Date.class, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** Change the sheet's entry date (null = off). */
    public synchronized void setEntryDate(String id, LocalDate date) {
        jdbc.update("UPDATE sheet SET entry_date = ? WHERE id = ?", date == null ? null : Date.valueOf(date), id);
    }

    /** The default date of a new claim: the entry date while set, else the sheet's today. */
    public LocalDate claimDefaultDate(String id) {
        LocalDate entry = entryDate(id);
        return entry == null ? today(id) : entry;
    }

    /** The sheet's period numbering from-date; null when off. */
    public LocalDate periodNumberingFrom(String id) {
        List<Date> d = jdbc.queryForList("SELECT period_numbering_from FROM sheet WHERE id = ?", Date.class, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** Change the sheet's period numbering from-date (null = off). */
    public synchronized void setPeriodNumberingFrom(String id, LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : Date.valueOf(date), id);
    }

    /**
     * How a claim's live figures round: a claim dated before the policy date rounds half up, one dated on or
     * after it half to even — unless a rounding mode is in force on that date, which then decides. A correction
     * rounds by the date of the claim it corrects (its own when that is not found).
     */
    static RoundingMode rounding(LocalDate date, String corrects, Map<String, LocalDate> numberDates,
            LocalDate policy, DatedSettings dated) {
        LocalDate by = date;
        if (corrects != null && numberDates.containsKey(corrects)) {
            by = numberDates.get(corrects);
        }
        RoundingMode set = dated.roundingOn(by);
        if (set != null) {
            return set;
        }
        return by.isBefore(policy) ? RoundingMode.HALF_UP : RoundingMode.HALF_EVEN;
    }

    /** Each numbered claim's date on the sheet, by its number. */
    private Map<String, LocalDate> numberDates(String id) {
        Map<String, LocalDate> dates = new java.util.HashMap<>();
        jdbc.query("SELECT number, claim_date FROM claim WHERE sheet_id = ? AND number IS NOT NULL",
                rs -> {
                    dates.put(rs.getString("number"), rs.getDate("claim_date").toLocalDate());
                }, id);
        return dates;
    }

    /** The store of the sheets as they stand. */
    private SheetStore live() {
        return root == null ? this : root;
    }

    /** How many levels of parent sheets a sheet's rates fall back to. */
    static final int PARENT_LEVELS = 3;

    /**
     * The sheet's rates, per grade by from-date, falling back to its parent's (then the parent's parent, up to
     * {@link #PARENT_LEVELS} levels up) for a grade with no rate in force on a date; then, for a sheet that was
     * cloned, to the sheet it was cloned from (its rates, then up its parents and its own source, and so on). In a
     * view as of a date the parent is the one the sheet had then, and each parent's (and source's) rates are read as
     * of that date too (a sheet whose today never moved, as it stands); otherwise as they stand now.
     */
    public RateTable rates(String id) {
        RateTable rates = rates(jdbc, "grade_rate", id);
        RateTable child = rates;
        String sheet = liveId(id);
        String parent = ratesParent(id);
        Set<String> sources = new HashSet<>();
        sources.add(sheet);
        while (true) {
            for (int level = 0; level < PARENT_LEVELS && parent != null; level++) {
                RateTable up = ratesOf(parent);
                child.fallBackTo(up);
                child = up;
                parent = parent(parent);
            }
            String source = clonedFrom(sheet);
            if (source == null || !sources.add(source)) {
                return rates;
            }
            RateTable up = ratesOf(source);
            child.fallBackTo(up);
            child = up;
            sheet = source;
            parent = parent(source);
        }
    }

    /** Another sheet's own rates, read as this store shows sheets (as of the same date in a view as of a date). */
    private RateTable ratesOf(String other) {
        SheetStore live = live();
        View view = fixedToday == null || !live.hasSnapshots(other) ? new View(live, other)
                : preview ? live.preview(other, fixedToday) : live.asOf(other, fixedToday);
        return rates(view.store().jdbc, "grade_rate", view.id());
    }

    /** The live sheet's id of a sheet id (a view read from a snapshot is {@code <sheet id>~<seq>}). */
    private String liveId(String id) {
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            return id.substring(0, id.lastIndexOf('~'));
        }
        return id;
    }

    /** The sheet the sheet was cloned from; null when it was not cloned. Not dated. */
    public String clonedFrom(String id) {
        List<String> p = jdbc.queryForList("SELECT cloned_from FROM PUBLIC.sheet WHERE id = ?", String.class,
                liveId(id));
        return p.isEmpty() ? null : p.get(0);
    }

    /**
     * The parent a sheet's rates fall back to: in a view read from a snapshot, the parent the sheet had when the
     * snapshot was taken (none when the sheet then held nothing); otherwise its parent as it stands.
     */
    private String ratesParent(String id) {
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            List<String> p = jdbc.queryForList("SELECT parent FROM sheet WHERE id = ?", String.class, id);
            return p.isEmpty() ? null : p.get(0);
        }
        return parent(id);
    }

    /** Whether the sheet's today has ever moved (so it has snapshots to be read as of a date). A parent that never
     *  had one is read as it stands: its rates are dated by their own from- and to-dates. */
    private boolean hasSnapshots(String id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sheet_snapshot WHERE sheet_id = ?", Integer.class, id) > 0;
    }

    /**
     * The parent sheet's id; null when none. Not dated: a view read from a snapshot ({@code <sheet id>~<seq>}) shows
     * the sheet's parent as it stands now.
     */
    public String parent(String id) {
        String live = id;
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            live = id.substring(0, id.lastIndexOf('~'));
        }
        List<String> p = jdbc.queryForList("SELECT parent FROM PUBLIC.sheet WHERE id = ?", String.class, live);
        return p.isEmpty() ? null : p.get(0);
    }

    /**
     * The ids of the sheet's children (the sheets naming it as their parent), sorted. Not dated: a view read from a
     * snapshot shows the sheet's children as they stand now.
     */
    public List<String> children(String id) {
        String live = id;
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            live = id.substring(0, id.lastIndexOf('~'));
        }
        return jdbc.queryForList("SELECT id FROM PUBLIC.sheet WHERE parent = ? ORDER BY id", String.class, live);
    }

    /** Another sheet as this store shows sheets: as of the same date in a view as of a date, else as it stands. */
    public View view(String id) {
        if (fixedToday == null) {
            return new View(live(), id);
        }
        return preview ? live().preview(id, fixedToday) : live().asOf(id, fixedToday);
    }

    /** Change the parent sheet (null = none). */
    public synchronized void setParent(String id, String parent) {
        jdbc.update("UPDATE sheet SET parent = ? WHERE id = ?", parent, id);
    }

    /** Whether the sheet exists (has been loaded). */
    public boolean exists(String id) {
        return !jdbc.queryForList("SELECT id FROM sheet WHERE id = ?", String.class, id).isEmpty();
    }

    /** One sheet's own rates, read from {@code table}. */
    private static RateTable rates(JdbcTemplate jdbc, String table, String id) {
        RateTable rates = new RateTable();
        // oldest version first, so each grade and from-date ends with its newest version
        jdbc.query("SELECT grade, rate, from_date, to_date, version, forward_seq FROM " + table
                + " WHERE sheet_id = ? ORDER BY version",
                rs -> {
                    Date from = rs.getDate("from_date");
                    Date to = rs.getDate("to_date");
                    rates.put(rs.getString("grade"), from == null ? null : from.toLocalDate(),
                            to == null ? null : to.toLocalDate(), rs.getBigDecimal("rate").setScale(2),
                            rs.getInt("version"), (Long) rs.getObject("forward_seq", Long.class));
                }, id);
        return rates;
    }

    /**
     * Set the rate for a grade and from-date (null = from the beginning of time), through a to-date (null = no
     * end). A rate already set for that from-date is kept as an older version; the new one is the next version
     * (the newest, which is the one in force).
     */
    public synchronized void setRate(String id, String grade, LocalDate from, LocalDate to, BigDecimal rate) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Integer last = jdbc.queryForObject("SELECT MAX(version) FROM grade_rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", Integer.class, id, grade, fromDate);
        int version = last == null ? 1 : last + 1;
        // a rate from the sheet's today or later is forward-only: it applies only to claims added after it
        Long forwardSeq = from != null && !from.isBefore(today(id))
                ? jdbc.queryForObject("SELECT NEXT VALUE FOR claim_rate_seq", Long.class)
                : null;
        jdbc.update("INSERT INTO grade_rate (sheet_id, grade, rate, from_date, to_date, version, forward_seq) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", id, grade, rate, fromDate, to == null ? null : Date.valueOf(to),
                version, forwardSeq);
    }

    /**
     * Withdraw a rate: remove the newest version for a grade and from-date (null = from the beginning of time), so
     * the version before it, when there is one, is in force again. Whether there was a rate to withdraw.
     */
    public synchronized boolean withdrawRate(String id, String grade, LocalDate from) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Integer last = jdbc.queryForObject("SELECT MAX(version) FROM grade_rate WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", Integer.class, id, grade, fromDate);
        if (last == null) {
            return false;
        }
        jdbc.update("DELETE FROM grade_rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ? "
                + "AND version = ?", id, grade, fromDate, last);
        return true;
    }

    /** Whether a REVIEW claim's review day plus the review SLA is before {@code today}. */
    static boolean reviewLate(String status, Date reviewDay, Integer sla, LocalDate today) {
        return "REVIEW".equals(status) && reviewDay != null && sla != null
                && reviewDay.toLocalDate().plusDays(sla).isBefore(today);
    }

    /** Whether a PENDING claim's pending day plus the pending SLA is before {@code today}. */
    static boolean pendingLate(String status, Date pendingDay, Integer sla, LocalDate today) {
        return "PENDING".equals(status) && pendingDay != null && sla != null
                && pendingDay.toLocalDate().plusDays(sla).isBefore(today);
    }

    /**
     * The sheet's people, in list order (by their positions; new people go to the end), each with their claims (newest first), and each
     * claim's due (its settled due when fixed at settling, else at the rate in force on its date) and
     * person's dueTotal (the sum of their counted claims' dues; null when their grade has no rate in force on
     * {@code today} and none of those claims keeps a settled due).
     */
    public List<PersonResponse> people(String id, RateTable rates, LocalDate today) {
        List<Period> periods = periods(id);
        DatedSettings dated = dated(id);
        LocalDate policy = policyDate(id, today);
        Map<String, LocalDate> numberDates = numberDates(id);
        Map<Long, NavigableMap<LocalDate, String>> grades = grades(id);
        Map<Long, List<ClaimLogLine>> logs = claimLogs(id);
        Map<Long, List<ClaimComment>> comments = claimComments(id);
        Map<Long, List<ClaimLine>> lines = claimLines(id);
        Map<Long, List<ClaimShare>> claimShares = claimShares(id);
        List<LocalDate> policyFroms = policyFroms(id);
        jdbc.query("SELECT id FROM person WHERE sheet_id = ?",
                rs -> {
                    grades.computeIfAbsent(rs.getLong("id"), k -> new TreeMap<>());
                }, id);
        Map<Long, List<HoldResponse>> holds = holds(id);
        // people whose retirement date the sheet's today has reached: their open claims leave the totals, as a hold's
        java.util.Set<Long> retiredNow = new java.util.HashSet<>();
        jdbc.query("SELECT id, retired_from FROM person WHERE sheet_id = ? AND retired_from IS NOT NULL",
                rs -> {
                    if (retiredBy(rs.getDate("retired_from").toLocalDate(), today)) {
                        retiredNow.add(rs.getLong("id"));
                    }
                }, id);
        Map<Long, List<String>> watchers = allWatchers(id);
        Integer reviewSla = reviewSla(id);
        Integer pendingSla = pendingSla(id);
        Map<Long, List<ClaimResponse>> claims = new LinkedHashMap<>();
        Map<Long, BigDecimal> sums = new LinkedHashMap<>();
        Map<Long, BigDecimal> dues = new LinkedHashMap<>();
        Map<Long, Boolean> keepsFigure = new LinkedHashMap<>();
        Map<Long, Integer> overdueCounts = new LinkedHashMap<>();
        Map<Long, BigDecimal> overdueSums = new LinkedHashMap<>();
        Map<Long, BigDecimal> recentSettled = new LinkedHashMap<>();
        Map<Long, BigDecimal[]> aged = new LinkedHashMap<>();
        Map<Long, BigDecimal> settledDues = new LinkedHashMap<>();
        Map<Long, BigDecimal> scoreDues = new LinkedHashMap<>(); // settled figures less corrections, for the score
        Map<Long, BigDecimal> openDues = new LinkedHashMap<>();
        LocalDate settledFrom = today.minusDays(89);
        jdbc.query("SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, "
                + "stated, stated_due, corrects, due_by, deferred_until, proofs, split_from, locked_by, late_entry, reminded_on, ref, tags, settle_batch, added_seq, review_day, waived, stated_charged, proofs_photo, held, review_assignee, pending_day FROM claim "
                + "WHERE sheet_id = ? ORDER BY list_key DESC, id DESC",
                rs -> {
                    long pid = rs.getLong("person_id");
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    String status = rs.getString("status");
                    BigDecimal frozen = rs.getBigDecimal("settled_due");
                    boolean stated = rs.getBoolean("stated");
                    boolean binds = bound(status, stated);
                    BigDecimal bound = rs.getBigDecimal("stated_due");
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    LocalDate dueBy = dueBy(rs.getDate("due_by"), date, dated.termsOn(date));
                    Date until = rs.getDate("deferred_until");
                    LocalDate deferredUntil = until == null ? null : until.toLocalDate();
                    // a deferral takes effect only once no statement binds the claim
                    boolean deferred = !binds && deferred(status, deferredUntil, today);
                    String grade = gradeOn(grades.get(pid), date); // the grade in force on the claim's date
                    LocalDate lateFrom = dueBy.plusDays(dated.graceFor(grade, date)); // due-by plus its grade's grace
                    boolean overdue = !deferred && UNSETTLED.contains(status) && lateFrom.isBefore(today);
                    RoundingMode mode = rounding(date, rs.getString("corrects"), numberDates, policy, dated);
                    RateTable claimRates = rates.forClaim(rs.getObject("added_seq", Long.class));
                    boolean waived = rs.getBoolean("waived");
                    // a figure a statement bound with its late charge no longer follows today
                    boolean boundCharged = binds && rs.getBoolean("stated_charged");
                    String due = withCharge(floored(figure(frozen, binds, bound, amount, grade, date, claimRates, mode),
                            frozen, amount, dated.floorOn(date)),
                            frozen == null && overdue && !waived && !boundCharged && amount.signum() >= 0, lateFrom,
                            today, dated, mode);
                    boolean claimHeld = rs.getBoolean("held");
                    // a hold (the person's or the claim's) no longer leaves the totals: it only takes the pools' cuts
                    boolean counted = !deferred && counts(status, binds, retiredNow.contains(pid));
                    boolean inClaimed = !deferred && counts(status, binds, retiredNow.contains(pid));
                    // settled claims dated within the 90 days up to and including today, at their frozen figure
                    if ("SETTLED".equals(status) && !date.isBefore(settledFrom) && !date.isAfter(today)) {
                        BigDecimal figure = frozen != null ? frozen : (due == null ? null : new BigDecimal(due));
                        if (figure != null) {
                            recentSettled.merge(pid, figure, BigDecimal::add);
                        }
                    }
                    claims.computeIfAbsent(pid, k -> new ArrayList<>()).add(new ClaimResponse(rs.getLong("id"),
                            amount.toPlainString(), date.toString(),
                            rs.getString("note"), due, status, rs.getString("number"),
                            rs.getString("opened_by"), stated, Period.of(periods, dueBy), dueBy.toString(), overdue,
                            rs.getString("corrects"), logs.getOrDefault(rs.getLong("id"), List.of()),
                            counted, deferred, deferredUntil == null ? null : deferredUntil.toString(),
                            rs.getInt("proofs"), rs.getString("split_from"), rs.getString("locked_by"),
                            rs.getBoolean("late_entry"),
                            rs.getDate("reminded_on") == null ? null : rs.getDate("reminded_on").toString(),
                            rs.getString("ref"), tagList(rs.getString("tags")),
                            comments.getOrDefault(rs.getLong("id"), List.of()),
                            (Integer) rs.getObject("settle_batch"),
                            lines.getOrDefault(rs.getLong("id"), List.of()),
                            reviewLate(status, rs.getDate("review_day"), reviewSla, today), waived,
                            proofKinds(rs.getInt("proofs"), rs.getInt("proofs_photo")), claimHeld,
                            String.join(", ", claimShares.getOrDefault(rs.getLong("id"), List.of()).stream()
                                    .map(h -> h.name() + " " + h.share().toPlainString()).toList()),
                            rs.getString("review_assignee"),
                            pendingLate(status, rs.getDate("pending_day"), pendingSla, today),
                            policyVersionOn(policyFroms, date)));
                    if (inClaimed && rs.getString("corrects") == null) { // a correction does not count toward claimed
                        sums.merge(pid, amount, BigDecimal::add);
                    }
                    if (counted) {
                        // each holder's part: the amount times their share / 100, times the rate of the holder's own
                        // grade in force on the claim's date / 100, rounded like the claim (0.00 when that grade has
                        // no rate); a settled claim keeps its parts as frozen: its settled due times the share / 100,
                        // rounded half to even. The claim's own person keeps the due less the parts.
                        boolean frozenParts = "SETTLED".equals(status) && due != null;
                        BigDecimal partsTotal = BigDecimal.ZERO;
                        for (ClaimShare h : claimShares.getOrDefault(rs.getLong("id"), List.of())) {
                            BigDecimal part;
                            if (frozenParts) {
                                part = new BigDecimal(due).multiply(h.share())
                                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_EVEN);
                                keepsFigure.put(h.personId(), true);
                            } else {
                                String holderGrade = gradeOn(grades.get(h.personId()), date);
                                String figured = Rates.due(amount.multiply(h.share()).divide(new BigDecimal("100")),
                                        holderGrade, date, claimRates, mode);
                                part = figured == null ? BigDecimal.ZERO.setScale(2) : new BigDecimal(figured);
                                if (figured != null) {
                                    keepsFigure.put(h.personId(), true);
                                }
                            }
                            partsTotal = partsTotal.add(part);
                            dues.merge(h.personId(), part, BigDecimal::add);
                            (UNSETTLED.contains(status) ? openDues : settledDues).merge(h.personId(), part,
                                    BigDecimal::add);
                        }
                        if (due != null) {
                            BigDecimal own = new BigDecimal(due).subtract(partsTotal);
                            dues.merge(pid, own, BigDecimal::add);
                            (UNSETTLED.contains(status) ? openDues : settledDues).merge(pid, own,
                                    BigDecimal::add);
                            if (!UNSETTLED.contains(status) && rs.getString("corrects") == null) {
                                scoreDues.merge(pid, new BigDecimal(due), BigDecimal::add); // a correction does not count toward the score
                            }
                        }
                        // a claim figured at a grade other than today's keeps its figure too, as does one
                        // figured at a rate that has since ended (dated on or before today)
                        if (frozen != null || (binds && bound != null) || (due != null
                                && (!java.util.Objects.equals(grade, gradeOn(grades.get(pid), today))
                                        || !date.isAfter(today)))) {
                            keepsFigure.put(pid, true);
                        }
                        if (UNSETTLED.contains(status) && due != null) {
                            long age = java.time.temporal.ChronoUnit.DAYS.between(date, today);
                            int bucket = age <= 30 ? 0 : age <= 60 ? 1 : 2;
                            BigDecimal[] b = aged.computeIfAbsent(pid,
                                    k -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO });
                            b[bucket] = b[bucket].add(new BigDecimal(due));
                        }
                        if (overdue) {
                            overdueCounts.merge(pid, 1, Integer::sum);
                            if (due != null) {
                                overdueSums.merge(pid, new BigDecimal(due), BigDecimal::add);
                            }
                        }
                    }
                }, id);
        // Each person's due-total (null = n/a): the sum of the counted claims' (already rounded) figures; n/a
        // when the grade in force today has no rate today, unless a settled claim, or one figured at another
        // grade or at a rate that has since ended, keeps a figure.
        // A due-total above the sheet's cap shows the cap; the difference is the person's excess. n/a is not capped.
        Map<Long, String> dueTotals = new LinkedHashMap<>();
        Map<Long, BigDecimal> excesses = new LinkedHashMap<>();
        grades.forEach((pid, graded) -> {
            if (rates.on(gradeOn(graded, today), today) == null && !keepsFigure.containsKey(pid)) {
                dueTotals.put(pid, null);
                return;
            }
            BigDecimal sum = dues.getOrDefault(pid, BigDecimal.ZERO).setScale(2);
            // the cap in force on the date of the person's latest claim that counts (else on today)
            LocalDate capOn = capDate(claims.getOrDefault(pid, List.of()));
            BigDecimal cap = dated.amountOn("cap", capOn == null ? today : capOn);
            if (cap != null && sum.compareTo(cap) > 0) {
                excesses.put(pid, sum.subtract(cap));
                sum = cap;
            }
            dueTotals.put(pid, sum.toPlainString());
        });
        // Each person's patrons in the order they were named: 100.00 split equally among them, each share rounded
        // half to even to two decimals, the remainder going to the first-named. Backing is the sum of each patron's
        // recent settled figure times their share / 100, rounded half to even. Patrons show as "<name> (<grade>) <share>",
        // sorted by name.
        record Patron(String name, long patronId) {
        }
        Map<Long, List<Patron>> namedPatrons = new LinkedHashMap<>();
        jdbc.query("SELECT pp.person_id, pp.patron_id, p.name FROM person_patron pp "
                + "JOIN person p ON p.id = pp.patron_id WHERE pp.sheet_id = ? ORDER BY pp.named_seq",
                rs -> {
                    namedPatrons.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(new Patron(rs.getString("name"), rs.getLong("patron_id")));
                }, id);
        Map<Long, List<String>> patronNames = new LinkedHashMap<>();
        Map<Long, BigDecimal> backings = new LinkedHashMap<>();
        BigDecimal hundred = new BigDecimal("100.00");
        namedPatrons.forEach((pid, named) -> {
            int n = named.size();
            BigDecimal share = hundred.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_EVEN);
            BigDecimal first = hundred.subtract(share.multiply(BigDecimal.valueOf(n - 1)));
            BigDecimal backing = BigDecimal.ZERO;
            List<String[]> shown = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                Patron patron = named.get(i);
                BigDecimal s = i == 0 ? first : share;
                String patronGrade = gradeOn(grades.get(patron.patronId()), today);
                shown.add(new String[] { patron.name(), s.toPlainString(),
                        patron.name() + (patronGrade == null ? "" : " (" + patronGrade + ")") });
                BigDecimal settled = recentSettled.get(patron.patronId());
                if (settled != null) {
                    backing = backing.add(settled.multiply(s));
                }
            }
            shown.sort(java.util.Comparator.<String[], String>comparing(e -> e[0].toLowerCase())
                    .thenComparing(e -> e[0]));
            patronNames.put(pid, shown.stream().map(e -> e[2] + " " + e[1]).toList());
            backings.put(pid, backing.divide(hundred, 2, RoundingMode.HALF_EVEN));
        });
        Map<Long, List<String>> aliases = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ?",
                rs -> {
                    aliases.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(rs.getString("alias"));
                }, id);
        aliases.values().forEach(l -> l.sort(java.util.Comparator.<String, String>comparing(String::toLowerCase)
                .thenComparing(java.util.Comparator.naturalOrder())));
        Map<Long, List<String>> retirements = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    retirements.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("from_date").toLocalDate() + " to " + rs.getDate("to_date").toLocalDate());
                }, id);
        Map<Long, List<LocalDate[]>> pastRetirements = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    pastRetirements.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(new LocalDate[] { rs.getDate("from_date").toLocalDate(), rs.getDate("to_date").toLocalDate() });
                }, id);
        Map<Long, List<String>> snapshots = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, taken_on, due_total FROM person_snapshot WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    BigDecimal due = rs.getBigDecimal("due_total");
                    snapshots.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("taken_on").toLocalDate() + " "
                                    + (due == null ? "n/a" : due.setScale(2).toPlainString()));
                }, id);
        Map<Long, List<String>> statementLines = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, statement_date, due_total FROM person_statement WHERE sheet_id = ? "
                + "ORDER BY seq", rs -> {
                    BigDecimal due = rs.getBigDecimal("due_total");
                    statementLines.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("statement_date").toLocalDate() + " "
                                    + (due == null ? "n/a" : due.setScale(2).toPlainString()));
                }, id);
        java.util.Set<String> tree = treeNames(id);
        Map<Long, NavigableMap<LocalDate, Integer>> datedTerms = datedTerms(id);
        return jdbc.query("SELECT id, name, grade, version, statement_count, stated_total, statement_date, retired_from, "
                + "terms_days, contact, origin, tags, flag_reason, flag_until, approver FROM person WHERE sheet_id = ? ORDER BY list_pos, id", (rs, n) -> {
            long pid = rs.getLong("id");
            boolean clashing = tree.contains(rs.getString("name").strip().toLowerCase(java.util.Locale.ROOT))
                    || aliases.getOrDefault(pid, List.of()).stream()
                            .anyMatch(a -> tree.contains(a.strip().toLowerCase(java.util.Locale.ROOT)));
            String grade = gradeOn(grades.get(pid), today);
            BigDecimal claimed = sums.getOrDefault(pid, BigDecimal.ZERO.setScale(2));
            String dueTotal = dueTotals.get(pid);
            BigDecimal statedTotal = rs.getBigDecimal("stated_total");
            Date statementDate = rs.getDate("statement_date");
            Date retiredFrom = rs.getDate("retired_from");
            return new PersonResponse(pid, rs.getString("name"), grade, claimed.toPlainString(),
                    dueTotal, claims.getOrDefault(pid, List.of()), rs.getLong("version"),
                    rs.getInt("statement_count"), statedTotal == null ? null : statedTotal.setScale(2).toPlainString(),
                    statementDate == null ? null : statementDate.toLocalDate().toString(),
                    retiredFrom != null, retiredFrom == null ? null : retiredFrom.toLocalDate().toString(),
                    holds.containsKey(pid), overdueCounts.getOrDefault(pid, 0),
                    overdueSums.getOrDefault(pid, BigDecimal.ZERO).setScale(2).toPlainString(),
                    patronNames.getOrDefault(pid, List.of()),
                    backings.getOrDefault(pid, BigDecimal.ZERO).setScale(2).toPlainString(),
                    holds.getOrDefault(pid, List.of()),
                    excesses.getOrDefault(pid, BigDecimal.ZERO).setScale(2).toPlainString(), List.of(),
                    watchers.getOrDefault(pid, List.of()),
                    termsOn((Integer) rs.getObject("terms_days", Integer.class), datedTerms.get(pid), today),
                    active(claims.getOrDefault(pid, List.of()), today), agedFigure(aged, pid, 0),
                    agedFigure(aged, pid, 1), agedFigure(aged, pid, 2),
                    settledDues.getOrDefault(pid, BigDecimal.ZERO).setScale(2).toPlainString(),
                    openDues.getOrDefault(pid, BigDecimal.ZERO).setScale(2).toPlainString(),
                    rs.getString("contact"), aliases.getOrDefault(pid, List.of()), clashing, "0.00",
                    rs.getString("origin"), retirements.getOrDefault(pid, List.of()), tagList(rs.getString("tags")),
                    snapshots.getOrDefault(pid, List.of()), statementLines.getOrDefault(pid, List.of()),
                    flagOn(rs.getString("flag_reason"), rs.getDate("flag_until"), today), rs.getString("approver"),
                    PersonResponse.score(scoreDues.getOrDefault(pid, BigDecimal.ZERO), overdueCounts.getOrDefault(pid, 0)),
                    timeline(grades.get(pid), claims.getOrDefault(pid, List.of()), holds.getOrDefault(pid, List.of()),
                            pastRetirements.getOrDefault(pid, List.of()), retiredFrom == null ? null : retiredFrom.toLocalDate()),
                    PersonResponse.countStatus(claims.getOrDefault(pid, List.of()), "OPEN"),
                    PersonResponse.countStatus(claims.getOrDefault(pid, List.of()), "SETTLED"));
        }, id);
    }

    /**
     * A person's timeline: one line per dated thing about them, in date order; on one date their grade changes,
     * then claims, then holds, then retirements, then unretirements, lines of one kind sorted as text.
     */
    static List<String> timeline(NavigableMap<LocalDate, String> grades, List<ClaimResponse> claims,
            List<HoldResponse> holds, List<LocalDate[]> pastRetirements, LocalDate retiredFrom) {
        record Entry(String date, int kind, String line) {
        }
        List<Entry> entries = new ArrayList<>();
        if (grades != null) {
            grades.forEach((from, grade) -> {
                if (!LocalDate.MIN.equals(from)) {
                    entries.add(new Entry(from.toString(), 0, from + " grade " + grade));
                }
            });
        }
        for (ClaimResponse c : claims) {
            entries.add(new Entry(c.date(), 1, c.date() + " claim " + c.amount() + " " + c.status()));
        }
        for (HoldResponse h : holds) {
            entries.add(new Entry(h.from(), 2, h.from() + " hold" + (h.to() == null ? "" : " to " + h.to())));
        }
        for (LocalDate[] r : pastRetirements) {
            entries.add(new Entry(r[0].toString(), 3, r[0] + " retired"));
            entries.add(new Entry(r[1].toString(), 4, r[1] + " unretired"));
        }
        if (retiredFrom != null) {
            entries.add(new Entry(retiredFrom.toString(), 3, retiredFrom + " retired"));
        }
        entries.sort(java.util.Comparator.comparing(Entry::date).thenComparingInt(Entry::kind)
                .thenComparing(Entry::line));
        return entries.stream().map(Entry::line).toList();
    }

    /** A person's due in one age bucket (0 = 0 to 30 days, 1 = 31 to 60, 2 = 61 or more), two decimals. */
    private static String agedFigure(Map<Long, BigDecimal[]> aged, long pid, int bucket) {
        BigDecimal[] b = aged.get(pid);
        return (b == null ? BigDecimal.ZERO : b[bucket]).setScale(2).toPlainString();
    }

    /**
     * Whether a person is active: they have an OPEN or PENDING claim that counts dated within the 30 days up to
     * and including the sheet's today.
     */
    static boolean active(List<ClaimResponse> claims, LocalDate today) {
        LocalDate from = today.minusDays(29);
        return claims.stream().anyMatch(c -> c.counted() && UNSETTLED.contains(c.status())
                && !LocalDate.parse(c.date()).isBefore(from) && !LocalDate.parse(c.date()).isAfter(today));
    }

    /**
     * Whether a claim of this status counts toward the live totals: an open claim of a person whose
     * retirement today has reached ({@code inHold}) is left out, unless a statement bound it. A hold does not.
     */
    static boolean counts(String status, boolean bound, boolean inHold) {
        return COUNTED.contains(status) && !(inHold && !bound && UNSETTLED.contains(status));
    }

    /**
     * Whether a claim's deferral is in force: it has a deferred-until date the sheet's today has not reached. Only an
     * OPEN claim can be deferred; the deferral stays on the claim (shown) when its status later moves on. While a
     * statement binds the claim the deferral waits: callers leave a bound claim undeferred.
     */
    static boolean deferred(String status, LocalDate until, LocalDate today) {
        return until != null && today.isBefore(until);
    }

    /** Whether a claim on the sheet is deferred now, unbound by a statement (false when there is no such claim). */
    public boolean isDeferred(String id, long claimId) {
        List<Date> until = jdbc.query("SELECT deferred_until FROM claim WHERE id = ? AND sheet_id = ? AND status = 'OPEN' "
                + "AND stated = FALSE",
                (rs, n) -> rs.getDate(1), claimId, id);
        return !until.isEmpty() && until.get(0) != null && deferred("OPEN", until.get(0).toLocalDate(), today(id));
    }

    /** A claim's proofs count on the sheet (0 when there is no such claim). */
    public int claimProofs(String id, long claimId) {
        List<Integer> n = jdbc.queryForList("SELECT proofs FROM claim WHERE id = ? AND sheet_id = ?", Integer.class,
                claimId, id);
        return n.isEmpty() || n.get(0) == null ? 0 : n.get(0);
    }

    /** The proof kinds, in the order shown. */
    public static final List<String> PROOF_KINDS = List.of("receipt", "photo");

    /** A claim's proofs count per kind, from its total and its photo count (the rest are receipts). */
    static Map<String, Integer> proofKinds(int proofs, int photos) {
        Map<String, Integer> kinds = new LinkedHashMap<>();
        kinds.put("receipt", Math.max(0, proofs - photos));
        kinds.put("photo", photos);
        return kinds;
    }

    /** A claim's proofs count per kind (all 0 when there is no such claim). */
    public Map<String, Integer> claimProofKinds(String id, long claimId) {
        List<Map<String, Integer>> k = jdbc.query("SELECT proofs, proofs_photo FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> proofKinds(rs.getInt(1), rs.getInt(2)), claimId, id);
        return k.isEmpty() ? proofKinds(0, 0) : k.get(0);
    }

    /** The sheet's proof kinds, in the order set; empty when none. */
    public List<String> proofKindsSetting(String id) {
        List<String> d = jdbc.queryForList("SELECT proof_kinds FROM sheet WHERE id = ?", String.class, id);
        if (d.isEmpty() || d.get(0) == null || d.get(0).isBlank()) {
            return List.of();
        }
        return List.of(d.get(0).split(","));
    }

    /** Change the sheet's proof kinds (a comma separated list; null or blank = none). */
    public synchronized void setProofKinds(String id, String kinds) {
        jdbc.update("UPDATE sheet SET proof_kinds = ? WHERE id = ?", kinds == null || kinds.isBlank() ? null : kinds, id);
    }

    /**
     * Raise a claim's proofs count by one, of a kind (receipt or photo), unless it is SETTLED or VOID (or was
     * meanwhile changed from the status the caller saw); returns the new count, or null when nothing changed.
     */
    public synchronized Integer addClaimProof(String id, long claimId, String status, String kind) {
        int photo = "photo".equals(kind) ? 1 : 0;
        if (jdbc.update("UPDATE claim SET proofs = proofs + 1, proofs_photo = proofs_photo + ? WHERE id = ? AND sheet_id = ? AND status = ? "
                + "AND status NOT IN ('SETTLED', 'VOID', 'DELETED')", photo, claimId, id, status) != 1) {
            return null;
        }
        return claimProofs(id, claimId);
    }

    /** The proof threshold in force on a date, two decimals; null when there is none. */
    public BigDecimal proofThreshold(String id, LocalDate date) {
        return dated(id).amountOn("proof-threshold", date);
    }

    /**
     * The proof threshold in force for a claim: its person's grade's (on the claim's date) when one is set, else
     * the sheet's in force on the claim's date; null when there is none.
     */
    public BigDecimal claimProofThreshold(String id, long claimId) {
        LocalDate date = claimDate(id, claimId);
        Long personId = claimPersonId(id, claimId);
        String grade = personId == null || date == null ? null : gradeOn(id, personId, date);
        return dated(id).proofThresholdFor(grade, date);
    }

    /** Each grade's own proof threshold in force on the sheet's today, two decimals (grades without are absent). */
    public Map<String, String> gradeProofThreshold(String id) {
        DatedSettings d = dated(id);
        LocalDate today = today(id);
        Map<String, String> out = new TreeMap<>();
        for (String g : gradeList(id)) {
            BigDecimal own = d.gradeProofThresholdOn(g, today);
            if (own != null) {
                out.put(g, own.toPlainString());
            }
        }
        return out;
    }

    /** The review threshold in force on a date, two decimals; null when there is none. */
    public BigDecimal reviewThreshold(String id, LocalDate date) {
        return dated(id).amountOn("review-threshold", date);
    }

    /** The note threshold in force on a date, two decimals; null when there is none. */
    public BigDecimal noteThreshold(String id, LocalDate date) {
        return dated(id).amountOn("note-threshold", date);
    }

    /** A claim's note; null when it has none or is not on the sheet. */
    public String claimNote(String id, long claimId) {
        java.util.List<String> notes = jdbc.queryForList("SELECT note FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, claimId, id);
        return notes.isEmpty() ? null : notes.get(0);
    }

    /**
     * Remind an OPEN or PENDING claim on the sheet's today {@code on}; false when it is in another status or was
     * already reminded on that day.
     */
    public synchronized boolean remindClaim(String id, long claimId, LocalDate on) {
        return jdbc.update("UPDATE claim SET reminded_on = ? WHERE id = ? AND sheet_id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND (reminded_on IS NULL OR reminded_on <> ?)",
                Date.valueOf(on), claimId, id, Date.valueOf(on)) == 1;
    }

    /** The last sheet-today a claim was reminded on; null when never reminded. */
    public LocalDate claimReminded(String id, long claimId) {
        List<Date> d = jdbc.queryForList("SELECT reminded_on FROM claim WHERE id = ? AND sheet_id = ?", Date.class,
                claimId, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** Mark a claim escalated; false when it already was (a claim is escalated once ever). */
    public synchronized boolean escalateClaim(String id, long claimId) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE id = ? AND sheet_id = ? AND escalated = FALSE",
                claimId, id) == 1;
    }

    /** Assign a REVIEW claim to a user; false when it is no longer REVIEW. */
    public synchronized boolean assignReview(String id, long claimId, String user) {
        return jdbc.update("UPDATE claim SET review_assignee = ? WHERE id = ? AND sheet_id = ? AND status = 'REVIEW'",
                user, claimId, id) == 1;
    }

    /** Waive an OPEN or PENDING claim's late charge; false when it is no longer OPEN or PENDING, or already waived. */
    public synchronized boolean waiveClaim(String id, long claimId) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ? AND sheet_id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND waived = FALSE", claimId, id) == 1;
    }

    /**
     * Hold ({@code held} true) or release an OPEN or PENDING claim; false when it is no longer OPEN or PENDING or
     * already in that state.
     */
    public synchronized boolean setClaimHeld(String id, long claimId, boolean held) {
        return jdbc.update("UPDATE claim SET held = ? WHERE id = ? AND sheet_id = ? "
                + "AND status IN ('OPEN', 'PENDING') AND held = ?", held, claimId, id, !held) == 1;
    }

    /** Whether a claim on the sheet is held (false when there is no such claim). */
    public boolean isClaimHeld(String id, long claimId) {
        List<Boolean> h = jdbc.queryForList("SELECT held FROM claim WHERE id = ? AND sheet_id = ?", Boolean.class,
                claimId, id);
        return !h.isEmpty() && Boolean.TRUE.equals(h.get(0));
    }

    /** Whether a claim on the sheet has its late charge waived (false when there is no such claim). */
    public boolean isWaived(String id, long claimId) {
        List<Boolean> w = jdbc.queryForList("SELECT waived FROM claim WHERE id = ? AND sheet_id = ?", Boolean.class,
                claimId, id);
        return !w.isEmpty() && Boolean.TRUE.equals(w.get(0));
    }

    /** Defer an OPEN claim on the sheet until a date; false when it is no longer OPEN. */
    public synchronized boolean deferClaim(String id, long claimId, LocalDate until) {
        return jdbc.update("UPDATE claim SET deferred_until = ? WHERE id = ? AND sheet_id = ? AND status = 'OPEN'",
                Date.valueOf(until), claimId, id) == 1;
    }

    /** Whether a retirement from {@code from} (null = not retired) has been reached by {@code today}. */
    static boolean retiredBy(LocalDate from, LocalDate today) {
        return from != null && !today.isBefore(from);
    }

    /** Whether a date falls within any of the holds (both ends inclusive; a hold with no to-date never ends). */
    static boolean held(List<HoldResponse> holds, LocalDate date) {
        if (holds == null) {
            return false;
        }
        String d = date.toString();
        return holds.stream().anyMatch(h -> h.from().compareTo(d) <= 0 && (h.to() == null || h.to().compareTo(d) >= 0));
    }

    /** Each person's holds on the sheet, in the order they were added. */
    private Map<Long, List<HoldResponse>> holds(String id) {
        Map<Long, List<HoldResponse>> holds = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    Date to = rs.getDate("to_date");
                    holds.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(new HoldResponse(
                            rs.getDate("from_date").toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString()));
                }, id);
        return holds;
    }

    /** Flag a person with a reason until a date (replacing any earlier flag); false when the sheet has no such person. */
    public synchronized boolean setFlag(String id, long personId, String reason, LocalDate until) {
        return jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ? AND sheet_id = ?",
                reason, Date.valueOf(until), personId, id) == 1;
    }

    /** Set a person's approver (null = none); false when the sheet has no such person. */
    public synchronized boolean setApprover(String id, long personId, String approver) {
        return jdbc.update("UPDATE person SET approver = ? WHERE id = ? AND sheet_id = ?", approver, personId, id) == 1;
    }

    /** The approver of the person a claim belongs to; null when none. */
    public String claimPersonApprover(String id, long claimId) {
        List<String> r = jdbc.queryForList("SELECT p.approver FROM claim c JOIN person p ON p.id = c.person_id "
                + "WHERE c.id = ? AND c.sheet_id = ?", String.class, claimId, id);
        return r.isEmpty() ? null : r.get(0);
    }

    /** The reason a person is flagged while the flag is in force on {@code today} (on or before its until date); else null. */
    static String flagOn(String reason, Date until, LocalDate today) {
        return reason == null || until == null || today.isAfter(until.toLocalDate()) ? null : reason;
    }

    /** Whether the person a claim belongs to is flagged on the sheet's today. */
    public boolean claimPersonFlagged(String id, long claimId) {
        List<Map<String, Object>> r = jdbc.queryForList("SELECT p.flag_reason, p.flag_until FROM claim c "
                + "JOIN person p ON p.id = c.person_id WHERE c.id = ? AND c.sheet_id = ?", claimId, id);
        if (r.isEmpty()) {
            return false;
        }
        return flagOn((String) r.get(0).get("FLAG_REASON"), (Date) r.get(0).get("FLAG_UNTIL"), today(id)) != null;
    }

    /** Put a person on hold from a date to an optional to-date; false when the sheet has no such person. */
    public synchronized boolean addHold(String id, long personId, LocalDate from, LocalDate to) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?", Integer.class,
                personId, id) != 1) {
            return false;
        }
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                id, personId, Date.valueOf(from), to == null ? null : Date.valueOf(to));
        return true;
    }

    /**
     * Name a person on the sheet as another's patron; refused when either is not on the sheet, when the
     * patron is the person themselves, or when they already are the person's patron.
     */
    public synchronized void addPatron(String id, long personId, long patronId) throws InvalidSheetException {
        Integer known = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id IN (?, ?)",
                Integer.class, id, personId, patronId);
        if (known == null || known < (personId == patronId ? 1 : 2)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (personId == patronId) {
            throw new InvalidSheetException("A person cannot be their own patron.");
        }
        Integer already = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_patron WHERE person_id = ? AND patron_id = ?", Integer.class,
                personId, patronId);
        if (already != null && already > 0) {
            throw new InvalidSheetException("That person is already a patron.");
        }
        jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)", id, personId,
                patronId);
    }

    /** The names of the sheet's periods, in the order they were added. */
    public List<String> periodNamesAdded(String id) {
        return jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? ORDER BY id", String.class, id);
    }

    /** The sheet's periods, in date order. */
    public List<Period> periods(String id) {
        return jdbc.query("SELECT name, from_date, to_date, closed, closed_total, soft_closed, claim_cap, locked FROM period WHERE sheet_id = ? "
                + "ORDER BY from_date, id",
                (rs, n) -> new Period(rs.getString("name"), rs.getDate("from_date").toLocalDate(),
                        rs.getDate("to_date").toLocalDate(), rs.getBoolean("closed"), rs.getBigDecimal("closed_total"),
                        rs.getBoolean("soft_closed"), (Integer) rs.getObject("claim_cap", Integer.class),
                        rs.getBoolean("locked")),
                id);
    }

    /**
     * Close a period of the sheet (open or soft-closed), keeping {@code total} as its due-total; false when it is
     * missing or closed.
     */
    public synchronized boolean closePeriod(String id, String name, BigDecimal total,
            Map<Long, FixedFigures> personTotals) {
        if (jdbc.update("UPDATE period SET closed = TRUE, soft_closed = FALSE, closed_total = ? "
                + "WHERE sheet_id = ? AND name = ? AND closed = FALSE", total, id, name) != 1) {
            return false;
        }
        fixPersonTotals(id, name, personTotals);
        return true;
    }

    /**
     * Soft-close an open period of the sheet, keeping {@code total} as its due-total and each person's figure;
     * false when it is missing, closed or already soft-closed.
     */
    public synchronized boolean softClosePeriod(String id, String name, BigDecimal total,
            Map<Long, FixedFigures> personTotals) {
        if (jdbc.update("UPDATE period SET soft_closed = TRUE, closed_total = ? "
                + "WHERE sheet_id = ? AND name = ? AND closed = FALSE AND soft_closed = FALSE", total, id, name) != 1) {
            return false;
        }
        fixPersonTotals(id, name, personTotals);
        return true;
    }

    /** Whether a soft-closed period of the sheet contains {@code date} (a claim's due-by). */
    public boolean softClosedAt(String id, LocalDate date) {
        return periods(id).stream().anyMatch(p -> p.soft() && p.contains(date));
    }

    /** Mark the sheet's newest added claim as a late entry. */
    public synchronized void markLatestLateEntry(String id) {
        jdbc.update("UPDATE claim SET late_entry = TRUE WHERE id = (SELECT MAX(id) FROM claim WHERE sheet_id = ?)",
                id);
    }

    /** A person's figures fixed for a closed or soft-closed period: their due-total and carried figure. */
    public record FixedFigures(BigDecimal total, BigDecimal carried) {
    }

    private void fixPersonTotals(String id, String name, Map<Long, FixedFigures> personTotals) {
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", id, name);
        personTotals.forEach((pid, t) -> jdbc.update(
                "INSERT INTO period_person_total (sheet_id, period_name, person_id, total, carried) "
                        + "VALUES (?, ?, ?, ?, ?)",
                id, name, pid, t.total(), t.carried()));
    }

    /**
     * The fixed per-person carried figures of the sheet's closed and soft-closed periods: period name to person id
     * to carried (a null value = fixed before carried figures were kept: live).
     */
    public Map<String, Map<Long, BigDecimal>> closedPersonCarried(String id) {
        Map<String, Map<Long, BigDecimal>> map = new HashMap<>();
        jdbc.query("SELECT period_name, person_id, carried FROM period_person_total WHERE sheet_id = ?", rs -> {
            map.computeIfAbsent(rs.getString("period_name"), k -> new HashMap<>())
                    .put(rs.getLong("person_id"), rs.getBigDecimal("carried"));
        }, id);
        return map;
    }

    /** Add an opening balance to a person's carried figure for a period of the sheet. */
    public synchronized void addOpening(String id, long personId, String period, BigDecimal amount) {
        if (jdbc.update("UPDATE person_opening SET amount = amount + ? WHERE sheet_id = ? AND person_id = ? "
                + "AND period_name = ?", amount, id, personId, period) == 0) {
            jdbc.update("INSERT INTO person_opening (sheet_id, person_id, period_name, amount) VALUES (?, ?, ?, ?)",
                    id, personId, period, amount);
        }
    }

    /** A rollover logged on a sheet: who made it, on which sheet-today, the periods it made and the openings it set. */
    public record RolloverLog(long logId, String by, LocalDate on, String fy, List<String> periods,
            String openingPeriod, Map<Long, BigDecimal> openings, boolean undone) {
    }

    /** Log a rollover made on the sheet's today by {@code by}: the periods it generated and the openings it set. */
    public synchronized void logRollover(String id, String by, String fy, List<String> periods, String openingPeriod,
            Map<Long, BigDecimal> openings) {
        StringBuilder o = new StringBuilder();
        openings.forEach((pid, amount) -> o.append(o.isEmpty() ? "" : ";").append(pid).append(':')
                .append(amount.toPlainString()));
        jdbc.update("INSERT INTO rollover_log (sheet_id, made_by, made_on, fy, periods, opening_period, openings) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", id, by, Date.valueOf(today(id)), fy, String.join(",", periods),
                openingPeriod, o.toString());
    }

    /** The last rollover made on the sheet (undone or not); null when none was. */
    public RolloverLog lastRollover(String id) {
        List<RolloverLog> r = jdbc.query("SELECT id, made_by, made_on, fy, periods, opening_period, openings, undone "
                + "FROM rollover_log WHERE sheet_id = ? ORDER BY id DESC LIMIT 1", (rs, n) -> {
                    String ps = rs.getString("periods");
                    List<String> periods = ps == null || ps.isEmpty() ? List.of() : List.of(ps.split(","));
                    Map<Long, BigDecimal> openings = new LinkedHashMap<>();
                    String os = rs.getString("openings");
                    if (os != null && !os.isEmpty()) {
                        for (String e : os.split(";")) {
                            int c = e.indexOf(':');
                            openings.put(Long.parseLong(e.substring(0, c)), new BigDecimal(e.substring(c + 1)));
                        }
                    }
                    return new RolloverLog(rs.getLong("id"), rs.getString("made_by"),
                            rs.getDate("made_on").toLocalDate(), rs.getString("fy"), periods,
                            rs.getString("opening_period"), openings, rs.getBoolean("undone"));
                }, id);
        return r.isEmpty() ? null : r.get(0);
    }

    /** Whether any claim on the sheet (of any status) belongs to one of the periods: its date or due-by is in it. */
    public boolean claimInPeriods(String id, List<Period> periods) {
        if (periods.isEmpty()) {
            return false;
        }
        List<LocalDate[]> claims = jdbc.query("SELECT claim_date, due_by FROM claim WHERE sheet_id = ?", (rs, n) -> {
            LocalDate date = rs.getDate("claim_date").toLocalDate();
            return new LocalDate[] { date, dueBy(rs.getDate("due_by"), date, dated(id).termsOn(date)) };
        }, id);
        for (LocalDate[] c : claims) {
            for (Period p : periods) {
                if (p.contains(c[0]) || (c[1] != null && p.contains(c[1]))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Take a logged rollover back: remove the periods it made and the opening balances it set, and mark it undone. */
    public synchronized void undoRollover(String id, RolloverLog log) {
        for (String name : log.periods()) {
            jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", id, name);
            jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", id, name);
            jdbc.update("DELETE FROM period WHERE sheet_id = ? AND name = ?", id, name);
        }
        if (log.openingPeriod() != null) {
            log.openings().forEach((pid, amount) -> {
                jdbc.update("UPDATE person_opening SET amount = amount - ? WHERE sheet_id = ? AND person_id = ? "
                        + "AND period_name = ?", amount, id, pid, log.openingPeriod());
                jdbc.update("DELETE FROM person_opening WHERE sheet_id = ? AND person_id = ? AND period_name = ? "
                        + "AND amount = 0", id, pid, log.openingPeriod());
            });
        }
        jdbc.update("UPDATE rollover_log SET undone = TRUE WHERE id = ?", log.logId());
    }

    /** The opening balances of the sheet: period name to person id to amount. */
    public Map<String, Map<Long, BigDecimal>> openings(String id) {
        Map<String, Map<Long, BigDecimal>> map = new HashMap<>();
        jdbc.query("SELECT period_name, person_id, amount FROM person_opening WHERE sheet_id = ?", rs -> {
            map.computeIfAbsent(rs.getString("period_name"), k -> new HashMap<>())
                    .merge(rs.getLong("person_id"), rs.getBigDecimal("amount"), BigDecimal::add);
        }, id);
        return map;
    }

    /** The fixed per-person due-totals of the sheet's closed periods: period name to person id to total. */
    public Map<String, Map<Long, BigDecimal>> closedPersonTotals(String id) {
        Map<String, Map<Long, BigDecimal>> map = new HashMap<>();
        jdbc.query("SELECT period_name, person_id, total FROM period_person_total WHERE sheet_id = ?", rs -> {
            map.computeIfAbsent(rs.getString("period_name"), k -> new HashMap<>())
                    .put(rs.getLong("person_id"), rs.getBigDecimal("total"));
        }, id);
        return map;
    }

    /** Lock (or unlock) a period of the sheet; false when it is missing or already so. */
    public synchronized boolean lockPeriod(String id, String name, boolean locked) {
        return jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ? AND locked = ?", locked, id,
                name, !locked) == 1;
    }

    /** Reopen a closed period of the sheet, so its due-total is live again; false when it is missing, open or locked. */
    public synchronized boolean reopenPeriod(String id, String name) {
        if (jdbc.update("UPDATE period SET closed = FALSE, soft_closed = FALSE, closed_total = NULL "
                + "WHERE sheet_id = ? AND name = ? AND (closed = TRUE OR soft_closed = TRUE) AND locked = FALSE", id, name) != 1) {
            return false;
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", id, name);
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", id, name);
        jdbc.update("UPDATE period SET cuts_fixed = FALSE WHERE sheet_id = ? AND name = ?", id, name);
        return true;
    }

    /**
     * Fix every pool member's cut for a closed or soft-closed period of the sheet as {@code pools} show it now (a
     * member without a cut keeps none), replacing any fixed before.
     */
    public synchronized void fixPoolCuts(String id, String name, List<PoolResponse> pools) {
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", id, name);
        for (PoolResponse pool : pools) {
            for (PoolMemberResponse m : pool.members()) {
                jdbc.update("INSERT INTO period_pool_cut (sheet_id, period_name, pool_name, member_key, cut) "
                        + "VALUES (?, ?, ?, ?, ?)", id, name, pool.name(), m.key(),
                        m.cut() == null || m.cut().isEmpty() ? null : new BigDecimal(m.cut()));
            }
        }
        jdbc.update("UPDATE period SET cuts_fixed = TRUE WHERE sheet_id = ? AND name = ?", id, name);
    }

    /**
     * The fixed pool cuts of the sheet's closed and soft-closed periods whose cuts were fixed: period name to
     * "&lt;pool&gt;\n&lt;member key&gt;" to cut (null = none). A period not in the map has live cuts.
     */
    public Map<String, Map<String, String>> fixedPoolCuts(String id) {
        Map<String, Map<String, String>> map = new HashMap<>();
        jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND cuts_fixed = TRUE "
                + "AND (closed = TRUE OR soft_closed = TRUE)", String.class, id)
                .forEach(n -> map.put(n, new HashMap<>()));
        jdbc.query("SELECT period_name, pool_name, member_key, cut FROM period_pool_cut WHERE sheet_id = ?", rs -> {
            Map<String, String> cuts = map.get(rs.getString(1));
            if (cuts != null) {
                BigDecimal cut = rs.getBigDecimal(4);
                cuts.put(rs.getString(2) + "\n" + rs.getString(3), cut == null ? null : cut.setScale(2).toPlainString());
            }
        }, id);
        return map;
    }

    /** Refuse a change to a claim whose due-by is {@code dueBy} when a closed period of the sheet contains it. */
    public void checkOpenPeriod(String id, LocalDate dueBy) throws InvalidSheetException {
        if (dueBy == null) {
            return;
        }
        for (Period p : periods(id)) {
            if (p.closed() && p.contains(dueBy)) {
                throw new InvalidSheetException("The claim's due-by is in the closed period " + p.name() + ".");
            }
        }
    }

    /** Refuse a change to an existing claim whose fixed due-by falls in a closed period of the sheet. */
    public void checkOpenPeriodOfClaim(String id, long claimId) throws InvalidSheetException {
        checkOpenPeriod(id, claimDueBy(id, claimId));
    }

    /** A claim's due-by as fixed at creation (the sheet's terms in business days after its date when none was recorded); null when no such claim. */
    public LocalDate claimDueBy(String id, long claimId) {
        List<LocalDate> d = jdbc.query("SELECT claim_date, due_by FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> {
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    return dueBy(rs.getDate("due_by"), date, dated(id).termsOn(date));
                }, claimId, id);
        return d.isEmpty() ? null : d.get(0);
    }

    /**
     * The due-by a claim dated {@code date} added now for the person would be fixed with: the terms-th business
     * day after the date, the terms being those in force on the day the claim is created (the sheet's today): the
     * person's own, else those of the grade they have that day, else the sheet's.
     */
    public LocalDate dueByFor(String id, long personId, LocalDate date) {
        return businessDays(id, date, dueTermsFor(id, personId, date));
    }

    /** The terms a claim dated {@code date} added now for the person would be fixed with (see {@link #dueByFor}). */
    private int dueTermsFor(String id, long personId, LocalDate date) {
        LocalDate created = today(id);
        Integer own = personTermsOn(id, personId, created);
        return own != null ? own : termsFor(id, gradeOn(id, personId, created), created);
    }

    /**
     * The {@code terms}-th business day after {@code date}: counting forward from the day after it, skipping every
     * Saturday, Sunday and holiday on the sheet. Terms of 0 is the date itself.
     */
    public LocalDate businessDays(String id, LocalDate date, int terms) {
        return businessDays(new java.util.HashSet<>(holidays(id)), date, terms);
    }

    /** {@link #businessDays(String, LocalDate, int)} against a given set of holidays. */
    public static LocalDate businessDays(java.util.Set<LocalDate> holidays, LocalDate date, int terms) {
        LocalDate d = date;
        for (int left = terms; left > 0;) {
            d = d.plusDays(1);
            java.time.DayOfWeek w = d.getDayOfWeek();
            if (w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d)) {
                left--;
            }
        }
        return d;
    }

    /** The sheet's holidays, in date order. */
    public List<LocalDate> holidays(String id) {
        return jdbc.queryForList("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ? ORDER BY holiday_date",
                Date.class, id).stream().map(Date::toLocalDate).toList();
    }

    /** Add a holiday to the sheet; false (nothing changes) when the date is already one. */
    public synchronized boolean addHoliday(String id, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, id, Date.valueOf(date));
        if (n != null && n > 0) {
            return false;
        }
        jdbc.update("INSERT INTO sheet_holiday (sheet_id, holiday_date) VALUES (?, ?)", id, Date.valueOf(date));
        refixDueBy(id, date);
        return true;
    }

    /**
     * Re-fix the due-by of every claim on the sheet that is not SETTLED or VOID and whose due-by is on or after
     * {@code from}: worked out again from the claim's date with the terms it was fixed with, over the sheet's
     * holidays as they stand now.
     */
    private void refixDueBy(String id, LocalDate from) {
        java.util.Set<LocalDate> holidays = new java.util.HashSet<>(holidays(id));
        record Row(long id, LocalDate date, LocalDate dueBy, int terms) {
        }
        List<Row> rows = jdbc.query("SELECT id, claim_date, due_by, due_terms FROM claim WHERE sheet_id = ? "
                + "AND status NOT IN ('SETTLED', 'VOID') AND due_by >= ? AND due_terms IS NOT NULL",
                (rs, n) -> new Row(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getDate(3).toLocalDate(),
                        rs.getInt(4)), id, Date.valueOf(from));
        for (Row r : rows) {
            LocalDate dueBy = businessDays(holidays, r.date(), r.terms());
            if (!dueBy.equals(r.dueBy())) {
                jdbc.update("UPDATE claim SET due_by = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(dueBy),
                        r.id(), id);
            }
        }
    }

    /** A claim's date on the sheet; null when the sheet has no such claim. */
    public LocalDate claimDate(String id, long claimId) {
        List<Date> d = jdbc.queryForList("SELECT claim_date FROM claim WHERE id = ? AND sheet_id = ?", Date.class,
                claimId, id);
        return d.isEmpty() ? null : d.get(0).toLocalDate();
    }

    /**
     * Add a period to the sheet; refused when another period on the sheet has the name (ignoring case) or
     * its dates overlap the new one's.
     */
    public synchronized void addPeriod(String id, String name, LocalDate from, LocalDate to)
            throws InvalidSheetException {
        addPeriod(id, name, from, to, null);
    }

    /** Add a period to the sheet with a cap on open claims per person (null for none); see the other addPeriod. */
    public synchronized void addPeriod(String id, String name, LocalDate from, LocalDate to, Integer cap)
            throws InvalidSheetException {
        Integer named = jdbc.queryForObject(
                "SELECT COUNT(*) FROM period WHERE sheet_id = ? AND LOWER(name) = LOWER(?)", Integer.class, id, name);
        if (named != null && named > 0) {
            throw new InvalidSheetException("The period name is already in use on this sheet.");
        }
        Integer overlaps = jdbc.queryForObject(
                "SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?", Integer.class,
                id, Date.valueOf(to), Date.valueOf(from));
        if (overlaps != null && overlaps > 0) {
            throw new InvalidSheetException("The period overlaps another period on this sheet.");
        }
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, claim_cap) VALUES (?, ?, ?, ?, ?)", id,
                name, Date.valueOf(from), Date.valueOf(to), cap);
    }

    /** Retire a person on the sheet from a date; false when the sheet has no such person. */
    public synchronized boolean retirePerson(String id, long personId, LocalDate from) {
        return jdbc.update("UPDATE person SET retired_from = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(from),
                personId, id) == 1;
    }

    /**
     * Unretire a retired person on the sheet: their retirement is kept as a past retirement from the date they were
     * retired from to {@code on}, and they are no longer retired. False when the sheet has no such retired person.
     */
    public synchronized boolean unretirePerson(String id, long personId, LocalDate on) {
        List<Date> from = jdbc.queryForList("SELECT retired_from FROM person WHERE id = ? AND sheet_id = ?",
                Date.class, personId, id);
        if (from.isEmpty() || from.get(0) == null) {
            return false;
        }
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date) VALUES (?, ?, ?, ?)",
                id, personId, from.get(0), Date.valueOf(on));
        jdbc.update("UPDATE person SET retired_from = NULL WHERE id = ? AND sheet_id = ?", personId, id);
        return true;
    }

    /**
     * Refuse a claim of a person on the sheet dated after the person's retirement date, or dated after the from and
     * before the to of one of their past retirements.
     */
    public void checkNotRetired(String id, long personId, LocalDate date) throws InvalidSheetException {
        List<Date> from = jdbc.queryForList("SELECT retired_from FROM person WHERE id = ? AND sheet_id = ?",
                Date.class, personId, id);
        if (!from.isEmpty() && from.get(0) != null && date.isAfter(from.get(0).toLocalDate())) {
            throw new InvalidSheetException("The person is retired from " + from.get(0).toLocalDate()
                    + "; a claim cannot be dated after that.");
        }
        Integer past = jdbc.queryForObject("SELECT COUNT(*) FROM person_retirement WHERE sheet_id = ? AND person_id = ? "
                + "AND from_date < ? AND to_date > ?", Integer.class, id, personId, Date.valueOf(date), Date.valueOf(date));
        if (past != null && past > 0) {
            throw new InvalidSheetException("The person was retired then; a claim cannot be dated within a past "
                    + "retirement.");
        }
    }

    /** The id of the person a claim on the sheet belongs to; null when the sheet has no such claim. */
    public Long claimPersonId(String id, long claimId) {
        List<Long> p = jdbc.queryForList("SELECT person_id FROM claim WHERE id = ? AND sheet_id = ?", Long.class,
                claimId, id);
        return p.isEmpty() ? null : p.get(0);
    }

    /** Add a claim to a person on the sheet; false when the sheet has no such person. */
    public synchronized boolean addClaim(String id, long personId, BigDecimal amount, LocalDate date, String note,
            String corrects) {
        return addClaim(id, personId, amount, date, note, corrects, null);
    }

    /** Add a claim as {@code user}, writing its DRAFT line to its status log; false when no such person. */
    public synchronized boolean addClaim(String id, long personId, BigDecimal amount, LocalDate date, String note) {
        return addClaim(id, personId, amount, date, note, null, null);
    }

    /** Add a claim (a correction of claim number {@code corrects} when not null); false when no such person. */
    public synchronized boolean addClaim(String id, long personId, BigDecimal amount, LocalDate date, String note,
            String corrects, String user) {
        // the due-by is fixed now: the claim's date plus the terms in force on the sheet's today (the person's own,
        // else those of the grade they have today, else the sheet's)
        int terms = dueTermsFor(id, personId, date);
        LocalDate dueBy = businessDays(id, date, terms);
        long listKey = nextListKey();
        if (jdbc.update("INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, list_key, "
                + "due_by, due_terms) SELECT ?, id, ?, ?, ?, ?, ?, ?, ? FROM person WHERE id = ? AND sheet_id = ?",
                id, amount, Date.valueOf(date), note, corrects, listKey, Date.valueOf(dueBy), terms, personId,
                id) != 1) {
            return false;
        }
        long claimId = jdbc.queryForObject("SELECT MAX(id) FROM claim WHERE sheet_id = ? AND list_key = ?",
                Long.class, id, listKey);
        logStatus(id, claimId, "DRAFT", user);
        return true;
    }

    /**
     * Split {@code amount} off an OPEN claim on the sheet as {@code user}: the claim keeps the rest and loses any
     * figure a statement bound it to; a new claim with the amount, the same person, date and note, its due-by
     * fixed now and split-from the claim's number (a late entry when a soft-closed period contains that due-by), is opened (with no number until settled) by {@code user}. Returns
     * the new claim's id; null when the claim is no longer OPEN or its amount is no longer above {@code amount}.
     */
    public synchronized Long splitClaim(String id, long claimId, BigDecimal amount, String user) {
        if (jdbc.update("UPDATE claim SET amount = amount - ?, stated = FALSE, stated_due = NULL, stated_charged = FALSE "
                + "WHERE id = ? AND sheet_id = ? AND status = 'OPEN' AND amount > ?",
                amount, claimId, id, amount) != 1) {
            return null;
        }
        record Source(long personId, LocalDate date, String note, String number, String tags) {
        }
        Source src = jdbc.queryForObject("SELECT person_id, claim_date, note, number, tags FROM claim "
                + "WHERE id = ? AND sheet_id = ?", (rs, n) -> new Source(rs.getLong(1),
                        rs.getDate(2).toLocalDate(), rs.getString(3), rs.getString(4), rs.getString(5)), claimId, id);
        if (!addClaim(id, src.personId(), amount, src.date(), src.note(), null, user)) {
            return null;
        }
        long newId = jdbc.queryForObject("SELECT MAX(id) FROM claim WHERE sheet_id = ?", Long.class, id);
        jdbc.update("UPDATE claim SET split_from = ?, tags = ? WHERE id = ? AND sheet_id = ?", src.number(),
                src.tags(), newId, id);
        // added while the period of the due-by it was fixed with is soft-closed: a late entry
        if (softClosedAt(id, claimDueBy(id, newId))) {
            jdbc.update("UPDATE claim SET late_entry = TRUE WHERE id = ? AND sheet_id = ?", newId, id);
        }
        // The split-off claim is opened straight away: its log starts at OPEN, not at the DRAFT it passes through.
        jdbc.update("DELETE FROM claim_log WHERE claim_id = ? AND sheet_id = ?", newId, id);
        setClaimStatus(id, newId, "DRAFT", "OPEN", user);
        return newId;
    }

    /** Write a line to a claim's status log: its status now, by whom, the sheet's today and its due now. */
    private void logStatus(String id, long claimId, String status, String user) {
        String due = claimDue(id, claimId, rates(id));
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, user_name, log_date, due) "
                + "VALUES (?, ?, ?, ?, ?, ?)", id, claimId, status, user, Date.valueOf(today(id)),
                due == null ? null : new BigDecimal(due));
    }

    /** The sheet's today on the claim's latest SETTLED status-log line; null when it has none. */
    public LocalDate claimSettledOn(String id, long claimId) {
        List<Date> d = jdbc.query("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ? "
                + "AND status = 'SETTLED' ORDER BY id DESC", (rs, n) -> rs.getDate(1), id, claimId);
        return d.isEmpty() ? null : d.get(0).toLocalDate();
    }

    /** The sheet's today on the claim's latest DELETED status-log line; null when it has none. */
    public LocalDate claimDeletedOn(String id, long claimId) {
        List<Date> d = jdbc.query("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ? "
                + "AND status = 'DELETED' ORDER BY id DESC", (rs, n) -> rs.getDate(1), id, claimId);
        return d.isEmpty() ? null : d.get(0).toLocalDate();
    }

    /** Each claim's status log on the sheet, oldest first, by claim id. */
    private Map<Long, List<ClaimLogLine>> claimLogs(String id) {
        Map<Long, List<ClaimLogLine>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, user_name, log_date, due FROM claim_log WHERE sheet_id = ? "
                + "ORDER BY id", rs -> {
                    BigDecimal due = rs.getBigDecimal("due");
                    logs.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(new ClaimLogLine(
                            rs.getString("status"), rs.getString("user_name"),
                            rs.getDate("log_date").toLocalDate().toString(),
                            due == null ? null : due.setScale(2).toPlainString()));
                }, id);
        return logs;
    }

    /** Keep a comment on a claim: its user, the sheet's today when it was written and its text. */
    public synchronized void addClaimComment(String id, long claimId, String user, LocalDate on, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, user_name, comment_date, text) "
                + "VALUES (?, ?, ?, ?, ?)", id, claimId, user, Date.valueOf(on), text);
    }

    /**
     * Add a line to a draft claim and make its amount its lines' quantities times unit amounts added up; the
     * user is kept as the one who last edited it. False when the sheet has no such claim or it is not a draft.
     */
    public synchronized boolean addClaimLine(String id, long claimId, String label, int qty, BigDecimal unit,
            String editedBy) {
        if (!"DRAFT".equals(claimStatus(id, claimId))) {
            return false;
        }
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)", id,
                claimId, label, qty, unit);
        return jdbc.update("UPDATE claim SET amount = (SELECT SUM(qty * unit) FROM claim_line l "
                + "WHERE l.sheet_id = ? AND l.claim_id = ?), edited_by = ? WHERE id = ? AND sheet_id = ? "
                + "AND status = 'DRAFT'", id, claimId, editedBy, claimId, id) == 1;
    }

    /** The sum of a claim's lines' quantities times unit amounts; null when the claim has no lines. */
    public BigDecimal claimLineTotal(String id, long claimId) {
        BigDecimal total = jdbc.queryForObject("SELECT SUM(qty * unit) FROM claim_line WHERE sheet_id = ? "
                + "AND claim_id = ?", BigDecimal.class, id, claimId);
        return total == null ? null : total.setScale(2);
    }

    /** One holder's share of a claim: the person, their name and their share percent. */
    record ClaimShare(long personId, String name, BigDecimal share) {
    }

    /** Each claim's shares on the sheet, in the order shared, by claim id. */
    private Map<Long, List<ClaimShare>> claimShares(String id) {
        Map<Long, List<ClaimShare>> shares = new java.util.HashMap<>();
        jdbc.query("SELECT s.claim_id, s.person_id, p.name, s.share FROM claim_share s "
                + "JOIN person p ON p.id = s.person_id AND p.sheet_id = s.sheet_id WHERE s.sheet_id = ? ORDER BY s.id",
                rs -> {
                    shares.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(new ClaimShare(
                            rs.getLong("person_id"), rs.getString("name"), rs.getBigDecimal("share").setScale(2)));
                }, id);
        return shares;
    }

    /** Whether the person already holds a share of the claim. */
    public boolean holdsShare(String id, long claimId, long personId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM claim_share WHERE sheet_id = ? AND claim_id = ? "
                + "AND person_id = ?", Integer.class, id, claimId, personId) > 0;
    }

    /** The shares of the claim added up (0.00 when none). */
    public BigDecimal sharedTotal(String id, long claimId) {
        BigDecimal total = jdbc.queryForObject("SELECT SUM(share) FROM claim_share WHERE sheet_id = ? AND claim_id = ?",
                BigDecimal.class, id, claimId);
        return total == null ? new BigDecimal("0.00") : total.setScale(2);
    }

    /** Give the person a share of the claim. */
    public synchronized void addClaimShare(String id, long claimId, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)", id, claimId,
                personId, share);
    }

    /** Each claim's lines on the sheet, in the order added, by claim id. */
    private Map<Long, List<ClaimLine>> claimLines(String id) {
        Map<Long, List<ClaimLine>> lines = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ? ORDER BY id", rs -> {
            lines.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(new ClaimLine(
                    rs.getString("label"), rs.getInt("qty"), rs.getBigDecimal("unit").setScale(2).toPlainString()));
        }, id);
        return lines;
    }

    /** Each claim's comments on the sheet, in the order written, by claim id. */
    private Map<Long, List<ClaimComment>> claimComments(String id) {
        Map<Long, List<ClaimComment>> comments = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, user_name, comment_date, text FROM claim_comment WHERE sheet_id = ? "
                + "ORDER BY id", rs -> {
                    comments.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(new ClaimComment(
                            rs.getString("user_name"), rs.getDate("comment_date").toLocalDate().toString(),
                            rs.getString("text")));
                }, id);
        return comments;
    }

    /** The next key in the claims' list order: above every claim's key, so the claim lists newest. */
    private long nextListKey() {
        Long max = jdbc.queryForObject("SELECT MAX(COALESCE(list_key, id)) FROM claim", Long.class);
        return (max == null ? 0 : max) + 1;
    }

    /** Start watching a person as a user; false when the user already watches them. */
    public synchronized boolean addWatch(String id, long personId, String user) {
        if (watchers(id, personId).contains(user)) {
            return false;
        }
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name) VALUES (?, ?, ?)", id, personId, user);
        return true;
    }

    /** Stop watching a person as a user; false when the user does not watch them. */
    public synchronized boolean removeWatch(String id, long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_name = ?", id,
                personId, user) > 0;
    }

    /** The users watching a person, in the order they started watching. */
    public List<String> watchers(String id, long personId) {
        return jdbc.queryForList("SELECT user_name FROM person_watch WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                String.class, id, personId);
    }

    /** Every person's watchers on the sheet, each in the order they started watching. */
    private Map<Long, List<String>> allWatchers(String id) {
        Map<Long, List<String>> out = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, user_name FROM person_watch WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    out.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(rs.getString("user_name"));
                }, id);
        return out;
    }

    /** Whether the sheet has this person. */
    public boolean hasPerson(String id, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?", Integer.class,
                personId, id);
        return n != null && n > 0;
    }

    /** The number of the claim a claim on the sheet corrects; null when it is not a correction. */
    public String claimCorrects(String id, long claimId) {
        List<String> c = jdbc.queryForList("SELECT corrects FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, claimId, id);
        return c.isEmpty() ? null : c.get(0);
    }

    /**
     * Move a claim still in {@code status} to another person on the sheet: it keeps its date, takes the next
     * number of its sequence when it has one, loses
     * any figure a statement bound it to and lists as the person's newest claim; false when it is no longer in
     * {@code status}.
     */
    public synchronized boolean reassignClaim(String id, long claimId, String status, long personId) {
        if (jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL, stated_charged = FALSE, list_key = ? "
                + "WHERE id = ? AND sheet_id = ? AND status = ?",
                personId, nextListKey(), claimId, id, status) != 1) {
            return false;
        }
        if (claimNumber(id, claimId) != null) {
            // A numbered claim takes the next number of its sequence; its old one is never given out again.
            jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", nextNumber(id, claimId),
                    claimId, id);
        }
        return true;
    }

    /**
     * Re-date a claim still in {@code status} to {@code date}: its due-by and any figure a statement bound it to
     * stay as they were, and so do its period (that of its due-by) and its number. False when it is no
     * longer in {@code status}.
     */
    public synchronized boolean redateClaim(String id, long claimId, String status, LocalDate date) {
        // The sheet row's update locks it until commit, so a renumbering follows concurrent opens in turn.
        jdbc.update("UPDATE sheet SET last_number = last_number WHERE id = ?", id);
        if (!status.equals(claimStatus(id, claimId))) {
            return false;
        }
        if (jdbc.update("UPDATE claim SET claim_date = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(date), claimId, id, status) != 1) {
            return false;
        }
        return true;
    }

    /**
     * Set the due-by of a claim still in {@code status} to {@code dueBy}. It no longer carries the terms it was
     * fixed with, so a holiday added later does not re-fix it. False when it is no longer in {@code status}.
     */
    public synchronized boolean setClaimDueBy(String id, long claimId, String status, LocalDate dueBy) {
        return jdbc.update("UPDATE claim SET due_by = ?, due_terms = NULL WHERE id = ? AND sheet_id = ? AND status = ?",
                Date.valueOf(dueBy), claimId, id, status) == 1;
    }

    /** Whether claim number {@code number} on the sheet is a SETTLED claim of the person. */
    public boolean isSettledClaimOf(String id, long personId, String number) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND number = ? AND status = 'SETTLED'", Integer.class, id, personId, number);
        return n != null && n > 0;
    }

    /** A claim's amount; null when the sheet has no such claim. */
    public BigDecimal claimAmountOf(String id, long claimId) {
        List<BigDecimal> a = jdbc.queryForList("SELECT amount FROM claim WHERE id = ? AND sheet_id = ?",
                BigDecimal.class, claimId, id);
        return a.isEmpty() ? null : a.get(0);
    }

    /**
     * What remains of claim number {@code number} of the person to be corrected: its amount less the amounts of
     * the corrections made against it (VOID or DELETED ones, and {@code exceptClaimId}, left out).
     */
    public BigDecimal correctableRemaining(String id, long personId, String number, long exceptClaimId) {
        BigDecimal target = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim WHERE sheet_id = ? "
                + "AND person_id = ? AND number = ? AND status = 'SETTLED'", BigDecimal.class, id, personId, number);
        BigDecimal corrected = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim WHERE sheet_id = ? "
                + "AND corrects = ? AND id <> ? AND status NOT IN ('VOID', 'DELETED')", BigDecimal.class, id, number,
                exceptClaimId);
        // corrections carry negative amounts, so adding them takes them off the target
        return (target == null ? BigDecimal.ZERO : target).add(corrected == null ? BigDecimal.ZERO : corrected);
    }

    /** Whether a claim on the sheet other than {@code exceptClaimId} carries the reference, without regard to case. */
    public boolean refUsed(String id, String ref, long exceptClaimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND id <> ? "
                + "AND LOWER(ref) = LOWER(?)", Integer.class, id, exceptClaimId, ref);
        return n != null && n > 0;
    }

    /** The id of the sheet's newest claim; null when it has none. */
    public Long newestClaimId(String id) {
        return jdbc.queryForObject("SELECT MAX(id) FROM claim WHERE sheet_id = ?", Long.class, id);
    }

    /** Set the external reference (null = none) of the sheet's newest claim. */
    public synchronized void setNewestClaimRef(String id, String ref) {
        jdbc.update("UPDATE claim SET ref = ? WHERE id = (SELECT MAX(id) FROM claim WHERE sheet_id = ?)", ref, id);
    }

    /** Set a claim's external reference (null = none). */
    /** The tags as stored (comma separated, sorted; null = none) as a list. */
    static List<String> tagList(String tags) {
        return tags == null || tags.isEmpty() ? List.of() : List.of(tags.split(","));
    }

    /** Give the sheet's newest claim its tags, and note them as used on the sheet. */
    public synchronized void setNewestClaimTags(String id, List<String> tags) {
        long newest = jdbc.queryForObject("SELECT MAX(id) FROM claim WHERE sheet_id = ?", Long.class, id);
        setClaimTags(id, newest, tags);
    }

    /** Give the sheet's newest person their tags, and note them as used on the sheet. */
    public synchronized void setNewestPersonTags(String id, List<String> tags) {
        long newest = jdbc.queryForObject("SELECT MAX(id) FROM person WHERE sheet_id = ?", Long.class, id);
        setPersonTags(id, newest, tags);
    }

    /** Record the newest person's own terms (null = none) from {@code from}. */
    public synchronized long setNewestPersonTermsFrom(String id, LocalDate from, Integer terms) {
        long newest = jdbc.queryForObject("SELECT MAX(id) FROM person WHERE sheet_id = ?", Long.class, id);
        jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms_days) VALUES (?, ?, ?, ?)", id,
                newest, Date.valueOf(from), terms);
        return newest;
    }

    /** Set a person's tags (empty = none), and note them as used on the sheet. */
    public synchronized void setPersonTags(String id, long personId, List<String> tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), personId, id);
        for (String tag : tags) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", id, tag);
        }
    }

    /** Set a claim's tags (empty = none), and note them as used on the sheet. */
    public synchronized void setClaimTags(String id, long claimId, List<String> tags) {
        jdbc.update("UPDATE claim SET tags = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), claimId, id);
        for (String tag : tags) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", id, tag);
        }
    }

    /** The sheet's claim templates, by name. */
    public List<TemplateResponse> templates(String id) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, i) -> new TemplateResponse(rs.getString("name"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
                        rs.getString("note")), id);
    }

    /** The sheet's claim template of that name; null when there is none. */
    public TemplateResponse template(String id, String name) {
        return templates(id).stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
    }

    /** Save a claim template, replacing the one of the same name. */
    public synchronized void saveTemplate(String id, String name, java.math.BigDecimal amount, String note) {
        jdbc.update("MERGE INTO claim_template (sheet_id, name, amount, note) KEY (sheet_id, name) VALUES (?, ?, ?, ?)",
                id, name, amount, note);
    }

    /** Add a pool to the sheet; false (nothing changed) when one of that name is already there. */
    public synchronized boolean addPool(String id, String name) {
        if (poolExists(id, name) || crewLead(id, name) != null) {
            return false;
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM pool WHERE sheet_id = ?", Long.class, id);
        jdbc.update("INSERT INTO pool (sheet_id, seq, name) VALUES (?, ?, ?)", id, seq, name);
        return true;
    }

    /** Whether the sheet has a pool of that name. */
    public boolean poolExists(String id, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class,
                id, name);
        return n != null && n > 0;
    }

    /** The name of a person on the sheet; null when there is no such person. */
    public String findPersonName(String id, long personId) {
        List<String> n = jdbc.queryForList("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, id);
        return n.isEmpty() ? null : n.get(0);
    }

    /** Add a crew with its lead to the sheet; false (nothing changed) when one of that name is already there. */
    public synchronized boolean addCrew(String id, String name, long leadId) {
        if (crewLead(id, name) != null || poolExists(id, name)) {
            return false;
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM crew WHERE sheet_id = ?", Long.class, id);
        jdbc.update("INSERT INTO crew (sheet_id, seq, name, lead_id) VALUES (?, ?, ?, ?)", id, seq, name, leadId);
        return true;
    }

    /** The lead (person id) of the sheet's crew of that name; 0 when it has no lead; null when there is no such crew. */
    public Long crewLead(String id, String name) {
        List<Long> l = jdbc.queryForList("SELECT COALESCE(lead_id, 0) FROM crew WHERE sheet_id = ? AND name = ?", Long.class, id,
                name);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Add a person to a crew; false (nothing changed) when they are already in it. */
    public synchronized boolean addCrewMember(String id, String crew, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE sheet_id = ? AND crew_name = ? "
                + "AND person_id = ?", Integer.class, id, crew, personId);
        if (n != null && n > 0) {
            return false;
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM crew_member WHERE sheet_id = ?",
                Long.class, id);
        jdbc.update("INSERT INTO crew_member (sheet_id, crew_name, person_id, seq) VALUES (?, ?, ?, ?)", id, crew,
                personId, seq);
        return true;
    }

    /**
     * The sheet's crews in the order added, each with its lead and its members in the order added (due-totals not
     * yet worked out: see {@link SheetResponse}).
     */
    public List<CrewResponse> crews(String id) {
        Map<String, List<CrewMemberResponse>> members = new LinkedHashMap<>();
        jdbc.query("SELECT m.crew_name, m.person_id, p.name FROM crew_member m JOIN person p ON p.id = m.person_id "
                + "AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.seq", rs -> {
                    members.computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                            .add(new CrewMemberResponse(rs.getLong(2), rs.getString(3).strip()));
                }, id);
        List<CrewResponse> list = new ArrayList<>();
        jdbc.query("SELECT c.name, c.lead_id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_id "
                + "AND p.sheet_id = c.sheet_id WHERE c.sheet_id = ? ORDER BY c.seq", rs -> {
                    String name = rs.getString(1);
                    String lead = rs.getString(3);
                    list.add(new CrewResponse(name, lead == null ? null : rs.getLong(2), lead == null ? "" : lead.strip(),
                            members.getOrDefault(name, List.of()), null));
                }, id);
        return list;
    }

    /** A person merged into another: their crew leads and memberships pass to the other (no repeats, never both). */
    private void mergeCrews(String id, long fromId, long intoId) {
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", intoId, id, fromId);
        for (String crew : jdbc.queryForList("SELECT crew_name FROM crew_member WHERE sheet_id = ? AND person_id = ? "
                + "ORDER BY seq", String.class, id, fromId)) {
            Integer has = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE sheet_id = ? AND crew_name = ? "
                    + "AND person_id = ?", Integer.class, id, crew, intoId);
            if (has == null || has == 0) {
                jdbc.update("UPDATE crew_member SET person_id = ? WHERE sheet_id = ? AND crew_name = ? "
                        + "AND person_id = ?", intoId, id, crew, fromId);
            }
        }
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", id, fromId);
        // the other, now the lead of a crew they were a member of, stays only its lead
        jdbc.update("DELETE FROM crew_member m WHERE m.sheet_id = ? AND m.person_id = ? AND EXISTS (SELECT 1 FROM "
                + "crew c WHERE c.sheet_id = m.sheet_id AND c.name = m.crew_name AND c.lead_id = m.person_id)", id,
                intoId);
    }

    /** A person leaving the sheet: their memberships go, and every crew they lead stays with no lead (and its members). */
    private void dropCrews(String id, long personId) {
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE sheet_id = ? AND lead_id = ?", id, personId);
    }

    /** The next seq for a pool's member (person or pool), shared across both kinds so members list in order. */
    private long nextPoolMemberSeq(String id) {
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(s), 0) + 1 FROM (SELECT MAX(seq) AS s FROM pool_member "
                + "WHERE sheet_id = ? UNION ALL SELECT MAX(seq) AS s FROM pool_sub WHERE sheet_id = ?)", Long.class, id,
                id);
        return seq == null ? 1 : seq;
    }

    /** Add a person to a pool with a share; false (nothing changed) when they are already in it. */
    public synchronized boolean addPoolMember(String id, String pool, long personId, BigDecimal share,
            LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE sheet_id = ? AND pool_name = ? "
                + "AND person_id = ?", Integer.class, id, pool, personId);
        if (n != null && n > 0) {
            return false;
        }
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_name, person_id, seq, share, from_date, to_date) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", id, pool, personId, nextPoolMemberSeq(id), share,
                from == null ? null : Date.valueOf(from), to == null ? null : Date.valueOf(to));
        return true;
    }

    /** The pool each pool that is a member of another is in: child name to parent name. */
    public Map<String, String> poolParents(String id) {
        Map<String, String> parents = new LinkedHashMap<>();
        jdbc.query("SELECT child_name, pool_name FROM pool_sub WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    parents.put(rs.getString(1), rs.getString(2));
                }, id);
        return parents;
    }

    /**
     * Why a pool may not become a member of another: it is already a member of a pool, it would contain itself
     * through a chain, or the chain of pools would be more than three deep; null when it may.
     */
    public String refusePoolMember(String id, String pool, String child) {
        Map<String, String> parents = poolParents(id);
        if (pool.equals(child)) {
            return "A pool cannot be a member of itself.";
        }
        if (parents.containsKey(child)) {
            return "Pool " + child + " is already a member of pool " + parents.get(child) + ".";
        }
        int above = 0; // pools from pool up to the top, pool included
        for (String p = pool; p != null; p = parents.get(p)) {
            if (p.equals(child)) {
                return "Pool " + child + " would contain itself.";
            }
            if (++above > 64) {
                break;
            }
        }
        if (above + height(child, parents) > 3) {
            return "A chain of pools may be at most three deep.";
        }
        return null;
    }

    /** How many pools deep the chain below a pool goes, the pool included. */
    private static int height(String pool, Map<String, String> parents) {
        int h = 1;
        for (Map.Entry<String, String> e : parents.entrySet()) {
            if (e.getValue().equals(pool) && !e.getKey().equals(pool)) {
                h = Math.max(h, 1 + height(e.getKey(), parents));
            }
        }
        return h;
    }

    /** Add a pool as a member of another with a share (check {@link #refusePoolMember} first). */
    public synchronized void addPoolSub(String id, String pool, String child, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_sub (sheet_id, pool_name, child_name, seq, share, from_date, to_date) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", id, pool, child, nextPoolMemberSeq(id), share,
                from == null ? null : Date.valueOf(from), to == null ? null : Date.valueOf(to));
    }

    /**
     * The sheet's pools in the order added, then each crew as a pool (see below), each with its members (people and
     * pools) in the order added. A retired
     * member (a retirement date set, whatever the date) counts its share toward the total; a pool is balanced when its
     * total is exactly 100.00. A pool that is a member of none has the sheet's pot; a pool that is a member of
     * another has its cut in that pool as its pot (none when that pool has no cuts). A balanced pool with a pot
     * splits it across its members as cuts; a retired member, or a person with a hold in force on the sheet's today,
     * gets no cut (0.00), their share spread over the others. A pool whose every member is retired shows no cuts.
     */
    public List<PoolResponse> pools(String id) {
        BigDecimal pot = pot(id);
        LocalDate today = today(id);
        java.util.Set<Long> heldNow = new java.util.HashSet<>();
        holds(id).forEach((pid, hs) -> {
            if (held(hs, today)) {
                heldNow.add(pid);
            }
        });
        Map<String, List<Object[]>> members = new LinkedHashMap<>(); // [seq, member]
        List<String> names = new ArrayList<>(jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? ORDER BY seq",
                String.class, id));
        names.forEach(n -> members.put(n, new ArrayList<>()));
        jdbc.query("SELECT m.pool_name, m.person_id, p.name, m.share, p.retired_from, m.seq, m.from_date, m.to_date "
                + "FROM pool_member m "
                + "JOIN person p ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.seq",
                rs -> {
                    List<Object[]> list = members.get(rs.getString(1));
                    if (list != null) {
                        list.add(new Object[] { rs.getLong(6), new PoolMemberResponse(rs.getLong(2), null,
                                rs.getString(3), rs.getBigDecimal(4).setScale(2).toPlainString(),
                                rs.getDate(5) != null, null, text(rs.getDate(7)), text(rs.getDate(8)),
                                current(rs.getDate(7), rs.getDate(8), today)) });
                    }
                }, id);
        // Each crew is also a pool, after the stored pools in the order the crews were added: its lead and its
        // members (in the order added) at equal shares of 100.00, split as patrons' shares are (each rounded half to
        // even to two decimals, the remainder on the lead).
        Map<Long, Boolean> retired = new java.util.HashMap<>();
        jdbc.query("SELECT id, retired_from FROM person WHERE sheet_id = ?",
                rs -> {
                    retired.put(rs.getLong(1), rs.getDate(2) != null);
                }, id);
        BigDecimal hundred = new BigDecimal("100.00");
        for (CrewResponse crew : crews(id)) {
            if (members.containsKey(crew.name())) {
                continue;
            }
            names.add(crew.name());
            List<Object[]> list = new ArrayList<>();
            members.put(crew.name(), list);
            List<Long> ids = new ArrayList<>();
            List<String> shown = new ArrayList<>();
            if (crew.leadId() != null) {
                ids.add(crew.leadId());
                shown.add(crew.lead());
            }
            crew.members().forEach(m -> {
                ids.add(m.personId());
                shown.add(m.name());
            });
            int n = ids.size();
            if (n == 0) {
                continue;
            }
            BigDecimal share = hundred.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_EVEN);
            BigDecimal first = hundred.subtract(share.multiply(BigDecimal.valueOf(n - 1)));
            for (int i = 0; i < n; i++) {
                list.add(new Object[] { (long) i, new PoolMemberResponse(ids.get(i), null, shown.get(i),
                        (i == 0 ? first : share).toPlainString(), retired.getOrDefault(ids.get(i), false), null,
                        null, null, true) });
            }
        }
        Map<String, String> parents = new LinkedHashMap<>();
        jdbc.query("SELECT pool_name, child_name, share, seq, from_date, to_date FROM pool_sub WHERE sheet_id = ? "
                + "ORDER BY seq", rs -> {
            List<Object[]> list = members.get(rs.getString(1));
            if (list != null) {
                parents.put(rs.getString(2), rs.getString(1));
                list.add(new Object[] { rs.getLong(4), new PoolMemberResponse(null, rs.getString(2), rs.getString(2),
                        rs.getBigDecimal(3).setScale(2).toPlainString(), false, null, text(rs.getDate(5)),
                        text(rs.getDate(6)), current(rs.getDate(5), rs.getDate(6), today)) });
            }
        }, id);
        Map<String, List<PoolMemberResponse>> ordered = new LinkedHashMap<>();
        members.forEach((n, list) -> ordered.put(n, list.stream()
                .sorted(java.util.Comparator.comparingLong(o -> (Long) o[0]))
                .map(o -> (PoolMemberResponse) o[1]).toList()));
        Map<String, PoolResponse> done = new LinkedHashMap<>();
        names.forEach(n -> poolWithCuts(n, ordered, parents, pot, heldNow, done, 0));
        return names.stream().map(done::get).toList();
    }

    /**
     * The sheet's pools as they stood at the end of {@code date}, with that date as the sheet's today (see
     * {@link #asOf}). In a view read from a snapshot, the sheet is the one the snapshot was taken of.
     */
    public List<PoolResponse> poolsAsOf(String id, LocalDate date) {
        String sheet = id;
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            sheet = id.substring(0, id.lastIndexOf('~'));
        }
        View view = live().asOf(sheet, date);
        return view.store().pools(view.id());
    }

    private static String text(Date d) {
        return d == null ? null : d.toLocalDate().toString();
    }

    /** Whether a membership running from..to (both inclusive; null = open) includes today. */
    private static boolean current(Date from, Date to, LocalDate today) {
        return (from == null || !from.toLocalDate().isAfter(today)) && (to == null || !to.toLocalDate().isBefore(today));
    }

    /** A pool with its total, balance and (when balanced and it has a pot) its members' cuts; memoised in done. */
    private static PoolResponse poolWithCuts(String name, Map<String, List<PoolMemberResponse>> members,
            Map<String, String> parents, BigDecimal sheetPot, java.util.Set<Long> heldNow,
            Map<String, PoolResponse> done, int depth) {
        PoolResponse known = done.get(name);
        if (known != null) {
            return known;
        }
        BigDecimal hundred = new BigDecimal("100.00");
        List<PoolMemberResponse> list = members.getOrDefault(name, List.of());
        BigDecimal total = list.stream().filter(m -> m.current()).map(m -> new BigDecimal(m.share()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        boolean balanced = total.compareTo(hundred) == 0;
        BigDecimal pot = sheetPot;
        String parent = parents.get(name);
        if (parent != null) {
            pot = null;
            if (depth < 64 && members.containsKey(parent)) {
                PoolResponse above = poolWithCuts(parent, members, parents, sheetPot, heldNow, done, depth + 1);
                for (PoolMemberResponse m : above.members()) {
                    if (name.equals(m.pool()) && m.current() && m.cut() != null) {
                        pot = new BigDecimal(m.cut());
                    }
                }
            }
        }
        boolean allRetired = list.stream().filter(PoolMemberResponse::current).allMatch(PoolMemberResponse::retired);
        PoolResponse r = new PoolResponse(name,
                balanced && pot != null && !allRetired ? cuts(list, pot, heldNow) : list,
                total.toPlainString(), balanced);
        done.put(name, r);
        return r;
    }

    /**
     * The members with their cuts of the pot. A retired member, or a person with a hold in force on the sheet's today,
     * gets no cut (0.00); each other member's cut is the pot times their share divided by the shares of the members
     * with a cut added up, rounded half to even to two decimals. The remainder (the pot minus the cuts added up) goes
     * to the member with the smallest non-zero cut, the latest added on a tie (a member without a cut gets none); when
     * no cut is non-zero, to the last member with a share. When no
     * member is left with a cut (all held, or held and retired), each shows 0.00. A pool whose every member is
     * retired shows no cuts at all (worked out by the caller).
     */
    static List<PoolMemberResponse> cuts(List<PoolMemberResponse> members, BigDecimal pot, java.util.Set<Long> heldNow) {
        List<BigDecimal> cuts = new ArrayList<>();
        List<BigDecimal> shares = new ArrayList<>();
        BigDecimal base = BigDecimal.ZERO;
        for (PoolMemberResponse m : members) {
            boolean none = !m.current() || m.retired() || (m.personId() != null && heldNow.contains(m.personId()));
            BigDecimal share = none ? BigDecimal.ZERO : new BigDecimal(m.share());
            shares.add(share);
            base = base.add(share);
        }
        for (int i = 0; i < members.size(); i++) {
            BigDecimal share = shares.get(i);
            cuts.add(share.signum() == 0 || base.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                    : pot.multiply(share).divide(base, 2, java.math.RoundingMode.HALF_EVEN));
        }
        // The remainder goes to the member with the smallest non-zero cut, the latest added on a tie; when no cut is
        // non-zero, to the last member with a share.
        int target = -1;
        BigDecimal smallest = null;
        for (int i = 0; i < members.size(); i++) {
            BigDecimal cut = cuts.get(i);
            if (shares.get(i).signum() != 0 && cut.signum() != 0 && (smallest == null || cut.compareTo(smallest) <= 0)) {
                target = i;
                smallest = cut;
            }
        }
        if (target < 0) {
            for (int i = 0; i < members.size(); i++) {
                if (shares.get(i).signum() != 0) {
                    target = i;
                }
            }
        }
        if (target >= 0 && base.signum() > 0) {
            BigDecimal sum = cuts.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
            cuts.set(target, cuts.get(target).add(pot.subtract(sum)));
        }
        List<PoolMemberResponse> out = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            out.add(members.get(i).current() ? members.get(i).withCut(cuts.get(i).setScale(2).toPlainString())
                    : members.get(i));
        }
        return out;
    }

    /** The sheet's pot; null when none. */
    public BigDecimal pot(String id) {
        List<BigDecimal> d = jdbc.queryForList("SELECT pot FROM sheet WHERE id = ?", BigDecimal.class, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).setScale(2);
    }

    /** The sheet's fiscal year start month (1 to 12; 1 unless set). */
    public int fiscalStartMonth(String id) {
        List<Integer> d = jdbc.queryForList("SELECT fiscal_start_month FROM sheet WHERE id = ?", Integer.class, id);
        return d.isEmpty() || d.get(0) == null ? 1 : d.get(0);
    }

    /** Change the sheet's fiscal year start month (1 to 12). */
    public synchronized void setFiscalStartMonth(String id, int month) {
        jdbc.update("UPDATE sheet SET fiscal_start_month = ? WHERE id = ?", month, id);
    }

    /** The sheet's alert threshold; null when off. */
    public BigDecimal alertThreshold(String id) {
        List<BigDecimal> d = jdbc.queryForList("SELECT alert_threshold FROM sheet WHERE id = ?", BigDecimal.class, id);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).setScale(2);
    }

    /** Change the sheet's alert threshold (null = off). */
    public synchronized void setAlertThreshold(String id, BigDecimal threshold) {
        jdbc.update("UPDATE sheet SET alert_threshold = ? WHERE id = ?", threshold, id);
    }

    /** Change the sheet's pot (null = none). */
    public synchronized void setPot(String id, BigDecimal pot) {
        jdbc.update("UPDATE sheet SET pot = ? WHERE id = ?", pot, id);
    }

    /** The sheet's void reasons, in the order added. */
    public List<String> voidReasons(String id) {
        return jdbc.queryForList("SELECT reason FROM sheet_void_reason WHERE sheet_id = ? ORDER BY seq",
                String.class, id);
    }

    /** Add a void reason to the sheet; false (nothing changes) when it is already on the list. */
    public synchronized boolean addVoidReason(String id, String reason) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_void_reason WHERE sheet_id = ? AND reason = ?",
                Integer.class, id, reason);
        if (n != null && n > 0) {
            return false;
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM sheet_void_reason WHERE sheet_id = ?",
                Long.class, id);
        jdbc.update("INSERT INTO sheet_void_reason (sheet_id, seq, reason) VALUES (?, ?, ?)", id, seq, reason);
        return true;
    }

    /**
     * The sheet's notes, newest first: those added while the sheet's today was on or before the sheet's today as
     * this store shows it (in a view as of a date, that date).
     */
    public List<NoteResponse> notes(String id) {
        String live = id; // a view read from a snapshot reads the notes as they stand, up to its date
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            live = id.substring(0, id.lastIndexOf('~'));
        }
        return jdbc.query("SELECT note_date, user_name, text FROM PUBLIC.sheet_note WHERE sheet_id = ? AND note_date <= ? "
                + "ORDER BY seq DESC", (rs, i) -> new NoteResponse(rs.getDate(1).toLocalDate().toString(),
                        rs.getString(2) == null ? "" : rs.getString(2), rs.getString(3)),
                live, Date.valueOf(today(id)));
    }

    /** Add a note to the sheet: its user, the sheet's today then and its text. */
    public synchronized void addNote(String id, String user, LocalDate on, String text) {
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM sheet_note WHERE sheet_id = ?",
                Long.class, id);
        jdbc.update("INSERT INTO sheet_note (sheet_id, seq, user_name, note_date, text) VALUES (?, ?, ?, ?, ?)", id,
                seq, user, Date.valueOf(on), text);
    }

    /** Note the reason a claim was voided with. */
    /** The number of the sheet's last settle batch; null when there has been none. */
    public Integer lastSettleBatch(String id) {
        List<Integer> r = jdbc.queryForList("SELECT settle_batch FROM sheet WHERE id = ?", Integer.class, id);
        return r.isEmpty() || r.get(0) == null || r.get(0) == 0 ? null : r.get(0);
    }

    /** Start the sheet's next settle batch and return its number (1, 2, ...). */
    public synchronized int nextSettleBatch(String id) {
        jdbc.update("UPDATE sheet SET settle_batch = settle_batch + 1 WHERE id = ?", id);
        return jdbc.queryForObject("SELECT settle_batch FROM sheet WHERE id = ?", Integer.class, id);
    }

    /** Mark a claim as settled by a batch ({@code batch} null = settled one at a time). */
    public synchronized void setClaimSettleBatch(String id, long claimId, Integer batch) {
        jdbc.update("UPDATE claim SET settle_batch = ? WHERE id = ? AND sheet_id = ?", batch, claimId, id);
    }

    public synchronized void setClaimVoidReason(String id, long claimId, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE id = ? AND sheet_id = ?", reason, claimId, id);
    }

    /** Per void reason on the sheet's list, in the order added, the count of VOID claims voided with it. */
    public List<VoidReasonResponse> voidReasonCounts(String id) {
        Map<String, Integer> counts = new java.util.HashMap<>();
        jdbc.query("SELECT void_reason, COUNT(*) FROM claim WHERE sheet_id = ? AND status = 'VOID' "
                + "AND void_reason IS NOT NULL GROUP BY void_reason",
                rs -> {
                    counts.put(rs.getString(1), rs.getInt(2));
                }, id);
        return voidReasons(id).stream().map(r -> new VoidReasonResponse(r, counts.getOrDefault(r, 0))).toList();
    }

    /** Every tag ever used on the sheet's claims and people, sorted. */
    public List<String> tags(String id) {
        return jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ? ORDER BY tag", String.class, id);
    }

    public synchronized void setClaimRef(String id, long claimId, String ref) {
        jdbc.update("UPDATE claim SET ref = ? WHERE id = ? AND sheet_id = ?", ref, claimId, id);
    }

    /** A claim of a person found by its date and note: its id and status. */
    public record ClaimMatch(long id, String status) {
    }

    /**
     * The person's claims on the sheet with this date and note (a null note as empty), leaving out VOID and DELETED
     * claims, newest first.
     */
    public List<ClaimMatch> claimsMatching(String id, long personId, LocalDate date, String note) {
        return jdbc.query("SELECT id, status FROM claim WHERE sheet_id = ? AND person_id = ? AND claim_date = ? "
                + "AND COALESCE(note, '') = ? AND status NOT IN ('VOID', 'DELETED') ORDER BY id DESC",
                (rs, n) -> new ClaimMatch(rs.getLong("id"), rs.getString("status")), id, personId,
                Date.valueOf(date), note == null ? "" : note);
    }

    /** Change a draft claim on the sheet; false when the sheet has no such claim or it is no longer a draft. */
    public synchronized boolean updateDraftClaim(String id, long claimId, BigDecimal amount, LocalDate date,
            String note, String corrects, String editedBy) {
        return jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, locked_by = NULL, "
                + "edited_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'",
                amount, Date.valueOf(date), note, corrects, editedBy, claimId, id) == 1;
    }

    /**
     * How many of the person's claims on the sheet are OPEN or PENDING with their due-by in {@code period}.
     */
    public int openClaimsInPeriod(String id, long personId, Period period) {
        List<LocalDate> dueBys = jdbc.query(
                "SELECT claim_date, due_by FROM claim WHERE sheet_id = ? AND person_id = ? AND status IN ('OPEN', 'PENDING')",
                (rs, n) -> {
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    return dueBy(rs.getDate("due_by"), date, dated(id).termsOn(date));
                }, id, personId);
        int count = 0;
        for (LocalDate d : dueBys) {
            if (period.contains(d)) {
                count++;
            }
        }
        return count;
    }

    /** A claim's status on the sheet; null when the sheet has no such claim. */
    public String claimStatus(String id, long claimId) {
        List<String> s = jdbc.queryForList("SELECT status FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, id);
        return s.isEmpty() ? null : s.get(0);
    }

    /**
     * Give out the next number for a claim on the sheet: the next in its period ({@code <period>-<n>}, or
     * {@code X-<n>} when its due-by is in no period) while period numbering is on, else the next sheet-wide one
     * within the fiscal year of its due-by ({@code <FY>-<n>}), shared by every sheet of the sheet's tree (the next
     * after the last number given for that fiscal year anywhere in the tree).
     */
    private String nextNumber(String id, long claimId) {
        // The sheet row's update locks it until commit, so concurrent opens number one after another.
        jdbc.update("UPDATE sheet SET last_number = last_number WHERE id = ?", id);
        LocalDate numberingFrom = periodNumberingFrom(id);
        String number;
        if (numberingFrom != null && !today(id).isBefore(numberingFrom)) {
            String period = Period.of(periods(id), claimDueBy(id, claimId));
            String key = period == null ? "X" : "P:" + period;
            if (jdbc.update("UPDATE claim_number_seq SET last_number = last_number + 1 "
                    + "WHERE sheet_id = ? AND seq_key = ?", id, key) == 0) {
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_number) VALUES (?, ?, 1)",
                        id, key);
            }
            long n = jdbc.queryForObject("SELECT last_number FROM claim_number_seq WHERE sheet_id = ? "
                    + "AND seq_key = ?", Long.class, id, key);
            number = (period == null ? "X" : period) + "-" + n;
        } else {
            // Sheet-wide numbering restarts each fiscal year (that of the claim's due-by, by the sheet's fiscal
            // year start month): <FY>-<n>. The sheets of a tree share each year's sequence: the next after the
            // last number given for that year anywhere in it. Numbers given before (plain digits) stay.
            LocalDate dueBy = claimDueBy(id, claimId);
            String fy = FiscalYears.name(dueBy == null ? today(id) : dueBy, fiscalStartMonth(id));
            String key = "FY:" + fy;
            List<String> tree = tree(id);
            for (String s : tree) {
                jdbc.update("UPDATE sheet SET last_number = last_number WHERE id = ?", s);
            }
            long last = 0;
            for (String s : tree) {
                List<Long> l = jdbc.queryForList("SELECT last_number FROM claim_number_seq WHERE sheet_id = ? "
                        + "AND seq_key = ?", Long.class, s, key);
                if (!l.isEmpty() && l.get(0) != null) {
                    last = Math.max(last, l.get(0));
                }
            }
            long n = last + 1;
            if (jdbc.update("UPDATE claim_number_seq SET last_number = ? WHERE sheet_id = ? AND seq_key = ?",
                    n, id, key) == 0) {
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_number) VALUES (?, ?, ?)",
                        id, key, n);
            }
            number = fy + "-" + n;
        }
        return number;
    }

    /**
     * The ids of the sheets in the sheet's tree (its topmost ancestor and every sheet below it), sorted; just the
     * sheet itself when it has neither parent nor children.
     */
    private List<String> tree(String id) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        String root = id;
        seen.add(root);
        while (true) {
            List<String> p = jdbc.queryForList("SELECT parent FROM sheet WHERE id = ?", String.class, root);
            String parent = p.isEmpty() ? null : p.get(0);
            if (parent == null || parent.isEmpty() || !seen.add(parent)) {
                break;
            }
            root = parent;
        }
        java.util.TreeSet<String> all = new java.util.TreeSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        all.add(root);
        todo.add(root);
        while (!todo.isEmpty()) {
            for (String c : jdbc.queryForList("SELECT id FROM sheet WHERE parent = ?", String.class, todo.poll())) {
                if (all.add(c)) {
                    todo.add(c);
                }
            }
        }
        all.add(id);
        return new ArrayList<>(all);
    }

    /**
     * Move a claim from status {@code from} to {@code to}; false when it is no longer in {@code from}. Opening
     * a claim records {@code user} as its opener; settling (or approving) a claim gives it the next number
     * of its sequence when it has none yet; a voided claim keeps its number (never given out again). While period numbering is on (its from-date set and the sheet's
     * today on or after it), the number is the next in the claim's period, {@code <period>-<n>}, or
     * {@code X-<n>} for a claim whose due-by is in no period; otherwise the next sheet-wide number within the fiscal year of its due-by, {@code <FY>-<n>}.
     */
    public synchronized boolean setClaimStatus(String id, long claimId, String from, String to, String user) {
        // A settled claim keeps the due it has while still open, its late charge frozen in.
        return setClaimStatus(id, claimId, from, to, user,
                "SETTLED".equals(to) ? claimDue(id, claimId, rates(id)) : null);
    }

    /**
     * {@link #setClaimStatus(String, long, String, String, String)} with the due a claim moved to SETTLED is frozen
     * at given ({@code settledDue}; null = none, it stays live).
     */
    public synchronized boolean setClaimStatus(String id, long claimId, String from, String to, String user,
            String settledDue) {
        if (jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                to, claimId, id, from) != 1) {
            return false;
        }
        if ("REVIEW".equals(to) && "DRAFT".equals(from)) {
            // Opened into review: who opened it is kept, its number waits for the review.
            jdbc.update("UPDATE claim SET opened_by = ?, review_day = ? WHERE id = ? AND sheet_id = ?", user,
                    Date.valueOf(today(id)), claimId, id);
        } else if ("OPEN".equals(to) && "DRAFT".equals(from)) {
            // Its number waits for settlement.
            jdbc.update("UPDATE claim SET opened_by = ? WHERE id = ? AND sheet_id = ?", user, claimId, id);
        } else if ("PENDING".equals(to)) {
            // The sheet's today it (last) went to PENDING, for the pending SLA.
            jdbc.update("UPDATE claim SET pending_day = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(today(id)),
                    claimId, id);
        } else if ("SETTLED".equals(to)) {
            // Fix the due it had (at its person's grade's rate, with its late charge); with no rate it stays live.
            jdbc.update("UPDATE claim SET settled_due = ? WHERE id = ? AND sheet_id = ?",
                    settledDue == null ? null : new BigDecimal(settledDue), claimId, id);
            if (claimNumber(id, claimId) == null) {
                // A claim takes its number when settled (or approved): the next in its sequence by its date then.
                jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", nextNumber(id, claimId),
                        claimId, id);
            }
        }
        logStatus(id, claimId, to, user);
        return true;
    }

    /**
     * The due of a claim on the sheet at the given rates (its settled due when it has one); null when there
     * is none.
     */
    public String claimDue(String id, long claimId, RateTable rates) {
        return claimDue(id, claimId, rates, true);
    }

    /**
     * The due of a claim on the sheet at the given rates, with its late charge when {@code charged} (else just
     * its figure); its settled due when it has one; null when there is none.
     */
    private String claimDue(String id, long claimId, RateTable rates, boolean charged) {
        return claimDue(id, claimId, rates, charged, today(id));
    }

    /** {@link #claimDue(String, long, RateTable, boolean)} with {@code today} standing in for the sheet's today. */
    private String claimDue(String id, long claimId, RateTable rates, boolean charged, LocalDate today) {
        DatedSettings dated = dated(id);
        LocalDate policy = policyDate(id, today);
        Map<String, LocalDate> numberDates = numberDates(id);
        Map<Long, NavigableMap<LocalDate, String>> grades = grades(id);
        List<String> due = jdbc.query("SELECT c.amount, c.settled_due, c.stated, c.stated_due, c.status, "
                + "c.person_id, c.claim_date, c.corrects, c.due_by, c.added_seq, c.waived, c.stated_charged FROM claim c WHERE c.id = ? AND c.sheet_id = ?",
                (rs, n) -> {
                    BigDecimal frozen = rs.getBigDecimal("settled_due");
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    LocalDate dueBy = dueBy(rs.getDate("due_by"), date, dated.termsOn(date));
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    RoundingMode mode = rounding(date, rs.getString("corrects"), numberDates, policy, dated);
                    String status = rs.getString("status");
                    String grade = gradeOn(grades.get(rs.getLong("person_id")), date);
                    LocalDate lateFrom = dueBy.plusDays(dated.graceFor(grade, date));
                    boolean binds = bound(status, rs.getBoolean("stated"));
                    String fig = figure(frozen, binds, rs.getBigDecimal("stated_due"),
                            amount, grade, date,
                            rates.forClaim(rs.getObject("added_seq", Long.class)), mode);
                    if (!charged) {
                        return fig; // the figure alone: no late charge, no floor
                    }
                    // a correction takes no late charge
                    // a figure a statement bound with its late charge no longer follows today
                    boolean overdue = frozen == null && amount.signum() >= 0 && !rs.getBoolean("waived")
                            && !(binds && rs.getBoolean("stated_charged"))
                            && UNSETTLED.contains(status)
                            && lateFrom.isBefore(today);
                    return withCharge(floored(fig, frozen, amount, dated.floorOn(date)), overdue, lateFrom, today,
                            dated, mode);
                },
                claimId, id);
        return due.isEmpty() ? null : due.get(0);
    }

    /**
     * The figure a claim would have today as an open claim bound by no statement: today's rates, grades and
     * floor, with the late charge it would bear today; null when there is none.
     */
    private String liveOpenDue(String id, long claimId) {
        RateTable rates = rates(id);
        DatedSettings dated = dated(id);
        LocalDate today = today(id);
        LocalDate policy = policyDate(id);
        Map<String, LocalDate> numberDates = numberDates(id);
        Map<Long, NavigableMap<LocalDate, String>> grades = grades(id);
        List<String> due = jdbc.query("SELECT c.amount, c.person_id, c.claim_date, c.corrects, c.due_by, c.added_seq, c.waived "
                + "FROM claim c WHERE c.id = ? AND c.sheet_id = ?",
                (rs, n) -> {
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    LocalDate dueBy = dueBy(rs.getDate("due_by"), date, dated.termsOn(date));
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    RoundingMode mode = rounding(date, rs.getString("corrects"), numberDates, policy, dated);
                    String grade = gradeOn(grades.get(rs.getLong("person_id")), date);
                    LocalDate lateFrom = dueBy.plusDays(dated.graceFor(grade, date));
                    String fig = figure(null, false, null, amount, grade, date,
                            rates.forClaim(rs.getObject("added_seq", Long.class)), mode);
                    boolean overdue = amount.signum() >= 0 && !rs.getBoolean("waived") && lateFrom.isBefore(today);
                    return withCharge(floored(fig, null, amount, dated.floorOn(date)), overdue, lateFrom, today,
                            dated, mode);
                },
                claimId, id);
        return due.isEmpty() ? null : due.get(0);
    }

    /** A rate preview's result: how many claims would change due, and the sum of new minus current dues. */
    public record RatePreview(int count, BigDecimal diff) {
    }

    /**
     * How the OPEN and PENDING claims of people on {@code grade} (the grade in force on each claim's date) would
     * change due if {@code rate} applied to the grade on every date. A claim bound by a statement keeps its
     * figure. Nothing is written.
     */
    public RatePreview ratePreview(String id, String grade, BigDecimal rate) {
        RateTable current = rates(id);
        RateTable preview = current.withFlat(grade, rate);
        Map<Long, NavigableMap<LocalDate, String>> grades = grades(id);
        List<Long> claimIds = new ArrayList<>();
        jdbc.query("SELECT id, person_id, claim_date, status, stated FROM claim WHERE sheet_id = ? "
                + "AND status IN ('OPEN', 'PENDING')", rs -> {
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    if (!grade.equals(gradeOn(grades.get(rs.getLong("person_id")), date))
                            || bound(rs.getString("status"), rs.getBoolean("stated"))) {
                        return;
                    }
                    claimIds.add(rs.getLong("id"));
                }, id);
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO.setScale(2);
        for (long claimId : claimIds) {
            String was = claimDue(id, claimId, current);
            String now = claimDue(id, claimId, preview);
            if (java.util.Objects.equals(was, now)) {
                continue;
            }
            count++;
            diff = diff.add(now == null ? BigDecimal.ZERO : new BigDecimal(now))
                    .subtract(was == null ? BigDecimal.ZERO : new BigDecimal(was));
        }
        return new RatePreview(count, diff.setScale(2));
    }

    /** A claim's figure before and after re-settling (null = none). */
    public record Resettled(String old, String now) {
    }

    /**
     * Re-settle a SETTLED claim: freeze it again at the figure it would have today as an open claim bound by no
     * statement, and log a SETTLED line by {@code user}; null when it is not (or no longer) SETTLED.
     */
    public synchronized Resettled resettleClaim(String id, long claimId, String user) {
        if (!"SETTLED".equals(claimStatus(id, claimId))) {
            return null;
        }
        String old = claimDue(id, claimId, rates(id));
        String now = liveOpenDue(id, claimId);
        if (jdbc.update("UPDATE claim SET settled_due = ? WHERE id = ? AND sheet_id = ? AND status = 'SETTLED'",
                now == null ? null : new BigDecimal(now), claimId, id) != 1) {
            return null;
        }
        logStatus(id, claimId, "SETTLED", user);
        return new Resettled(old, now);
    }

    /** A claim's fixed due-by; one without (none recorded) falls back to its date plus the sheet's terms in business days (weekends only). */
    private static LocalDate dueBy(Date fixed, LocalDate date, int terms) {
        return fixed != null ? fixed.toLocalDate() : businessDays(java.util.Set.of(), date, terms);
    }

    /**
     * A figure with its late charge added when it is overdue: for every full 30 days from its due-by to
     * {@code today}, the late percent in force on that boundary date (the due-by plus 30, 60, 90 ... days) of the
     * figure plus the charges of the boundaries before it (compounding), rounded to two decimals by the claim's rounding, the charges added up; null stays null.
     */
    private static String withCharge(String figure, boolean overdue, LocalDate dueBy, LocalDate today,
            DatedSettings dated, RoundingMode mode) {
        if (figure == null || !overdue) {
            return figure;
        }
        long periods = java.time.temporal.ChronoUnit.DAYS.between(dueBy, today) / 30;
        BigDecimal base = new BigDecimal(figure);
        BigDecimal charge = BigDecimal.ZERO.setScale(2);
        for (long k = 1; k <= periods; k++) {
            BigDecimal latePct = dated.latePctOn(dueBy.plusDays(30 * k));
            if (latePct.signum() != 0) {
                // compounds: the percent of the figure plus the charges of the boundaries before it
                charge = charge.add(base.add(charge).multiply(latePct).divide(new BigDecimal(100)).setScale(2, mode));
            }
        }
        return base.add(charge).setScale(2).toPlainString();
    }

    /**
     * A claim's figure with the floor applied before any late charge: the greater of the floor in force on its
     * date and its rate figure (the late charge is then worked out on this floored figure). A settled due stays
     * frozen and a correction (a negative amount) has no floor; null (no rate in force) stays null.
     */
    private static String floored(String due, BigDecimal frozen, BigDecimal amount, BigDecimal floor) {
        if (due == null || frozen != null || amount.signum() < 0) {
            return due;
        }
        return new BigDecimal(due).max(floor).setScale(2).toPlainString();
    }

    /**
     * A claim's figure: its settled due when fixed at settling, else the figure its person's last statement
     * bound it to, else its due at the rate in force on its date (before any floor or late charge); null when
     * there is none.
     */
    private static String figure(BigDecimal frozen, boolean stated, BigDecimal bound, BigDecimal amount,
            String grade, LocalDate date, RateTable rates, RoundingMode mode) {
        if (frozen != null) {
            return frozen.setScale(2).toPlainString();
        }
        if (stated) {
            return bound == null ? null : bound.setScale(2).toPlainString();
        }
        String due = Rates.due(amount, grade, date, rates, mode);
        if (due == null) {
            return null;
        }
        return new BigDecimal(due).setScale(2).toPlainString();
    }

    /** What a statement recorded: the person's name, their due-total (null = n/a) and the claims it bound. */
    public record Statement(String name, String dueTotal, int claims) {
    }

    /**
     * Take a person's statement: record their due-total now and the sheet's today, bind each of their claims
     * that counts to the figure it has now and release the others; null when the sheet has no such person.
     */
    public synchronized Statement takeStatement(String id, long personId) throws InvalidSheetException {
        return takeStatement(id, personId, null);
    }

    /**
     * Take a person's statement as of {@code asOf} (null = now; on or before the sheet's today): the sheet as it
     * stood at the end of that date (every change made while the sheet's today was on or before it), with that
     * date standing in for the sheet's today in every figure. Record their due-total then and the date, bind
     * each of their claims that counted then to the figure it had then and release the others. Null when the
     * sheet has no such person; refused when the person was not yet on the sheet at the end of that date.
     */
    public synchronized Statement takeStatement(String id, long personId, LocalDate asOf)
            throws InvalidSheetException {
        LocalDate today = today(id);
        PersonResponse person = people(id, rates(id), today).stream().filter(p -> p.id() == personId)
                .findFirst().orElse(null);
        if (person == null) {
            return null;
        }
        LocalDate on = asOf == null || !asOf.isBefore(today) ? today : asOf;
        SheetStore store = this;
        String storeId = id;
        PersonResponse then = person;
        if (on.isBefore(today)) {
            storeId = snapshotOn(id, on);
            store = past();
            String snap = storeId;
            then = storeId == null ? null : store.people(snap, store.rates(snap), on).stream()
                    .filter(p -> p.id() == personId).findFirst().orElse(null);
            if (then == null) {
                throw new InvalidSheetException("This person was not yet on the sheet on " + on + ".");
            }
        }
        RateTable rates = store.rates(storeId);
        Map<Long, String> figures = new HashMap<>();
        for (ClaimResponse c : then.claims()) {
            if (c.counted()) {
                // The statement binds the due as shown then, late charge and floor included.
                figures.put(c.id(), store.claimDue(storeId, c.id(), rates, true, on));
            }
        }
        for (ClaimResponse c : person.claims()) {
            if (figures.containsKey(c.id())) {
                String figure = figures.get(c.id());
                jdbc.update("UPDATE claim SET stated = TRUE, stated_due = ?, stated_charged = TRUE WHERE id = ? AND sheet_id = ?",
                        figure == null ? null : new BigDecimal(figure), c.id(), id);
            } else {
                jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL, stated_charged = FALSE WHERE id = ? AND sheet_id = ?",
                        c.id(), id);
            }
        }
        int count = figures.size();
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, "
                + "statement_date = ? WHERE id = ? AND sheet_id = ?",
                then.dueTotal() == null ? null : new BigDecimal(then.dueTotal()), Date.valueOf(on),
                personId, id);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date) "
                + "SELECT sheet_id, id, statement_count, stated_total, statement_date FROM person "
                + "WHERE id = ? AND sheet_id = ?", personId, id);
        return new Statement(person.name(), then.dueTotal(), count);
    }

    /** What cancelling a statement removed: the person's name and the cancelled statement's due-total (null = n/a). */
    public record CancelledStatement(String name, String dueTotal) {
    }

    /**
     * Cancel a person's last statement: release every claim it bound (each is live again; a figure an earlier
     * statement bound is not restored), take one off their statement count and show the statement before it
     * (or none); null when the sheet has no such person or the person has no statement.
     */
    public synchronized CancelledStatement cancelStatement(String id, long personId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT name, statement_count, stated_total FROM person WHERE id = ? AND sheet_id = ?", personId, id);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        int count = ((Number) row.get("STATEMENT_COUNT")).intValue();
        if (count <= 0) {
            return null;
        }
        BigDecimal cancelled = (BigDecimal) row.get("STATED_TOTAL");
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL, stated_charged = FALSE WHERE person_id = ? AND sheet_id = ? "
                + "AND stated = TRUE", personId, id);
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ? AND seq >= ?", id, personId,
                count);
        List<Map<String, Object>> prior = jdbc.queryForList("SELECT due_total, statement_date FROM person_statement "
                + "WHERE sheet_id = ? AND person_id = ? AND seq = ?", id, personId, count - 1);
        Object total = prior.isEmpty() ? null : prior.get(0).get("DUE_TOTAL");
        Object date = prior.isEmpty() ? null : prior.get(0).get("STATEMENT_DATE");
        jdbc.update("UPDATE person SET statement_count = statement_count - 1, stated_total = ?, statement_date = ? "
                + "WHERE id = ? AND sheet_id = ?", total, date, personId, id);
        return new CancelledStatement((String) row.get("NAME"),
                cancelled == null ? null : cancelled.setScale(2).toPlainString());
    }

    /** A claim's due as it stood at the end of a date: whether the claim existed then, and its due then (null = none). */
    public record DueAsOf(boolean existed, String due) {
    }

    /**
     * A claim's due as it stood at the end of {@code date} (on or before the sheet's today): the sheet as the
     * as-of view works it out (see {@link #asOf}), with that date standing in for the sheet's today.
     */
    public DueAsOf claimDueAsOf(String id, long claimId, LocalDate date) {
        View view = asOf(id, date);
        SheetStore store = view.store();
        if (store.claimStatus(view.id(), claimId) == null) {
            return new DueAsOf(false, null);
        }
        return new DueAsOf(true, store.claimDue(view.id(), claimId, store.rates(view.id())));
    }

    /** Who opened a claim on the sheet; null when it was never opened (or there is no such claim). */
    public String claimOpenedBy(String id, long claimId) {
        List<String> o = jdbc.queryForList("SELECT opened_by FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, claimId, id);
        return o.isEmpty() ? null : o.get(0);
    }

    /** Who last edited a claim on the sheet; null when it was never edited (or there is no such claim). */
    public String claimEditedBy(String id, long claimId) {
        List<String> e = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ? AND sheet_id = ?",
                String.class, claimId, id);
        return e.isEmpty() ? null : e.get(0);
    }

    /** A claim's number on the sheet; null when it has none (or there is no such claim). */
    public String claimNumber(String id, long claimId) {
        List<String> n = jdbc.queryForList("SELECT number FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, id);
        return n.isEmpty() ? null : n.get(0);
    }

    /** What an audit record says of a claim: its person's name, its amount and its date. */
    public record ClaimFacts(String person, String amount, String date) {
    }

    public ClaimFacts claimFacts(String id, long claimId) {
        return jdbc.queryForObject("SELECT p.name, c.amount, c.claim_date FROM claim c "
                + "JOIN person p ON p.id = c.person_id WHERE c.id = ? AND c.sheet_id = ?",
                (rs, n) -> new ClaimFacts(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                        rs.getDate(3).toLocalDate().toString()),
                claimId, id);
    }

    /** The name of a person on the sheet. */
    public String personName(String id, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, id);
    }

    /** The name of the person a claim on the sheet belongs to. */
    public String claimPersonName(String id, long claimId) {
        return jdbc.queryForObject("SELECT p.name FROM claim c JOIN person p ON p.id = c.person_id "
                + "WHERE c.id = ? AND c.sheet_id = ?", String.class, claimId, id);
    }

    /**
     * The id of the person on the sheet with this name or alias (ignoring case and surrounding spaces); null when
     * none. A name is matched before an alias.
     */
    public Long personIdByName(String id, String name) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(?) ORDER BY id",
                Long.class, id, name.strip());
        if (ids.isEmpty()) {
            ids = jdbc.queryForList("SELECT person_id FROM person_alias WHERE sheet_id = ? "
                    + "AND LOWER(TRIM(alias)) = LOWER(?) ORDER BY id", Long.class, id, name.strip());
        }
        return ids.isEmpty() ? null : ids.get(0);
    }

    /**
     * The other sheets of the sheet's tree that exist: its ancestors (following parents) and its descendants (the
     * sheets naming it as parent, and theirs), never the sheet itself. Read as the sheets stand now.
     */
    public java.util.Set<String> treeSheets(String id) {
        String self = id;
        if (jdbc.getDataSource() instanceof SchemaDataSource && id.lastIndexOf('~') >= 0) {
            self = id.substring(0, id.lastIndexOf('~'));
        }
        JdbcTemplate db = live().jdbc;
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        seen.add(self);
        List<String> p = db.queryForList("SELECT parent FROM PUBLIC.sheet WHERE id = ?", String.class, self);
        String parent = p.isEmpty() ? null : p.get(0);
        while (parent != null && seen.add(parent)) {
            p = db.queryForList("SELECT parent FROM PUBLIC.sheet WHERE id = ?", String.class, parent);
            parent = p.isEmpty() ? null : p.get(0);
        }
        java.util.Deque<String> todo = new java.util.ArrayDeque<>(List.of(self));
        while (!todo.isEmpty()) {
            for (String child : db.queryForList("SELECT id FROM PUBLIC.sheet WHERE parent = ?", String.class,
                    todo.pop())) {
                if (seen.add(child)) {
                    todo.add(child);
                }
            }
        }
        seen.remove(self);
        seen.removeIf(s -> !live().exists(s));
        return seen;
    }

    /** The names and aliases (stripped, lower case) used on the other sheets of the sheet's tree. */
    public java.util.Set<String> treeNames(String id) {
        java.util.Set<String> names = new java.util.HashSet<>();
        JdbcTemplate db = live().jdbc;
        for (String other : treeSheets(id)) {
            db.query("SELECT name FROM PUBLIC.person WHERE sheet_id = ?",
                    rs -> { names.add(rs.getString(1).strip().toLowerCase(java.util.Locale.ROOT)); }, other);
            db.query("SELECT alias FROM PUBLIC.person_alias WHERE sheet_id = ?",
                    rs -> { names.add(rs.getString(1).strip().toLowerCase(java.util.Locale.ROOT)); }, other);
        }
        return names;
    }

    /** Whether another sheet of the sheet's tree uses this name or alias, ignoring case and surrounding spaces. */
    private boolean treeTaken(String id, String name) {
        return treeNames(id).contains(name.strip().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Whether another person on the sheet (not {@code exceptId}) has this name, or anyone on the sheet has it as an
     * alias, ignoring case.
     */
    private boolean nameTaken(String id, String name, long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(?) AND id <> ?",
                Integer.class, id, name.strip(), exceptId);
        return n != null && n > 0 || aliasTaken(id, name);
    }

    /** Whether anyone on the sheet has this alias, ignoring case. */
    private boolean aliasTaken(String id, String alias) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND LOWER(TRIM(alias)) = LOWER(?)",
                Integer.class, id, alias.strip());
        return n != null && n > 0;
    }

    /**
     * Add an alias to a person on the sheet; refused when there is no such person, or when the alias equals,
     * ignoring case, any person's name or any alias on the sheet.
     */
    public synchronized void addAlias(String id, long personId, String alias) throws InvalidSheetException {
        if (!hasPerson(id, personId)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (nameTaken(id, alias, -1) || treeTaken(id, alias)) {
            throw new InvalidSheetException("The alias is already in use on this sheet.");
        }
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", id, personId,
                alias.strip());
    }

    /** Refuse a new person whose name or contact is already in use, as {@link #addPerson} would. */
    public synchronized void checkNewPerson(String id, String name, String contact) throws InvalidSheetException {
        if (nameTaken(id, name, -1) || treeTaken(id, name)) {
            throw new InvalidSheetException("The name is already in use on this sheet.");
        }
        if (contactTaken(id, contact, -1)) {
            throw new InvalidSheetException("The contact is already in use on this sheet.");
        }
    }

    /**
     * Refuse changing a person to this name and contact, as {@link #updatePerson} would (without the version check);
     * refused also when the sheet has no such person.
     */
    public synchronized void checkEditPerson(String id, long personId, String name, String contact)
            throws InvalidSheetException {
        if (!hasPerson(id, personId)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (nameTaken(id, name, personId)) {
            throw new InvalidSheetException("The name is already in use on this sheet.");
        }
        java.util.Set<String> tree = treeNames(id);
        if (tree.contains(name.strip().toLowerCase(java.util.Locale.ROOT))) {
            throw new InvalidSheetException("The name is already in use on a sheet of this sheet's tree.");
        }
        for (String alias : jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ?",
                String.class, id, personId)) {
            if (tree.contains(alias.strip().toLowerCase(java.util.Locale.ROOT))) {
                throw new InvalidSheetException("The alias " + alias.strip()
                        + " is already in use on a sheet of this sheet's tree.");
            }
        }
        if (contactTaken(id, contact, personId)) {
            throw new InvalidSheetException("The contact is already in use on this sheet.");
        }
    }

    /** Add a person to the sheet; refused when the name is already in use on the sheet. */
    public synchronized void addPerson(String id, String name, String grade, Integer terms, String contact)
            throws InvalidSheetException {
        checkNewPerson(id, name, contact);
        jdbc.update("INSERT INTO person (sheet_id, name, grade, terms_days, contact, list_pos) VALUES (?, ?, ?, ?, ?, ?)",
                id, name, grade, terms, contact, nextListPos(id));
        // The first grade a person is given applies from the beginning of time.
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) "
                + "SELECT sheet_id, id, grade, NULL FROM person WHERE sheet_id = ? AND id = "
                + "(SELECT MAX(id) FROM person WHERE sheet_id = ?)", id, id);
    }

    /** The list position after every person on the sheet: where a new person goes. */
    private long nextListPos(String id) {
        Long max = jdbc.queryForObject("SELECT MAX(list_pos) FROM person WHERE sheet_id = ?", Long.class, id);
        return max == null ? 1 : max + 1;
    }

    /**
     * Swap the person with the one above ({@code up}) or below them in the list. Returns their new position
     * (counting from 1); refused when the person is not on the sheet or is already at the top (up) or bottom
     * (down), and nothing changes.
     */
    public synchronized int movePerson(String id, long personId, boolean up) throws InvalidSheetException {
        List<long[]> order = jdbc.query("SELECT id, list_pos FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
                (rs, n) -> new long[] { rs.getLong(1), rs.getLong(2) }, id);
        int at = -1;
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i)[0] == personId) {
                at = i;
            }
        }
        if (at < 0) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        int to = up ? at - 1 : at + 1;
        if (to < 0) {
            throw new InvalidSheetException("The person is at the top of the list and cannot move up.");
        }
        if (to >= order.size()) {
            throw new InvalidSheetException("The person is at the bottom of the list and cannot move down.");
        }
        // positions are renumbered 1..n in list order, with the two swapped, so ties never blur the order
        long[] other = order.get(to);
        order.set(to, order.get(at));
        order.set(at, other);
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i)[1] != i + 1) {
                jdbc.update("UPDATE person SET list_pos = ? WHERE id = ? AND sheet_id = ?", i + 1, order.get(i)[0],
                        id);
            }
        }
        return to + 1;
    }

    /** Whether another person on the sheet (not {@code exceptId}) has the contact; a null contact is never taken. */
    private boolean contactTaken(String id, String contact, long exceptId) {
        if (contact == null) {
            return false;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, id, contact, exceptId);
        return n != null && n > 0;
    }

    /** A person's contact; null when they have none or there is no such person. */
    public String personContact(String id, long personId) {
        List<String> c = jdbc.query("SELECT contact FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getString("contact"), personId, id);
        return c.isEmpty() ? null : c.get(0);
    }

    /** A person's own terms (whole days); null when they have none or there is no such person. */
    public Integer personTerms(String id, long personId) {
        List<Integer> t = jdbc.query("SELECT terms_days FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> (Integer) rs.getObject("terms_days", Integer.class), personId, id);
        return t.isEmpty() ? null : t.get(0);
    }

    /** Each person's dated own terms on the sheet, by from-date (a null value: no own terms from that date). */
    private Map<Long, NavigableMap<LocalDate, Integer>> datedTerms(String id) {
        Map<Long, NavigableMap<LocalDate, Integer>> terms = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, terms_days FROM person_terms WHERE sheet_id = ?", rs -> {
            terms.computeIfAbsent(rs.getLong("person_id"), k -> new TreeMap<>())
                    .put(rs.getDate("from_date").toLocalDate(), (Integer) rs.getObject("terms_days", Integer.class));
        }, id);
        return terms;
    }

    /**
     * A person's own terms in force on {@code date}: those with the latest from-date on or before it, else
     * {@code base} (their terms from the beginning of time); null = none.
     */
    static Integer termsOn(Integer base, NavigableMap<LocalDate, Integer> dated, LocalDate date) {
        if (dated == null || date == null) {
            return base;
        }
        Map.Entry<LocalDate, Integer> e = dated.floorEntry(date);
        return e == null ? base : e.getValue();
    }

    /** A person's own terms in force on {@code date}; null when none (or there is no such person). */
    public Integer personTermsOn(String id, long personId, LocalDate date) {
        return termsOn(personTerms(id, personId), datedTerms(id).get(personId), date);
    }

    /** A person's own terms in force on the sheet's today; null when none. */
    public Integer personTermsToday(String id, long personId) {
        return personTermsOn(id, personId, today(id));
    }

    /** All a person's recorded own terms (from the beginning of time, then by from-date), to tell a change. */
    public String personTermsRecord(String id, long personId) {
        return personTerms(id, personId) + " " + datedTerms(id).get(personId);
    }

    /** Each person's grades on the sheet, by from-date ({@link LocalDate#MIN} = from the beginning of time). */
    private Map<Long, NavigableMap<LocalDate, String>> grades(String id) {
        Map<Long, NavigableMap<LocalDate, String>> grades = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ?", rs -> {
            Date from = rs.getDate("from_date");
            grades.computeIfAbsent(rs.getLong("person_id"), k -> new TreeMap<>())
                    .put(from == null ? LocalDate.MIN : from.toLocalDate(), rs.getString("grade"));
        }, id);
        return grades;
    }

    /** The grade in force on {@code date}: the one with the latest from-date on or before it; null when none. */
    static String gradeOn(NavigableMap<LocalDate, String> grades, LocalDate date) {
        if (grades == null || date == null) {
            return null;
        }
        Map.Entry<LocalDate, String> e = grades.floorEntry(date);
        return e == null ? null : e.getValue();
    }

    /** The person's grade in force on the sheet's today. */
    public String gradeToday(String id, long personId) {
        return gradeOn(id, personId, today(id));
    }

    /** A person's grade in force on {@code date}; null when none. */
    private String gradeOn(String id, long personId, LocalDate date) {
        return gradeOn(grades(id).get(personId), date);
    }

    /**
     * Change a person on the sheet; false when the sheet has no such person. Refused when another
     * person on the sheet already has the name, or when {@code version} (the version the editor loaded;
     * null = unchecked) is no longer the person's version because someone else saved them since. The grade is
     * recorded from {@code from} (null = the sheet's today), replacing any grade recorded from that date and
     * keeping the others; a save leaving the grade as in force today, with no from-date, records nothing.
     * Returns the person's grade in force on the sheet's today after the save; null when there is no such person.
     */
    public synchronized String updatePerson(String id, long personId, String name, String grade, LocalDate from,
            Integer terms, String contact, Long version) throws InvalidSheetException {
        return updatePerson(id, personId, name, grade, from, terms, null, contact, version);
    }

    /**
     * {@link #updatePerson(String, long, String, String, LocalDate, Integer, String, Long)} with the terms dated:
     * with {@code termsFrom} the terms are recorded from that date (replacing any recorded from it, keeping the
     * others); without, they are the person's terms from the beginning of time (the dated ones kept), except that a
     * save leaving the terms as in force today records nothing.
     */
    public synchronized String updatePerson(String id, long personId, String name, String grade, LocalDate from,
            Integer terms, LocalDate termsFrom, String contact, Long version) throws InvalidSheetException {
        List<Long> current = jdbc.queryForList("SELECT version FROM person WHERE id = ? AND sheet_id = ?",
                Long.class, personId, id);
        if (current.isEmpty()) {
            return null;
        }
        if (version != null && !version.equals(current.get(0))) {
            throw new PersonConflictException();
        }
        checkGradeForEdit(id, personId, grade, from);
        if (nameTaken(id, name, personId)) {
            throw new InvalidSheetException("The name is already in use on this sheet.");
        }
        java.util.Set<String> tree = treeNames(id);
        if (tree.contains(name.strip().toLowerCase(java.util.Locale.ROOT))) {
            throw new InvalidSheetException("The name is already in use on a sheet of this sheet's tree.");
        }
        for (String alias : jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ?",
                String.class, id, personId)) {
            if (tree.contains(alias.strip().toLowerCase(java.util.Locale.ROOT))) {
                throw new InvalidSheetException("The alias " + alias.strip()
                        + " is already in use on a sheet of this sheet's tree.");
            }
        }
        if (contactTaken(id, contact, personId)) {
            throw new InvalidSheetException("The contact is already in use on this sheet.");
        }
        LocalDate today = today(id);
        Integer baseTerms = personTerms(id, personId);
        if (termsFrom == null && !java.util.Objects.equals(terms, personTermsOn(id, personId, today))) {
            baseTerms = terms;
        }
        if (jdbc.update("UPDATE person SET name = ?, terms_days = ?, contact = ?, version = version + 1 "
                + "WHERE id = ? AND sheet_id = ? AND version = ?",
                name, baseTerms, contact, personId, id, current.get(0)) != 1) {
            throw new PersonConflictException();
        }
        if (termsFrom != null) {
            jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ? AND from_date = ?", id,
                    personId, Date.valueOf(termsFrom));
            jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms_days) VALUES (?, ?, ?, ?)",
                    id, personId, Date.valueOf(termsFrom), terms);
        }
        if (from != null || !grade.equals(gradeOn(id, personId, today))) {
            Date fromDate = Date.valueOf(from == null ? today : from);
            jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ? AND from_date = ?", id,
                    personId, fromDate);
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) VALUES (?, ?, ?, ?)", id,
                    personId, grade, fromDate);
        }
        return gradeOn(id, personId, today);
    }

    /**
     * Make every grade record of the person on {@code from} the grade {@code into} (whatever its from-date), so
     * all their claims use {@code into} from then on; records of other grades are kept.
     */
    public synchronized void regradeRecords(String id, long personId, String from, String into) {
        jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ? AND grade = ?", into, id,
                personId, from);
    }

    /** Whether a person on the sheet has a retirement date set. */
    public boolean isRetired(String id, long personId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ? AND retired_from IS NOT NULL",
                Integer.class, personId, id);
        return n != null && n > 0;
    }

    /**
     * Merge a person into another on the sheet. The merged person's claims move to the other (numbers and dates
     * kept, listed after the other's claims in the order they were added, each keeping any figure a statement
     * bound); their name and aliases become the other's aliases; their patrons are added to the other's (not
     * the other themselves, no repeats) and anyone naming them as patron names the other instead (no repeats);
     * their pool memberships move to the other (shares added when the other is already a member) and so do
     * their closed-period totals. The other's statement count becomes their own plus the merged person's; the other's
     * last statement stays theirs (or, having none, becomes the merged person's). Their holds, watchers and contact
     * are dropped, and they leave the
     * sheet.
     */
    public synchronized void mergePerson(String id, long fromId, long intoId) {
        // claims: listed after the other's (as newer), in the order they were added
        List<Long> moved = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "ORDER BY COALESCE(list_key, id), id", Long.class, id, fromId);
        for (Long claimId : moved) {
            jdbc.update("UPDATE claim SET person_id = ?, list_key = ? WHERE id = ? AND sheet_id = ?", intoId,
                    nextListKey(), claimId, id);
        }
        // name and aliases
        String name = personName(id, fromId);
        List<String> aliases = jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? "
                + "AND person_id = ? ORDER BY id", String.class, id, fromId);
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", id, intoId,
                name.strip());
        for (String alias : aliases) {
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", id, intoId, alias);
        }
        // patrons of the merged person go to the other
        List<Long> patrons = jdbc.queryForList("SELECT patron_id FROM person_patron WHERE person_id = ? ORDER BY named_seq",
                Long.class, fromId);
        jdbc.update("DELETE FROM person_patron WHERE person_id = ?", fromId);
        for (Long patron : patrons) {
            addPatronIfNew(id, intoId, patron);
        }
        // anyone naming the merged person names the other instead
        // (keeping the place in the order they named their patrons)
        List<Long> named = jdbc.queryForList("SELECT person_id FROM person_patron WHERE patron_id = ?", Long.class,
                fromId);
        for (Long person : named) {
            Integer has = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM person_patron WHERE person_id = ? AND patron_id = ?", Integer.class,
                    person, intoId);
            if (person == intoId || (has != null && has > 0)) {
                jdbc.update("DELETE FROM person_patron WHERE person_id = ? AND patron_id = ?", person, fromId);
            } else {
                jdbc.update("UPDATE person_patron SET patron_id = ? WHERE person_id = ? AND patron_id = ?", intoId,
                        person, fromId);
            }
        }
        // pool memberships
        for (Map<String, Object> rs : jdbc.queryForList(
                "SELECT pool_name, share, seq FROM pool_member WHERE sheet_id = ? AND person_id = ? ORDER BY seq", id,
                fromId)) {
            String pool = (String) rs.get("pool_name");
            BigDecimal share = (BigDecimal) rs.get("share");
            if (jdbc.update("UPDATE pool_member SET share = share + ? WHERE sheet_id = ? AND pool_name = ? "
                    + "AND person_id = ?", share, id, pool, intoId) == 0) {
                // the membership moves to the other in its place (its order in the pool kept)
                long seq = ((Number) rs.get("seq")).longValue();
                jdbc.update("INSERT INTO pool_member (sheet_id, pool_name, person_id, seq, share) "
                        + "VALUES (?, ?, ?, ?, ?)", id, pool, intoId, seq, share);
            }
        }
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", id, fromId);
        mergeCrews(id, fromId, intoId);
        // closed-period totals follow the claims
        for (Map<String, Object> rs : jdbc.queryForList(
                "SELECT period_name, total, carried FROM period_person_total WHERE sheet_id = ? AND person_id = ?",
                id, fromId)) {
            String period = (String) rs.get("period_name");
            BigDecimal total = (BigDecimal) rs.get("total");
            BigDecimal carried = (BigDecimal) rs.get("carried");
            if (jdbc.update("UPDATE period_person_total SET total = total + ?, carried = carried + ? "
                    + "WHERE sheet_id = ? AND period_name = ? AND person_id = ?", total, carried, id, period,
                    intoId) == 0) {
                jdbc.update("INSERT INTO period_person_total (sheet_id, period_name, person_id, total, carried) "
                        + "VALUES (?, ?, ?, ?, ?)", id, period, intoId, total, carried);
            }
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND person_id = ?", id, fromId);
        for (Map<String, Object> rs : jdbc.queryForList(
                "SELECT period_name, amount FROM person_opening WHERE sheet_id = ? AND person_id = ?", id, fromId)) {
            addOpening(id, intoId, (String) rs.get("period_name"), (BigDecimal) rs.get("amount"));
        }
        jdbc.update("DELETE FROM person_opening WHERE sheet_id = ? AND person_id = ?", id, fromId);
        // statements: the other's count becomes their own plus the merged person's; the merged person's
        // statements come before the other's in the history, so the other's last statement stays theirs
        // (or, having none, becomes the merged person's)
        Map<String, Object> fromRow = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date "
                + "FROM person WHERE id = ? AND sheet_id = ?", fromId, id);
        int fromCount = ((Number) fromRow.get("STATEMENT_COUNT")).intValue();
        if (fromCount > 0) {
            Integer intoCount = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                    Integer.class, intoId, id);
            jdbc.update("UPDATE person_statement SET seq = -(seq + ?) WHERE sheet_id = ? AND person_id = ?",
                    fromCount, id, intoId);
            jdbc.update("UPDATE person_statement SET seq = -seq WHERE sheet_id = ? AND person_id = ?", id, intoId);
            jdbc.update("UPDATE person_statement SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, id,
                    fromId);
            if (intoCount == null || intoCount == 0) {
                jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? "
                        + "WHERE id = ? AND sheet_id = ?", fromCount, fromRow.get("STATED_TOTAL"),
                        fromRow.get("STATEMENT_DATE"), intoId, id);
            } else {
                jdbc.update("UPDATE person SET statement_count = statement_count + ? WHERE id = ? AND sheet_id = ?",
                        fromCount, intoId, id);
            }
        }
        // dropped with the person
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ?", id, fromId);
        // their claim shares are dropped, as are the other's shares of claims now their own
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ?", id, fromId);
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ? AND claim_id IN "
                + "(SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?)", id, intoId, id, intoId);
        // their plans move to the other
        jdbc.update("UPDATE person_plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, id, fromId);
        jdbc.update("DELETE FROM person WHERE id = ? AND sheet_id = ?", fromId, id);
    }

    /**
     * Merge a person into another as a steward's merge (see {@link #mergePerson}), keeping what an undo of it needs:
     * the merged person's row, dated grades and terms, the claims that came from them and the aliases that went to
     * the other, with the sheet's today and the steward who merged.
     */
    public synchronized void mergePersonUndoable(String id, long fromId, long intoId, String by) {
        jdbc.update("INSERT INTO person_merge (sheet_id, from_id, into_id, merged_on, merged_by) VALUES (?, ?, ?, ?, ?)",
                id, fromId, intoId, Date.valueOf(today(id)), by);
        long mergeId = jdbc.queryForObject("SELECT MAX(id) FROM person_merge WHERE sheet_id = ?", Long.class, id);
        stashRows("PERSON", "MERGE_PERSON", "\"ID\" = ? AND \"SHEET_ID\" = ?", mergeId, fromId, id);
        stashRows("PERSON_GRADE", "MERGE_PERSON_GRADE", "\"PERSON_ID\" = ? AND \"SHEET_ID\" = ?", mergeId, fromId, id);
        stashRows("PERSON_TERMS", "MERGE_PERSON_TERMS", "\"PERSON_ID\" = ? AND \"SHEET_ID\" = ?", mergeId, fromId, id);
        jdbc.update("INSERT INTO person_merge_claim (merge_id, claim_id, list_key) SELECT ?, id, list_key FROM claim "
                + "WHERE sheet_id = ? AND person_id = ?", mergeId, id, fromId);
        Long maxAlias = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM person_alias", Long.class);
        mergePerson(id, fromId, intoId);
        // the first alias the other gained is the merged person's name; the rest are their own aliases
        List<Map<String, Object>> gained = jdbc.queryForList("SELECT id, alias FROM person_alias WHERE sheet_id = ? "
                + "AND person_id = ? AND id > ? ORDER BY id", id, intoId, maxAlias);
        for (int i = 0; i < gained.size(); i++) {
            jdbc.update("INSERT INTO person_merge_alias (merge_id, alias_id, alias, own) VALUES (?, ?, ?, ?)", mergeId,
                    gained.get(i).get("ID"), gained.get(i).get("ALIAS"), i > 0);
        }
    }

    /** Copy the rows of a table matching {@code where} into its keeping table, under the merge. */
    private void stashRows(String table, String kept, String where, long mergeId, Object... args) {
        String names = String.join(", ", keptColumns(kept).stream().map(c -> "\"" + c + "\"").toList());
        List<Object> all = new ArrayList<>();
        all.add(mergeId);
        all.addAll(List.of(args));
        jdbc.update("INSERT INTO \"" + kept + "\" (" + names + ", \"MERGE_ID\") SELECT " + names + ", ? FROM \""
                + table + "\" WHERE " + where, all.toArray());
    }

    /** Copy a merge's kept rows back into their table. */
    private void unstashRows(String table, String kept, long mergeId) {
        String names = String.join(", ", keptColumns(kept).stream().map(c -> "\"" + c + "\"").toList());
        jdbc.update("INSERT INTO \"" + table + "\" (" + names + ") SELECT " + names + " FROM \"" + kept
                + "\" WHERE \"MERGE_ID\" = ?", mergeId);
    }

    /** The columns a keeping table holds of its table (all but the merge id). */
    private List<String> keptColumns(String kept) {
        return jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' "
                + "AND TABLE_NAME = ? AND COLUMN_NAME <> 'MERGE_ID' ORDER BY ORDINAL_POSITION", String.class, kept);
    }

    /** A steward's merge kept for undoing: who was merged, on which sheet-today, by whom, and whether it is undone. */
    public record KeptMerge(long mergeId, long fromId, LocalDate mergedOn, String mergedBy, boolean undone) {
    }

    /** The last steward's merge into a person on the sheet; null when there is none. */
    public KeptMerge lastMergeInto(String id, long intoId) {
        List<KeptMerge> m = jdbc.query("SELECT id, from_id, merged_on, merged_by, undone FROM person_merge "
                + "WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC LIMIT 1", (rs, n) -> new KeptMerge(rs.getLong(1),
                        rs.getLong(2), rs.getDate(3).toLocalDate(), rs.getString(4), rs.getBoolean(5)), id, intoId);
        return m.isEmpty() ? null : m.get(0);
    }

    /**
     * Undo a kept merge into a person: the merged person is back (same id, at the end of the list) with their grades
     * and terms, the claims that came from them (as they are now, listed as they were) and their own aliases, which
     * leave the other's (as does their name). Everything else the merge changed stays.
     */
    public synchronized void undoMerge(String id, long intoId, KeptMerge merge) {
        long mergeId = merge.mergeId();
        long fromId = merge.fromId();
        unstashRows("PERSON", "MERGE_PERSON", mergeId);
        Long max = jdbc.queryForObject("SELECT MAX(list_pos) FROM person WHERE sheet_id = ?", Long.class, id);
        jdbc.update("UPDATE person SET list_pos = ? WHERE id = ? AND sheet_id = ?", (max == null ? 0 : max) + 1,
                fromId, id);
        unstashRows("PERSON_GRADE", "MERGE_PERSON_GRADE", mergeId);
        unstashRows("PERSON_TERMS", "MERGE_PERSON_TERMS", mergeId);
        for (Map<String, Object> c : jdbc.queryForList("SELECT claim_id, list_key FROM person_merge_claim "
                + "WHERE merge_id = ?", mergeId)) {
            jdbc.update("UPDATE claim SET person_id = ?, list_key = ? WHERE id = ? AND sheet_id = ? AND person_id = ?",
                    fromId, c.get("LIST_KEY"), c.get("CLAIM_ID"), id, intoId);
        }
        for (Map<String, Object> a : jdbc.queryForList("SELECT alias_id, alias, own FROM person_merge_alias "
                + "WHERE merge_id = ? ORDER BY alias_id", mergeId)) {
            jdbc.update("DELETE FROM person_alias WHERE id = ? AND sheet_id = ? AND person_id = ?", a.get("ALIAS_ID"),
                    id, intoId);
            if (Boolean.TRUE.equals(a.get("OWN"))) {
                jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", id, fromId,
                        a.get("ALIAS"));
            }
        }
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", mergeId);
    }

    /**
     * Transfer a person to another sheet. When their name or one of their aliases is already in use there (case and
     * surrounding spaces ignored) by one person, they are merged into that person on arrival, exactly as
     * {@link #mergePerson} does, and that person's name is returned (null otherwise). Refused, changing nothing, when
     * those names match more than one person there, the matching person is retired, or (when not merging) their
     * contact is already in use on the other sheet. They arrive there with every grade they were given (and its
     * from-date), their terms, contact, aliases, and their claims with their status, dates, notes, tags, frozen
     * figures, logs and comments, and their statements (count, last statement and history; each claim keeps any
     * figure a statement bound it to); a claim's reference is not carried. Each claim that had a number takes the other sheet's next number, in the
     * order the claims were opened (by the sheet's today when each was opened, then by the order they were added).
     * The person then leaves this sheet entirely: patron links, pool memberships, plans, watches, holds and
     * statements are dropped.
     */
    /**
     * The sheet the person named {@code name} on this sheet (case and surrounding spaces ignored) was transferred
     * from; null when there is no such person or they were not transferred in.
     */
    public synchronized String originOf(String id, String name) {
        List<String> o = jdbc.queryForList("SELECT origin FROM person WHERE sheet_id = ? AND origin IS NOT NULL "
                + "AND LOWER(TRIM(name)) = ? ORDER BY id DESC", String.class, id,
                name.strip().toLowerCase(java.util.Locale.ROOT));
        return o.isEmpty() ? null : o.get(0);
    }

    /**
     * The sheet the person was transferred from, when a transfer brought them to this sheet on the sheet's today;
     * null otherwise (not on the sheet, not transferred in, or arrived on another day).
     */
    public synchronized String arrivedToday(String id, long personId) {
        List<Map<String, Object>> r = jdbc.queryForList("SELECT origin, arrived_on FROM person WHERE id = ? "
                + "AND sheet_id = ?", personId, id);
        if (r.isEmpty() || r.get(0).get("ORIGIN") == null || r.get(0).get("ARRIVED_ON") == null) {
            return null;
        }
        LocalDate on = ((Date) r.get(0).get("ARRIVED_ON")).toLocalDate();
        return on.equals(today(id)) ? (String) r.get(0).get("ORIGIN") : null;
    }

    public synchronized String transferPerson(String id, long personId, String to) throws InvalidSheetException {
        String name = personName(id, personId);
        List<String> aliases = jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? "
                + "AND person_id = ? ORDER BY id", String.class, id, personId);
        // a person on the other sheet with the same name or alias (as names are compared) takes them in by merge
        Set<Long> matches = new java.util.LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        names.add(name);
        names.addAll(aliases);
        for (String n : names) {
            matches.addAll(jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(?) "
                    + "ORDER BY id", Long.class, to, n.strip()));
            matches.addAll(jdbc.queryForList("SELECT person_id FROM person_alias WHERE sheet_id = ? "
                    + "AND LOWER(TRIM(alias)) = LOWER(?) ORDER BY id", Long.class, to, n.strip()));
        }
        if (matches.size() > 1) {
            throw new InvalidSheetException("The name " + name.strip() + " matches more than one person on sheet "
                    + to + ".");
        }
        Long into = matches.isEmpty() ? null : matches.iterator().next();
        if (into != null && isRetired(to, into)) {
            throw new InvalidSheetException("A retired person cannot be merged.");
        }
        String contact = personContact(id, personId);
        if (into == null && contactTaken(to, contact, -1)) {
            throw new InvalidSheetException("The contact is already in use on sheet " + to + ".");
        }
        // the person, with their statements
        Map<String, Object> personSet = new HashMap<>();
        personSet.put("SHEET_ID", to);
        personSet.put("VERSION", 0L);
        personSet.put("LIST_POS", nextListPos(to));
        personSet.put("ORIGIN", id);
        personSet.put("ARRIVED_ON", Date.valueOf(today(to)));
        long newPerson = copyRow("PERSON", personId, personSet, to);
        for (String tag : tagList(jdbc.queryForObject("SELECT tags FROM person WHERE id = ?", String.class,
                newPerson))) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", to, tag);
        }
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) SELECT ?, ?, grade, from_date "
                + "FROM person_grade WHERE sheet_id = ? AND person_id = ?", to, newPerson, id, personId);
        // a grade added to this sheet only is added to the other sheet too, so the person keeps it there
        for (String g : jdbc.queryForList("SELECT DISTINCT grade FROM person_grade WHERE sheet_id = ? AND person_id = ?",
                String.class, to, newPerson)) {
            addGrade(to, g);
        }
        jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms_days) SELECT ?, ?, from_date, "
                + "terms_days FROM person_terms WHERE sheet_id = ? AND person_id = ?", to, newPerson, id, personId);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date) "
                + "SELECT ?, ?, seq, due_total, statement_date FROM person_statement WHERE sheet_id = ? "
                + "AND person_id = ?", to, newPerson, id, personId);
        for (String alias : aliases) {
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", to, newPerson,
                    alias);
        }
        // the claims, kept in their list order
        record Moved(long oldId, long newId, String number, LocalDate openedOn) {
        }
        List<Moved> moved = new ArrayList<>();
        List<Map<String, Object>> claims = jdbc.queryForList("SELECT id, number, tags FROM claim WHERE sheet_id = ? "
                + "AND person_id = ? ORDER BY COALESCE(list_key, id), id", id, personId);
        for (Map<String, Object> c : claims) {
            long claimId = ((Number) c.get("ID")).longValue();
            Map<String, Object> claimSet = new HashMap<>();
            claimSet.put("SHEET_ID", to);
            claimSet.put("PERSON_ID", newPerson);
            claimSet.put("NUMBER", null);
            claimSet.put("REF", null);
            claimSet.put("LOCKED_BY", null);
            claimSet.put("SETTLE_BATCH", null);
            claimSet.put("LIST_KEY", nextListKey());
            long newClaim = copyRow("CLAIM", claimId, claimSet, to);
            jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, user_name, log_date, due) "
                    + "SELECT ?, ?, status, user_name, log_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ? "
                    + "ORDER BY id", to, newClaim, id, claimId);
            jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, user_name, comment_date, text) "
                    + "SELECT ?, ?, user_name, comment_date, text FROM claim_comment WHERE sheet_id = ? "
                    + "AND claim_id = ? ORDER BY id", to, newClaim, id, claimId);
            jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) "
                    + "SELECT ?, ?, label, qty, unit FROM claim_line WHERE sheet_id = ? "
                    + "AND claim_id = ? ORDER BY id", to, newClaim, id, claimId);
            for (String tag : tagList((String) c.get("TAGS"))) {
                jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", to, tag);
            }
            List<Date> opened = jdbc.queryForList("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ? "
                    + "AND status = 'OPEN' ORDER BY id LIMIT 1", Date.class, id, claimId);
            moved.add(new Moved(claimId, newClaim, (String) c.get("NUMBER"),
                    opened.isEmpty() ? LocalDate.MAX : opened.get(0).toLocalDate()));
        }
        // numbered claims take the other sheet's next numbers, in the order they were opened
        moved.stream().filter(m -> m.number() != null)
                .sorted(java.util.Comparator.comparing(Moved::openedOn).thenComparingLong(Moved::oldId))
                .forEach(m -> jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?",
                        nextNumber(to, m.newId()), m.newId(), to));
        // the person leaves this sheet entirely
        jdbc.update("DELETE FROM person_patron WHERE person_id = ? OR patron_id = ?", personId, personId);
        jdbc.update("DELETE FROM pool_member WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND (person_id = ? OR claim_id IN "
                + "(SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?))", id, personId, id, personId);
        dropCrews(id, personId);
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_opening WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_hold WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_retirement WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_snapshot WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_grade WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_terms WHERE sheet_id = ? AND person_id = ?", id, personId);
        jdbc.update("DELETE FROM person_plan WHERE sheet_id = ? AND person_id = ?", id, personId);
        for (Moved m : moved) {
            jdbc.update("DELETE FROM claim_log WHERE sheet_id = ? AND claim_id = ?", id, m.oldId());
            jdbc.update("DELETE FROM claim_comment WHERE sheet_id = ? AND claim_id = ?", id, m.oldId());
            jdbc.update("DELETE FROM claim_line WHERE sheet_id = ? AND claim_id = ?", id, m.oldId());
            jdbc.update("DELETE FROM claim WHERE id = ? AND sheet_id = ?", m.oldId(), id);
        }
        jdbc.update("DELETE FROM person WHERE id = ? AND sheet_id = ?", personId, id);
        if (into == null) {
            return null;
        }
        mergePerson(to, newPerson, into);
        return personName(to, into);
    }

    /**
     * Clone the sheet {@code id} to the sheet {@code to}, which must never have been used: its today, settings,
     * roles, rates, holidays, void reasons, templates, people (grades, terms, contacts, aliases, tags, holds,
     * retirements, patrons), pools, periods (all open) and claims (status, frozen figures, dates, notes, logs).
     * Statements are not copied: no claim is bound and every statement count starts at 0. Numbered claims take the
     * clone's numbers afresh, in the order they were opened (by the sheet's today when each was opened, then by the
     * order they were added on the clone: person by person in list order). False, writing nothing, when
     * {@code to} is already used.
     */
    public synchronized boolean cloneSheet(String id, String to) {
        if (exists(to)) {
            return false;
        }
        // the sheet row: its today and settings; numbering, batches and archiving start afresh
        Map<String, java.util.function.Function<Map<String, Object>, Object>> sheetSet = new HashMap<>();
        sheetSet.put("ID", r -> to);
        sheetSet.put("LAST_NUMBER", r -> 0L);
        sheetSet.put("ARCHIVED", r -> false);
        sheetSet.put("SETTLE_BATCH", r -> 0);
        sheetSet.put("CLONED_FROM", r -> id);
        copyTable("SHEET", "ID", id, null, Set.of("CREATED_AT"), sheetSet, false);
        // the sheet-wide lists
        for (String table : List.of("SHEET_SETTING", "SHEET_PERMISSION", "SHEET_ROLE", "GRADE_RATE", "GRADE_TERMS", "SHEET_GRADE",
                "SHEET_HOLIDAY", "SHEET_VOID_REASON", "SHEET_NOTE", "CLAIM_TEMPLATE", "SHEET_TAG", "POOL", "POOL_SUB")) {
            copyTable(table, "SHEET_ID", id, to, Set.of(), Map.of(), false);
        }
        // the people, in list order, with a fresh start of their statements
        Map<String, java.util.function.Function<Map<String, Object>, Object>> personSet = new HashMap<>();
        personSet.put("VERSION", r -> 0L);
        personSet.put("STATEMENT_COUNT", r -> 0);
        personSet.put("STATED_TOTAL", r -> null);
        personSet.put("STATEMENT_DATE", r -> null);
        Map<Long, Long> people = copyTable("PERSON", "SHEET_ID", id, to, Set.of(), personSet, true,
                "list_pos, id");
        java.util.function.Function<Map<String, Object>, Object> person = r -> people
                .get(((Number) r.get("PERSON_ID")).longValue());
        copyTable("PERSON_GRADE", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), false);
        copyTable("PERSON_TERMS", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), false);
        copyTable("PERSON_ALIAS", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), true, "id");
        copyTable("PERSON_HOLD", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), true, "id");
        copyTable("PERSON_RETIREMENT", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), true, "id");
        copyTable("PERSON_PATRON", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person, "PATRON_ID",
                r -> people.get(((Number) r.get("PATRON_ID")).longValue())), false, "named_seq");
        copyTable("POOL_MEMBER", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), false, "seq");
        copyTable("CREW", "SHEET_ID", id, to, Set.of(), Map.of("LEAD_ID",
                r -> people.get(((Number) r.get("LEAD_ID")).longValue())), false, "seq");
        copyTable("CREW_MEMBER", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), false, "seq");
        copyTable("PERSON_PLAN", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), true, "id");
        copyTable("PERSON_OPENING", "SHEET_ID", id, to, Set.of(), Map.of("PERSON_ID", person), true, "id");
        // the periods, all open
        Map<String, java.util.function.Function<Map<String, Object>, Object>> periodSet = new HashMap<>();
        periodSet.put("CLOSED", r -> false);
        periodSet.put("CLOSED_TOTAL", r -> null);
        periodSet.put("SOFT_CLOSED", r -> false);
        periodSet.put("LOCKED", r -> false);
        copyTable("PERIOD", "SHEET_ID", id, to, Set.of(), periodSet, true, "id");
        // the claims, person by person in list order, each person's kept in their list order, unbound and unnumbered
        Map<String, java.util.function.Function<Map<String, Object>, Object>> claimSet = new HashMap<>();
        claimSet.put("PERSON_ID", person);
        claimSet.put("NUMBER", r -> null);
        claimSet.put("STATED", r -> false);
        claimSet.put("STATED_DUE", r -> null);
        claimSet.put("LOCKED_BY", r -> null);
        claimSet.put("SETTLE_BATCH", r -> null);
        claimSet.put("LIST_KEY", r -> nextListKey());
        Map<Long, Long> claims = copyTable("CLAIM", "SHEET_ID", id, to, Set.of(), claimSet, true,
                "(SELECT p.list_pos FROM person p WHERE p.id = person_id), person_id, COALESCE(list_key, id), id");
        java.util.function.Function<Map<String, Object>, Object> claim = r -> claims
                .get(((Number) r.get("CLAIM_ID")).longValue());
        copyTable("CLAIM_LOG", "SHEET_ID", id, to, Set.of(), Map.of("CLAIM_ID", claim), true, "id");
        copyTable("CLAIM_COMMENT", "SHEET_ID", id, to, Set.of(), Map.of("CLAIM_ID", claim), true, "id");
        copyTable("CLAIM_LINE", "SHEET_ID", id, to, Set.of(), Map.of("CLAIM_ID", claim), true, "id");
        // numbered claims take the clone's numbers afresh, in the order they were opened
        record Numbered(long newId, String number, LocalDate openedOn) {
        }
        List<Numbered> numbered = new ArrayList<>();
        jdbc.query("SELECT id, number FROM claim WHERE sheet_id = ? AND number IS NOT NULL", rs -> {
            long oldId = rs.getLong("id");
            List<Date> opened = jdbc.queryForList("SELECT log_date FROM claim_log WHERE sheet_id = ? "
                    + "AND claim_id = ? AND status = 'OPEN' ORDER BY id LIMIT 1", Date.class, id, oldId);
            numbered.add(new Numbered(claims.get(oldId), rs.getString("number"),
                    opened.isEmpty() ? LocalDate.MAX : opened.get(0).toLocalDate()));
        }, id);
        Map<String, String> renumbered = new HashMap<>();
        numbered.stream().sorted(java.util.Comparator.comparing(Numbered::openedOn)
                .thenComparingLong(Numbered::newId)).forEach(n -> {
                    String number = nextNumber(to, n.newId());
                    jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", number, n.newId(), to);
                    renumbered.put(n.number(), number);
                });
        // a correction, and a claim split off another, name the clone's number of that claim
        for (Map<String, Object> c : jdbc.queryForList("SELECT id, corrects, split_from FROM claim "
                + "WHERE sheet_id = ? AND (corrects IS NOT NULL OR split_from IS NOT NULL)", to)) {
            String corrects = (String) c.get("CORRECTS");
            String splitFrom = (String) c.get("SPLIT_FROM");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ? AND sheet_id = ?",
                    corrects == null ? null : renumbered.getOrDefault(corrects, corrects),
                    splitFrom == null ? null : renumbered.getOrDefault(splitFrom, splitFrom), c.get("ID"), to);
        }
        return true;
    }

    /**
     * Copy every row a sheet has in a table to the sheet {@code to} (null: the table is the sheet table, whose
     * {@code key} column the set gives), in {@code orderBy} order, every column kept but those skipped (left to
     * their default), those {@code set} works out from the row, and (when {@code newId}) the id. Returns the new
     * rows' ids by the old ones' (empty without {@code newId}).
     */
    private Map<Long, Long> copyTable(String table, String key, String id, String to, Set<String> skip,
            Map<String, java.util.function.Function<Map<String, Object>, Object>> set, boolean newId,
            String... orderBy) {
        List<String> cols = jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION", String.class, table);
        List<String> names = new ArrayList<>();
        for (String col : cols) {
            if (skip.contains(col) || (newId && "ID".equals(col))) {
                continue;
            }
            names.add(col);
        }
        String insert = "INSERT INTO \"" + table + "\" (" + String.join(", ", names.stream()
                .map(c -> "\"" + c + "\"").toList()) + ") VALUES ("
                + String.join(", ", names.stream().map(c -> "?").toList()) + ")";
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM \"" + table + "\" WHERE \"" + key
                + "\" = ?" + (orderBy.length == 0 ? "" : " ORDER BY " + orderBy[0]), id);
        Map<Long, Long> ids = new HashMap<>();
        for (Map<String, Object> row : rows) {
            List<Object> args = new ArrayList<>();
            for (String col : names) {
                if (set.containsKey(col)) {
                    args.add(set.get(col).apply(row));
                } else if (to != null && "SHEET_ID".equals(col)) {
                    args.add(to);
                } else {
                    args.add(row.get(col));
                }
            }
            if (newId) {
                org.springframework.jdbc.support.GeneratedKeyHolder keys =
                        new org.springframework.jdbc.support.GeneratedKeyHolder();
                jdbc.update(c -> {
                    java.sql.PreparedStatement ps = c.prepareStatement(insert, new String[] { "ID" });
                    for (int i = 0; i < args.size(); i++) {
                        ps.setObject(i + 1, args.get(i));
                    }
                    return ps;
                }, keys);
                ids.put(((Number) row.get("ID")).longValue(), keys.getKey().longValue());
            } else {
                jdbc.update(insert, args.toArray());
            }
        }
        return ids;
    }

    /**
     * Copy a row of a per-sheet table (by its id) as a new row, every column kept but its id and those given in
     * {@code set}; returns the new row's id (the highest on the sheet {@code into} it was copied to).
     */
    private long copyRow(String table, long rowId, Map<String, Object> set, String into) {
        List<String> cols = jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION", String.class, table);
        List<String> names = new ArrayList<>();
        List<String> values = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (String col : cols) {
            if ("ID".equals(col)) {
                continue;
            }
            names.add("\"" + col + "\"");
            if (set.containsKey(col)) {
                Object v = set.get(col);
                if (v == null) {
                    values.add("NULL");
                } else {
                    values.add("?");
                    args.add(v);
                }
            } else {
                values.add("\"" + col + "\"");
            }
        }
        args.add(rowId);
        jdbc.update("INSERT INTO \"" + table + "\" (" + String.join(", ", names) + ") SELECT "
                + String.join(", ", values) + " FROM \"" + table + "\" WHERE \"ID\" = ?", args.toArray());
        return jdbc.queryForObject("SELECT MAX(id) FROM \"" + table + "\" WHERE sheet_id = ?", Long.class, into);
    }

    /** A plan on the sheet, with the plan dates a claim was generated for (in the order made). */
    public record Plan(long id, long personId, BigDecimal amount, LocalDate start, int every, LocalDate end,
            List<LocalDate> made, Integer day, LocalDate pausedOn, List<LocalDate[]> pauses, List<String> changes,
            String targetSheet) {

        /** Whether this plan date is skipped: on or after a pause's day and before its resume day (or still paused). */
        public boolean skipped(LocalDate d) {
            if (pausedOn != null && !d.isBefore(pausedOn)) {
                return true;
            }
            for (LocalDate[] p : pauses) {
                if (!d.isBefore(p[0]) && d.isBefore(p[1])) {
                    return true;
                }
            }
            return false;
        }

        /**
         * The plan dates on or before {@code last}, in order: the start then every N days; or, for a monthly plan,
         * its day in every month from the start's month (a day beyond the month's length on its last day), dates
         * before the start left out.
         */
        public List<LocalDate> dates(LocalDate last) {
            List<LocalDate> out = new ArrayList<>();
            if (day != null) {
                for (java.time.YearMonth m = java.time.YearMonth.from(start); ; m = m.plusMonths(1)) {
                    LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                    if (d.isAfter(last)) {
                        break;
                    }
                    if (!d.isBefore(start)) {
                        out.add(d);
                    }
                }
            } else {
                for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) {
                    out.add(d);
                }
            }
            return out;
        }
    }

    /** The sheet's plans, in the order they were added. */
    public List<Plan> plans(String id) {
        return jdbc.query("SELECT id, person_id, amount, start_date, every_days, end_date, made_dates, month_day, paused_on, pauses, changes, target_sheet FROM person_plan"
                + " WHERE sheet_id = ? ORDER BY id", (rs, i) -> {
                    List<LocalDate> made = new ArrayList<>();
                    for (String d : rs.getString("made_dates").split(",")) {
                        if (!d.isBlank()) {
                            made.add(LocalDate.parse(d.strip()));
                        }
                    }
                    List<LocalDate[]> pauses = new ArrayList<>();
                    for (String r : rs.getString("pauses").split(",")) {
                        if (!r.isBlank()) {
                            String[] ends = r.strip().split("\\.\\.");
                            pauses.add(new LocalDate[] { LocalDate.parse(ends[0]), LocalDate.parse(ends[1]) });
                        }
                    }
                    List<String> changes = new ArrayList<>();
                    for (String c : rs.getString("changes").split(",")) {
                        if (!c.isBlank()) {
                            changes.add(c.strip());
                        }
                    }
                    java.sql.Date pausedOn = rs.getDate("paused_on");
                    return new Plan(rs.getLong("id"), rs.getLong("person_id"), rs.getBigDecimal("amount").setScale(2),
                            rs.getDate("start_date").toLocalDate(), rs.getInt("every_days"),
                            rs.getDate("end_date").toLocalDate(), made, (Integer) rs.getObject("month_day"),
                            pausedOn == null ? null : pausedOn.toLocalDate(), pauses, changes,
                            rs.getString("target_sheet"));
                }, id);
    }

    /** Add a plan to a person on the sheet; false (nothing changed) when there is no such person. */
    public synchronized boolean addPlan(String id, long personId, BigDecimal amount, LocalDate start, int every,
            Integer day, LocalDate end, String targetSheet) {
        return jdbc.update("INSERT INTO person_plan (sheet_id, person_id, amount, start_date, every_days, end_date, "
                + "month_day, target_sheet) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM person WHERE id = ? AND sheet_id = ?", id, amount,
                Date.valueOf(start), every, Date.valueOf(end), day, targetSheet, personId, id) == 1;
    }

    /** Whether {@code other} is a descendant of the sheet (a sheet naming it as parent, or theirs), as sheets stand now. */
    public boolean isDescendant(String id, String other) {
        JdbcTemplate db = live().jdbc;
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<String> p = db.queryForList("SELECT parent FROM PUBLIC.sheet WHERE id = ?", String.class, other);
        String parent = p.isEmpty() ? null : p.get(0);
        while (parent != null && seen.add(parent)) {
            if (parent.equals(id)) {
                return !other.equals(id);
            }
            p = db.queryForList("SELECT parent FROM PUBLIC.sheet WHERE id = ?", String.class, parent);
            parent = p.isEmpty() ? null : p.get(0);
        }
        return false;
    }

    /** The id of the first person on the sheet with exactly this name (ignoring case and surrounding spaces); null when none. */
    public Long personIdByExactName(String id, String name) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = LOWER(?) ORDER BY id",
                Long.class, id, name.strip());
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Pause a running plan from this day. */
    public synchronized void pausePlan(String id, long planId, LocalDate on) {
        jdbc.update("UPDATE person_plan SET paused_on = ? WHERE id = ? AND sheet_id = ?", Date.valueOf(on), planId, id);
    }

    /** Resume a paused plan on this day, keeping the finished pause (paused day..resumed day). */
    public synchronized void resumePlan(String id, long planId, LocalDate pausedOn, LocalDate on) {
        String range = pausedOn + ".." + on;
        jdbc.update("UPDATE person_plan SET paused_on = NULL, pauses = CASE WHEN pauses = '' THEN ? ELSE pauses || ',' || ? "
                + "END WHERE id = ? AND sheet_id = ?", range, range, planId, id);
    }

    /** Change a plan's amount on this day, keeping the change (day=amount) on its list of changes. */
    public synchronized void changePlanAmount(String id, long planId, BigDecimal amount, LocalDate on) {
        String change = on + "=" + amount.toPlainString();
        jdbc.update("UPDATE person_plan SET amount = ?, changes = CASE WHEN changes = '' THEN ? ELSE changes || ',' || ? "
                + "END WHERE id = ? AND sheet_id = ?", amount, change, change, planId, id);
    }

    /** Record that a claim on the sheet {@code id} was generated by the plan {@code planId}. */
    public synchronized void markClaimPlan(String id, long claimId, long planId) {
        jdbc.update("UPDATE claim SET plan_id = ? WHERE id = ? AND sheet_id = ?", planId, claimId, id);
    }

    /** A claim generated by a plan: the sheet it is on and its id. */
    public record PlanClaim(String sheetId, long claimId) {
    }

    /** The claims the plan generated that are still DRAFT (on whichever sheet they went to), oldest first. */
    public List<PlanClaim> draftPlanClaims(long planId) {
        return jdbc.query("SELECT sheet_id, id FROM claim WHERE plan_id = ? AND status = 'DRAFT' ORDER BY id",
                (rs, n) -> new PlanClaim(rs.getString(1), rs.getLong(2)), planId);
    }

    /** Record that a claim was generated for this plan date. */
    public synchronized void markPlanMade(String id, long planId, LocalDate date) {
        jdbc.update("UPDATE person_plan SET made_dates = CASE WHEN made_dates = '' THEN ? ELSE made_dates || ',' || ? "
                + "END WHERE id = ? AND sheet_id = ?", date.toString(), date.toString(), planId, id);
    }

    private void addPatronIfNew(String id, long personId, long patronId) {
        if (personId == patronId) {
            return;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_patron WHERE person_id = ? AND patron_id = ?",
                Integer.class, personId, patronId);
        if (n == null || n == 0) {
            jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)", id, personId,
                    patronId);
        }
    }
}
