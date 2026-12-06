package net.officefloor.hq.app.setting;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's settings: the role assigned to each user name and the clerk limit. */
@Repository
public class SettingsRepository {

    /** The role of any name the sheet assigns none to. */
    public static final String DEFAULT_ROLE = "clerk";

    /** The floor of a sheet that sets none, in cents. */
    public static final long DEFAULT_FLOOR = 100;

    /** The terms of a sheet that sets none, in days. */
    public static final int DEFAULT_TERMS = 14;

    /** The late percent of a sheet that sets none, in hundredths of a percent. */
    public static final long DEFAULT_LATE_PCT = 0;

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The roles the sheet assigns, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /**
     * The role the user acts in on the sheet: steward while a delegation of the steward role to them is in force
     * on the sheet's today, else their own role.
     */
    public String role(String sheetId, String user) {
        return delegator(sheetId, user) != null ? "steward" : ownRole(sheetId, user);
    }

    /** The user's own role on the sheet, leaving delegations aside: clerk unless assigned otherwise. */
    public String ownRole(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? DEFAULT_ROLE : found.get(0);
    }

    /**
     * The steward who delegated the steward role to the user by a delegation in force on the sheet's today (the
     * oldest such one); null when none is.
     */
    public String delegator(String sheetId, String user) {
        if (user == null || user.isEmpty()) return null;
        List<String> found = jdbc.queryForList("SELECT d.delegator FROM sheet_delegation d JOIN sheet s ON s.id = d.sheet_id"
                + " WHERE d.sheet_id = ? AND d.user_name = ? AND COALESCE(CAST(? AS DATE), s.today) BETWEEN d.from_date AND d.to_date ORDER BY d.id",
                String.class, sheetId, user, previewDate());
        return found.isEmpty() ? null : found.get(0);
    }

    /** Delegates the steward role to a user from a date to a date, both inclusive. */
    public void addDelegation(String sheetId, String user, java.time.LocalDate from, java.time.LocalDate to,
            String delegator) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, from_date, to_date, delegator) VALUES (?, ?, ?, ?, ?)",
                sheetId, user, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to), delegator);
    }

    /** The sheet's delegations of the steward role, oldest first. */
    public List<DelegationResponse> delegations(String sheetId) {
        return jdbc.query("SELECT user_name, from_date, to_date, delegator FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new DelegationResponse(rs.getString("user_name"), rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString(), rs.getString("delegator")),
                sheetId);
    }

    /** The role that may see every screen and figure but change nothing. */
    public static final String VIEWER = "viewer";

    /** The role that acts as a clerk but sees on the people list only their own crews' people and themselves. */
    public static final String RESTRICTED = "restricted";

    /** Whether the user is a viewer on the sheet: every change they ask for is refused. */
    public boolean isViewer(String sheetId, String user) {
        return VIEWER.equals(role(sheetId, user));
    }

    /** Assigns a role to a user name on the sheet, replacing the one it had. */
    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** The actions the permission matrix covers, in the order shown. */
    public static final List<String> PERMISSION_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    /** The roles allowed an action when the sheet's permission matrix leaves it blank. */
    public static String defaultRoles(String action) {
        return "reassign".equals(action) || "reopen".equals(action) ? "steward" : "clerk,steward";
    }

    /** The permission matrix as set, by action: each action set to its roles (comma separated); blank ones left out. */
    public java.util.Map<String, String> permissions(String sheetId) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        jdbc.query("SELECT action, roles FROM sheet_permission WHERE sheet_id = ?",
                rs -> {
                    out.put(rs.getString("action"), rs.getString("roles"));
                }, sheetId);
        return out;
    }

    /** Sets the roles allowed an action (blank: the standing rule). */
    public void setPermission(String sheetId, String action, String roles) {
        if (roles == null || roles.isEmpty()) {
            jdbc.update("DELETE FROM sheet_permission WHERE sheet_id = ? AND action = ?", sheetId, action);
        } else {
            jdbc.update("MERGE INTO sheet_permission (sheet_id, action, roles) KEY (sheet_id, action) VALUES (?, ?, ?)",
                    sheetId, action, roles);
        }
    }

    /** Whether the user's role on the sheet may take the action, by the sheet's permission matrix. */
    public boolean allowed(String sheetId, String user, String action) {
        List<String> found = jdbc.queryForList(
                "SELECT roles FROM sheet_permission WHERE sheet_id = ? AND action = ?", String.class, sheetId, action);
        String roles = found.isEmpty() ? defaultRoles(action) : found.get(0);
        String role = role(sheetId, user);
        if (RESTRICTED.equals(role)) role = DEFAULT_ROLE; // a restricted user acts as a clerk
        return java.util.Arrays.asList(roles.split(",")).contains(role);
    }

    /** The sheet's today; null when the sheet does not exist yet. */
    public java.time.LocalDate sheetToday(String sheetId) {
        return today(sheetId);
    }

    /** The sheet's today; null when the sheet does not exist yet. */
    private java.time.LocalDate today(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        // a read made at the screen's preview date reads the sheet's today as that date
        return found.isEmpty() ? null : net.officefloor.hq.app.history.PreviewView.orToday(found.get(0));
    }

    /**
     * The value of a dated key in force on a date: the one recorded with the latest from-date on or before it.
     * An empty list when none is recorded on or before it; else one element (null when the value is none).
     */
    private List<Long> valueOn(String sheetId, String key, java.time.LocalDate date) {
        if (date == null) return List.of();
        return jdbc.query("SELECT value_num FROM setting_value WHERE sheet_id = ? AND setting_key = ? AND from_date <= ?"
                + " ORDER BY from_date DESC LIMIT 1", (rs, i) -> {
                    long v = rs.getLong(1);
                    return rs.wasNull() ? null : v;
                }, sheetId, key, java.sql.Date.valueOf(date));
    }

    private Long valueOrNone(String sheetId, String key, java.time.LocalDate date) {
        List<Long> found = valueOn(sheetId, key, date);
        return found.isEmpty() ? null : found.get(0);
    }

    private long valueOrStart(String sheetId, String key, java.time.LocalDate date, long start) {
        Long found = valueOrNone(sheetId, key, date);
        return found == null ? start : found;
    }

    /** Records a dated key's value from a date, replacing a value already recorded from that date. */
    private void record(String sheetId, String key, java.time.LocalDate from, Long value) {
        jdbc.update("MERGE INTO setting_value (sheet_id, setting_key, from_date, value_num) KEY (sheet_id, setting_key, from_date)"
                + " VALUES (?, ?, ?, ?)", sheetId, key, java.sql.Date.valueOf(from), value);
        version(sheetId, key, from, value);
    }

    /** The settings versioned together as the sheet's policy. */
    public static final java.util.Set<String> POLICY_KEYS =
            java.util.Set.of("rounding", "floor", "cap", "terms", "late-pct", "clerk-limit");

    /** Records a new policy version: a change to a policy setting from a date (null: none, in force always). */
    private void version(String sheetId, String key, java.time.LocalDate from, Long value) {
        if (!POLICY_KEYS.contains(key)) return;
        jdbc.update("INSERT INTO policy_version (sheet_id, setting_key, from_date, value_text) VALUES (?, ?, ?, ?)",
                sheetId, key, from == null ? null : java.sql.Date.valueOf(from), policyValueText(key, value));
    }

    /** A policy setting's value as shown: money for amounts and percents, days for terms, the rounding mode. */
    static String policyValueText(String key, Long value) {
        if (value == null) return "";
        return switch (key) {
            case "terms" -> String.valueOf(value);
            case "rounding" -> roundingText(value);
            default -> money(value);
        };
    }

    /** A policy version: its number (from 1), its from-date ("" for none), the setting it changed and its value. */
    public record PolicyVersion(int version, String from, String key, String value) {
    }

    /** The date of each of the sheet's claims. */
    public List<java.time.LocalDate> claimDates(String sheetId) {
        return jdbc.query("SELECT claim_date FROM claim WHERE sheet_id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
    }

    /** The sheet's policy versions, version 1 first. */
    public List<PolicyVersion> policyVersionList(String sheetId) {
        List<PolicyVersion> out = new java.util.ArrayList<>();
        jdbc.query("SELECT from_date, setting_key, value_text FROM policy_version WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    java.sql.Date from = rs.getDate(1);
                    out.add(new PolicyVersion(out.size() + 1, from == null ? "" : from.toLocalDate().toString(),
                            rs.getString(2), rs.getString(3)));
                }, sheetId);
        return out;
    }

    /** The from-date (yyyy-mm-dd; "" for none) of each of the sheet's policy versions, version 1 first. */
    public List<String> policyVersions(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> rs.getDate(1) == null ? "" : rs.getDate(1).toLocalDate().toString(), sheetId);
    }

    /** The policy version in force on a date: the number of versions whose from-date is on or before it (none: always). */
    public static int policyVersionOn(List<String> versions, java.time.LocalDate date) {
        int n = 0;
        for (String from : versions) {
            if (from == null || from.isEmpty() || !java.time.LocalDate.parse(from).isAfter(date)) n++;
        }
        return n;
    }

    /** A recorded value of a dated key: from its from-date (yyyy-mm-dd), its value (null: none). */
    public record Dated(String from, Long value) implements java.io.Serializable {
    }

    /** Every value recorded for the sheet's dated keys, by key, oldest from-date first. */
    public java.util.Map<String, List<Dated>> history(String sheetId) {
        java.util.Map<String, List<Dated>> out = new java.util.TreeMap<>();
        jdbc.query("SELECT setting_key, from_date, value_num FROM setting_value WHERE sheet_id = ?"
                + " ORDER BY setting_key, from_date", rs -> {
                    long v = rs.getLong("value_num");
                    Long value = rs.wasNull() ? null : v;
                    out.computeIfAbsent(rs.getString("setting_key"), k -> new java.util.ArrayList<>())
                            .add(new Dated(rs.getDate("from_date").toLocalDate().toString(), value));
                }, sheetId);
        return out;
    }

    /** The sheet's clerk limit in cents in force on its today; null when there is none. */
    public Long clerkLimit(String sheetId) {
        return valueOrNone(sheetId, "clerk-limit", today(sheetId));
    }

    /** A grade's own clerk limit in cents in force on a date; null when it has none then. */
    public Long gradeClerkLimit(String sheetId, String grade, java.time.LocalDate date) {
        return valueOrNone(sheetId, "clerk-limit-" + grade, date);
    }

    /**
     * The clerk limit in force for a claim of a grade dated {@code date}: the grade's own in force then when one
     * is set, else the sheet's then; null when neither is.
     */
    public Long clerkLimitFor(String sheetId, String grade, java.time.LocalDate date) {
        Long own = grade == null ? null : gradeClerkLimit(sheetId, grade, date);
        return own != null ? own : valueOrNone(sheetId, "clerk-limit", date);
    }

    /** The clerk limit each grade has of its own in force on the sheet's today, in cents, by grade (none left out). */
    public java.util.Map<String, Long> gradeClerkLimits(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        java.util.Map<String, Long> found = new java.util.TreeMap<>();
        for (String g : grades(sheetId)) {
            Long cents = valueOrNone(sheetId, "clerk-limit-" + g, today);
            if (cents != null) found.put(g, cents);
        }
        return found;
    }

    /** Records a grade's own clerk limit in cents (null: none, the sheet's applies) from a date. */
    public void setGradeClerkLimit(String sheetId, String grade, java.time.LocalDate from, Long cents) {
        record(sheetId, "clerk-limit-" + grade, from, cents);
    }

    /** Records the sheet's clerk limit in cents (null: no limit) from a date. */
    public void setClerkLimit(String sheetId, java.time.LocalDate from, Long cents) {
        record(sheetId, "clerk-limit", from, cents);
    }

    /** The sheet's proof threshold in cents in force on its today; null when there is none. */
    public Long proofThreshold(String sheetId) {
        return valueOrNone(sheetId, "proof-threshold", today(sheetId));
    }

    /**
     * The sheet's proof threshold in cents in force on a date: a claim of that date whose due is above it cannot
     * be settled or approved while it has no proofs; null when there is none.
     */
    public Long proofThreshold(String sheetId, java.time.LocalDate date) {
        return valueOrNone(sheetId, "proof-threshold", date);
    }

    /** A grade's own proof threshold in cents in force on a date; null when it has none then. */
    public Long gradeProofThreshold(String sheetId, String grade, java.time.LocalDate date) {
        return valueOrNone(sheetId, "proof-threshold-" + grade, date);
    }

    /**
     * The proof threshold in force for a claim of a grade dated {@code date}: the grade's own in force then when
     * one is set, else the sheet's then; null when neither is.
     */
    public Long proofThresholdFor(String sheetId, String grade, java.time.LocalDate date) {
        Long own = grade == null ? null : gradeProofThreshold(sheetId, grade, date);
        return own != null ? own : proofThreshold(sheetId, date);
    }

    /** The proof threshold each grade has of its own in force on the sheet's today, in cents, by grade (none left out). */
    public java.util.Map<String, Long> gradeProofThresholds(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        java.util.Map<String, Long> found = new java.util.TreeMap<>();
        for (String g : grades(sheetId)) {
            Long cents = valueOrNone(sheetId, "proof-threshold-" + g, today);
            if (cents != null) found.put(g, cents);
        }
        return found;
    }

    /** Records a grade's own proof threshold in cents (null: none, the sheet's applies) from a date. */
    public void setGradeProofThreshold(String sheetId, String grade, java.time.LocalDate from, Long cents) {
        record(sheetId, "proof-threshold-" + grade, from, cents);
    }

    /** Records the sheet's proof threshold in cents (null: none) from a date. */
    public void setProofThreshold(String sheetId, java.time.LocalDate from, Long cents) {
        record(sheetId, "proof-threshold", from, cents);
    }

    /** The sheet's note threshold in cents in force on its today; null when there is none. */
    public Long noteThreshold(String sheetId) {
        return valueOrNone(sheetId, "note-threshold", today(sheetId));
    }

    /**
     * The sheet's note threshold in cents in force on a date: a claim of that date whose due is above it cannot
     * be opened with an empty note; null when there is none.
     */
    public Long noteThreshold(String sheetId, java.time.LocalDate date) {
        return valueOrNone(sheetId, "note-threshold", date);
    }

    /** Records the sheet's note threshold in cents (null: none) from a date. */
    public void setNoteThreshold(String sheetId, java.time.LocalDate from, Long cents) {
        record(sheetId, "note-threshold", from, cents);
    }

    /** The sheet's review threshold in cents in force on its today; null when there is none. */
    public Long reviewThreshold(String sheetId) {
        return valueOrNone(sheetId, "review-threshold", today(sheetId));
    }

    /**
     * The sheet's review threshold in cents in force on a date: a claim of that date whose due is above it goes
     * to REVIEW when opened, awaiting a steward's review; null when there is none.
     */
    public Long reviewThreshold(String sheetId, java.time.LocalDate date) {
        return valueOrNone(sheetId, "review-threshold", date);
    }

    /** Records the sheet's review threshold in cents (null: none) from a date. */
    public void setReviewThreshold(String sheetId, java.time.LocalDate from, Long cents) {
        record(sheetId, "review-threshold", from, cents);
    }

    /** The sheet's cap in cents in force on its today: a person's due-total is at most it; null when there is none. */
    public Long cap(String sheetId) {
        return valueOrNone(sheetId, "cap", today(sheetId));
    }

    /** The sheet's cap in cents in force on a date; null when there is none. */
    public Long cap(String sheetId, java.time.LocalDate date) {
        return valueOrNone(sheetId, "cap", date);
    }

    /** Records the sheet's cap in cents (null: none) from a date. */
    public void setCap(String sheetId, java.time.LocalDate from, Long cents) {
        record(sheetId, "cap", from, cents);
    }

    /** The sheet's floor in cents in force on its today. */
    public long floor(String sheetId) {
        return floor(sheetId, today(sheetId));
    }

    /** The sheet's floor in cents in force on a date: a claim's live due is at least the one on its date (1.00 before any). */
    public long floor(String sheetId, java.time.LocalDate date) {
        return valueOrStart(sheetId, "floor", date, DEFAULT_FLOOR);
    }

    /** Records the sheet's floor in cents from a date. */
    public void setFloor(String sheetId, java.time.LocalDate from, long cents) {
        record(sheetId, "floor", from, cents);
    }

    /** The sheet's terms in days in force on its today. */
    public int terms(String sheetId) {
        return terms(sheetId, today(sheetId));
    }

    /** The sheet's terms in days in force on a date (14 before any). */
    public int terms(String sheetId, java.time.LocalDate date) {
        return (int) valueOrStart(sheetId, "terms", date, DEFAULT_TERMS);
    }

    /** Records the sheet's terms in days from a date. */
    public void setTerms(String sheetId, java.time.LocalDate from, int days) {
        record(sheetId, "terms", from, (long) days);
    }

    /** The terms each grade has of its own in force on the sheet's today, in days, by grade (a grade with none is left out). */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        for (String g : grades(sheetId)) {
            Long days = valueOrNone(sheetId, "terms-" + g, today);
            if (days != null) found.put(g, days.intValue());
        }
        return found;
    }

    /** The terms in force for a grade on a date, in days: its own in force then, else the sheet's then. */
    public int termsFor(String sheetId, String grade, java.time.LocalDate date) {
        Long own = valueOrNone(sheetId, "terms-" + grade, date);
        return own == null ? terms(sheetId, date) : own.intValue();
    }

    /** Records a grade's own terms in days (null: none, the grade uses the sheet's terms) from a date. */
    public void setGradeTerms(String sheetId, String grade, java.time.LocalDate from, Integer days) {
        record(sheetId, "terms-" + grade, from, days == null ? null : days.longValue());
    }

    /** The grace days a grade has in force on a date (0 when none). */
    public int graceFor(String sheetId, String grade, java.time.LocalDate date) {
        Long own = valueOrNone(sheetId, "grace-" + grade, date);
        return own == null ? 0 : own.intValue();
    }

    /** The grace days each grade has in force on the sheet's today, by grade (a grade with none is left out). */
    public java.util.Map<String, Integer> gradeGrace(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        for (String g : grades(sheetId)) {
            Long days = valueOrNone(sheetId, "grace-" + g, today);
            if (days != null) found.put(g, days.intValue());
        }
        return found;
    }

    /** Records a grade's grace days (null: none) from a date. */
    public void setGradeGrace(String sheetId, String grade, java.time.LocalDate from, Integer days) {
        record(sheetId, "grace-" + grade, from, days == null ? null : days.longValue());
    }

    /** The sheet's late percent in hundredths of a percent in force on its today. */
    public long latePct(String sheetId) {
        return latePct(sheetId, today(sheetId));
    }

    /** The sheet's late percent in hundredths of a percent in force on a date (0.00 before any). */
    public long latePct(String sheetId, java.time.LocalDate date) {
        return valueOrStart(sheetId, "late-pct", date, DEFAULT_LATE_PCT);
    }

    /** Records the sheet's late percent in hundredths of a percent from a date. */
    public void setLatePct(String sheetId, java.time.LocalDate from, long basisPoints) {
        record(sheetId, "late-pct", from, basisPoints);
    }

    /** The rounding mode half up (a half goes away from zero), as recorded for the dated key rounding. */
    public static final long ROUNDING_HALF_UP = 1;

    /** The rounding mode half to even, as recorded for the dated key rounding. */
    public static final long ROUNDING_HALF_EVEN = 2;

    /** A rounding mode as shown: half-up, half-even, or "" for none. */
    public static String roundingText(Long mode) {
        if (mode == null) return "";
        return mode == ROUNDING_HALF_UP ? "half-up" : mode == ROUNDING_HALF_EVEN ? "half-even" : "";
    }

    /** The sheet's rounding mode in force on its today; null when none. */
    public Long rounding(String sheetId) {
        return valueOrNone(sheetId, "rounding", today(sheetId));
    }

    /**
     * The sheet's rounding mode in force on a date: a claim of that date rounds its live figures by it; null when
     * none is (the claim then rounds by the policy date).
     */
    public Long rounding(String sheetId, java.time.LocalDate date) {
        return valueOrNone(sheetId, "rounding", date);
    }

    /** Records the sheet's rounding mode (null: none) from a date. */
    public void setRounding(String sheetId, java.time.LocalDate from, Long mode) {
        record(sheetId, "rounding", from, mode);
    }

    /** The sheet's policy date as set; null when blank (the policy date is then the sheet's today). */
    public java.time.LocalDate policyDateSet(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT policy_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * The sheet's policy date in force: the one set, else {@code today}. A claim whose rounding date is before
     * it rounds half up; on or after it, half to even.
     */
    public java.time.LocalDate policyDate(String sheetId, java.time.LocalDate today) {
        java.time.LocalDate set = policyDateSet(sheetId);
        return set == null ? today : set;
    }

    /** Sets the sheet's policy date (null: blank, the sheet's today). */
    public void setPolicyDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The date the sheet's period numbering is on from; null when it is off. */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT period_numbering_from FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the date the sheet's period numbering is on from (null: off). */
    public void setPeriodNumberingFrom(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The sheet's entry date; null when it is off (a new claim then takes the sheet's today). */
    public java.time.LocalDate entryDate(String sheetId) {
        List<java.time.LocalDate> found = jdbc.query("SELECT entry_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate(), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's entry date (null: off). */
    public void setEntryDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("UPDATE sheet SET entry_date = ? WHERE id = ?",
                date == null ? null : java.sql.Date.valueOf(date), sheetId);
    }

    /** The date a new claim takes when its date is left blank: the sheet's entry date while set, else its today. */
    public java.time.LocalDate newClaimDate(net.officefloor.hq.app.sheet.Sheet sheet) {
        java.time.LocalDate entry = entryDate(sheet.id());
        return entry == null ? sheet.todayDate() : entry;
    }

    /** The sheet's grace days; null when off. */
    public Integer graceDays(String sheetId) {
        List<Integer> found = jdbc.query("SELECT grace_days FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's grace days (null: off). */
    public void setGraceDays(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET grace_days = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's escalation gap in days (not dated); null when off. */
    public Integer escalateAfter(String sheetId) {
        List<Integer> found = jdbc.query("SELECT escalate_after_days FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's escalation gap (null: off). */
    public void setEscalateAfter(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET escalate_after_days = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's review SLA in days (not dated); null when none. */
    public Integer reviewSla(String sheetId) {
        List<Integer> found = jdbc.query("SELECT review_sla_days FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's review SLA (null: none). */
    public void setReviewSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET review_sla_days = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's pending SLA in days (not dated); null when none. */
    public Integer pendingSla(String sheetId) {
        List<Integer> found = jdbc.query("SELECT pending_sla_days FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's pending SLA (null: none). */
    public void setPendingSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET pending_sla_days = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's maximum of OPEN or PENDING claims per person (not dated); null when none. */
    public Integer maxOpen(String sheetId) {
        List<Integer> found = jdbc.query("SELECT max_open FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's maximum of open claims per person (null: none). */
    public void setMaxOpen(String sheetId, Integer max) {
        jdbc.update("UPDATE sheet SET max_open = ? WHERE id = ?", max, sheetId);
    }

    /** The sheet's mid score threshold (a whole number, not dated); null when blank. */
    public Integer scoreMid(String sheetId) {
        List<Integer> found = jdbc.query("SELECT score_mid FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's mid score threshold (null: blank). */
    public void setScoreMid(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_mid = ? WHERE id = ?", value, sheetId);
    }

    /** The sheet's high score threshold (a whole number, not dated); null when blank. */
    public Integer scoreHigh(String sheetId) {
        List<Integer> found = jdbc.query("SELECT score_high FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's high score threshold (null: blank). */
    public void setScoreHigh(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_high = ? WHERE id = ?", value, sheetId);
    }

    /** Whether the sheet's score log switch is on (not dated). */
    public boolean scoreLog(String sheetId) {
        List<Boolean> found = jdbc.query("SELECT score_log FROM sheet WHERE id = ?",
                (rs, i) -> rs.getBoolean(1), sheetId);
        return !found.isEmpty() && found.get(0);
    }

    /** Sets the sheet's score log switch. */
    public void setScoreLog(String sheetId, boolean on) {
        jdbc.update("UPDATE sheet SET score_log = ? WHERE id = ?", on, sheetId);
    }

    /** The sheet's proof kinds (not dated), in the order set; empty when there are none. */
    public List<String> proofKinds(String sheetId) {
        List<String> found = jdbc.query("SELECT proof_kinds FROM sheet WHERE id = ?",
                (rs, i) -> rs.getString(1), sheetId);
        String text = found.isEmpty() || found.get(0) == null ? "" : found.get(0).trim();
        return text.isEmpty() ? List.of() : List.of(text.split(","));
    }

    /** Sets the sheet's proof kinds (empty: none). */
    public void setProofKinds(String sheetId, List<String> kinds) {
        jdbc.update("UPDATE sheet SET proof_kinds = ? WHERE id = ?", kinds.isEmpty() ? null : String.join(",", kinds), sheetId);
    }

    /** Every grade the sheet has, in order: A, B and C, then those added, by code. */
    public List<String> grades(String sheetId) {
        List<String> all = new java.util.ArrayList<>(net.officefloor.hq.app.grade.GradeRepository.BASE);
        all.addAll(jdbc.queryForList("SELECT grade FROM sheet_grade WHERE sheet_id = ? ORDER BY grade", String.class,
                sheetId));
        return all;
    }

    /** The sheet's default grade as set (not dated): one of its grades; "" when none is (a new person then takes A). */
    public String defaultGrade(String sheetId) {
        List<String> found = jdbc.query("SELECT default_grade FROM sheet WHERE id = ?",
                (rs, i) -> rs.getString(1), sheetId);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0);
    }

    /** The grade a new person takes when none is given: the sheet's default grade (A when none, or when it is retired). */
    public String defaultGradeOrA(String sheetId) {
        String grade = defaultGrade(sheetId);
        if (!grade.isEmpty()) {
            Integer retired = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM retired_grade WHERE sheet_id = ? AND grade = ?", Integer.class, sheetId, grade);
            if (retired != null && retired > 0) return "A";
        }
        return grade.isEmpty() ? "A" : grade;
    }

    /** Sets the sheet's default grade ("": none, so A). */
    public void setDefaultGrade(String sheetId, String grade) {
        jdbc.update("UPDATE sheet SET default_grade = ? WHERE id = ?", grade.isEmpty() ? null : grade, sheetId);
    }

    /** The sheet's pot in cents (not dated); null when there is none. */
    public Long pot(String sheetId) {
        List<Long> found = jdbc.query("SELECT pot_cents FROM sheet WHERE id = ?",
                (rs, i) -> (Long) rs.getObject(1, Long.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's pot in cents (null: none). */
    public void setPot(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET pot_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The sheet's alert threshold in cents (not dated); null when off. */
    public Long alertThreshold(String sheetId) {
        List<Long> found = jdbc.query("SELECT alert_threshold_cents FROM sheet WHERE id = ?",
                (rs, i) -> (Long) rs.getObject(1, Long.class), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's alert threshold in cents (null: off). */
    public void setAlertThreshold(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET alert_threshold_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** The month (1 to 12, not dated) the sheet's fiscal year starts in; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        List<Integer> found = jdbc.query("SELECT fiscal_start_month FROM sheet WHERE id = ?",
                (rs, i) -> (Integer) rs.getObject(1, Integer.class), sheetId);
        return found.isEmpty() || found.get(0) == null ? 1 : found.get(0);
    }

    /** Sets the month the sheet's fiscal year starts in. */
    public void setFiscalStartMonth(String sheetId, int month) {
        jdbc.update("UPDATE sheet SET fiscal_start_month = ? WHERE id = ?", month, sheetId);
    }

    /** Cents as money with two decimals ("" for none). */
    public static String money(Long cents) {
        if (cents == null) return "";
        return (cents / 100) + "." + String.format("%02d", cents % 100);
    }

    /** The screen's preview date of the read being answered, for SQL; null when none. */
    private static java.sql.Date previewDate() {
        java.time.LocalDate preview = net.officefloor.hq.app.history.PreviewView.current();
        return preview == null ? null : java.sql.Date.valueOf(preview);
    }
}
