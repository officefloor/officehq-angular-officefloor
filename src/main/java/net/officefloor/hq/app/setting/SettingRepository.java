package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's roles (by user name) and its settings (by key). */
@Repository
public class SettingRepository {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    /** A viewer sees every screen and figure and can change nothing. */
    public static final String VIEWER = "viewer";
    /** A restricted user lists only the people of their own crews and themselves; otherwise acts as a clerk. */
    public static final String RESTRICTED = "restricted";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String POLICY_DATE = "policy-date";
    /** While set (yyyy-mm-dd, not dated), the default date of a new claim in place of the sheet's today; blank for off. */
    public static final String ENTRY_DATE = "entry-date";
    /** The most a person's due-total may be (two decimals); blank for none. */
    public static final String CAP = "cap";
    /** The due above which a claim needs a proof to be settled or approved (two decimals); blank for none. */
    public static final String PROOF_THRESHOLD = "proof-threshold";

    /** The dated rounding mode: half-up or half-even; blank for none (the policy date decides). */
    public static final String ROUNDING = "rounding";

    /** The rounding modes a sheet may set. */
    public static final List<String> ROUNDING_MODES = List.of("half-up", "half-even");
    /** The due above which a claim needs a note to be opened (two decimals); blank for none. */
    public static final String NOTE_THRESHOLD = "note-threshold";
    /** The due above which an opened claim goes to REVIEW (dated like the floor; two decimals); blank for none. */
    public static final String REVIEW_THRESHOLD = "review-threshold";
    /** From this date (on or before the sheet's today) an opened claim is numbered within its period; blank for off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** Days after an open period's to-date before a change of today closes it (whole days, not dated); blank for off. */
    public static final String GRACE_DAYS = "grace-days";
    /** The escalation gap (whole days, not dated): a reminder this many days or more after the previous one escalates the claim; blank for off. */
    public static final String ESCALATE_AFTER = "escalate-after";
    public static final String REVIEW_SLA = "review-sla";
    /** The pending SLA (whole days, not dated): a PENDING claim this many days past the day it went PENDING is late; blank for none. */
    public static final String PENDING_SLA = "pending-sla";

    /** The kinds of proof (comma separated, of receipt and photo) a claim above the proof threshold needs one of each of; blank for none. Not dated. */
    public static final String PROOF_KINDS = "proof-kinds";
    public static final String DEFAULT_GRADE = "default-grade";
    /** The score (a whole number, not dated) at or above which a person is in the MID band; blank for no bands. */
    public static final String SCORE_MID = "score-mid";
    /** The score (a whole number, not dated) at or above which a person is in the HIGH band; blank for no bands. */
    public static final String SCORE_HIGH = "score-high";
    /** While on (not dated), a change of the sheet's today writes each person's score on the day being left; blank for off. */
    public static final String SCORE_LOG = "score-log";
    /** The most OPEN or PENDING claims a person may have (a whole number, not dated); blank for none. */
    public static final String MAX_OPEN = "max-open";

    /** The kinds of proof there are. */
    public static final List<String> PROOF_KIND_NAMES = List.of("receipt", "photo");
    /** The pot shared out among a balanced pool's members (two decimals, not dated); blank for none. */
    public static final String POT = "pot";
    /** The due-total above which a person crossing it writes an ALERT (two decimals, not dated); blank for off. */
    public static final String ALERT_THRESHOLD = "alert-threshold";
    /** The sheet whose rates this sheet falls back on (a sheet id, not dated); blank for none. */
    public static final String PARENT = "parent";
    /** The month (1 to 12, not dated) a fiscal year starts in; 1 unless set. */
    public static final String FISCAL_START_MONTH = "fiscal-start-month";
    /** The fiscal start month a sheet starts with. */
    public static final int DEFAULT_FISCAL_START_MONTH = 1;
    /** How many levels up a sheet's rates fall back through its parents. */
    public static final int PARENT_LEVELS = 3;
    /** The late percent a sheet starts with. */
    public static final String DEFAULT_LATE_PCT = "0.00";
    /** The grades that may have terms of their own (setting terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    /** The setting key of a grade's own terms. */
    public static String gradeTermsKey(String grade) {
        return TERMS + "-" + grade;
    }

    /** The setting key of a grade's grace days (dated like the floor; blank for none). */
    public static String gradeGraceKey(String grade) {
        return "grace-" + grade;
    }
    /** The setting key of a grade's proof threshold (dated like the floor; blank for none). */
    public static String gradeProofKey(String grade) {
        return PROOF_THRESHOLD + "-" + grade;
    }

    /** The setting key of a grade's clerk limit (dated like the floor; blank for none). */
    public static String gradeClerkLimitKey(String grade) {
        return CLERK_LIMIT + "-" + grade;
    }

    /** The terms (days from a claim's date to its due-by) a sheet starts with. */
    public static final String DEFAULT_TERMS = "14";
    /** The floor a sheet starts with. */
    public static final String DEFAULT_FLOOR = "1.00";

    private final JdbcTemplate jdbc;

    public SettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /**
     * The role the user acts in on the sheet: the role set (clerk unless set otherwise), or steward
     * while the sheet's today is inside a delegation of the steward role to the user.
     */
    public String roleOf(String sheetId, String user) {
        String stored = storedRoleOf(sheetId, user);
        if (!STEWARD.equals(stored) && delegatorOf(sheetId, user) != null) return STEWARD;
        return stored;
    }

    /** The user's role on the sheet as set: clerk unless set otherwise; a delegation does not count. */
    public String storedRoleOf(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role_name FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    /**
     * The steward the user acts for on the sheet's today: who made the latest delegation to the user
     * whose range holds today; null when the user is a steward by the role set, or has none in force.
     */
    public String delegatorOf(String sheetId, String user) {
        if (sheetId == null || user == null || sheetId.isBlank() || user.isBlank()) return null;
        java.sql.Date today = java.sql.Date.valueOf(today(sheetId));
        List<String> found = jdbc.queryForList("SELECT delegated_by FROM sheet_delegation WHERE sheet_id = ?"
                + " AND user_name = ? AND from_date <= ? AND to_date >= ? ORDER BY id DESC FETCH FIRST 1 ROW ONLY",
                String.class, sheetId, user, today, today);
        if (found.isEmpty() || STEWARD.equals(storedRoleOf(sheetId, user))) return null;
        return found.get(0);
    }

    /** Stores a delegation of the steward role to the user for the inclusive range, made on the sheet's today. */
    public void addDelegation(String sheetId, String user, LocalDate from, LocalDate to, String by) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, from_date, to_date, delegated_by, made_on)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, user, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to),
                by, java.sql.Date.valueOf(today(sheetId)));
    }

    /** Every delegation on the sheet, oldest first. */
    public List<DelegationResponse> delegations(String sheetId) {
        return jdbc.query("SELECT id, user_name, from_date, to_date, delegated_by FROM sheet_delegation"
                + " WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new DelegationResponse(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate().toString(),
                        rs.getDate(4).toLocalDate().toString(), rs.getString(5)),
                sheetId);
    }

    /** Whether the user is a viewer on the sheet (a blank user or sheet is not). */
    public boolean isViewer(String sheetId, String user) {
        if (sheetId == null || user == null || sheetId.isBlank() || user.isBlank()) return false;
        return VIEWER.equals(roleOf(sheetId.trim(), user.trim()));
    }

    /** Whether the sheet is archived: an archived sheet changes no more. */
    public boolean isArchived(String sheetId) {
        if (sheetId == null || sheetId.isBlank()) return false;
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId.trim());
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Whether the user may change nothing on the sheet: a viewer, or anyone on an archived sheet. */
    public boolean isReadOnly(String sheetId, String user) {
        return isViewer(sheetId, user) || isArchived(sheetId);
    }

    /** Every role set on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role_name FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString("user_name"), rs.getString("role_name")), sheetId);
    }

    public void setRole(String sheetId, String user, String role, String by) {
        int n = jdbc.update("UPDATE sheet_role SET role_name = ?, set_by = ? WHERE sheet_id = ? AND user_name = ?",
                role, by, sheetId, user);
        if (n == 0) {
            jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role_name, set_by) VALUES (?, ?, ?, ?)",
                    sheetId, user, role, by);
        }
        jdbc.update("INSERT INTO sheet_role_log (sheet_id, user_name, role_name, made_on)"
                + " SELECT ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, user, role, sheetId);
    }

    /** The actions whose roles the permission matrix sets (setting perm-<action>; not dated). */
    public static final List<String> PERM_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    /** The setting key of an action's permitted roles. */
    public static String permKey(String action) {
        return "perm-" + action;
    }

    /** The roles an action is open to when its permission entry is blank: reassign and reopen by steward, the rest by both. */
    public static List<String> defaultRoles(String action) {
        return "reassign".equals(action) || "reopen".equals(action) ? List.of(STEWARD) : List.of(CLERK, STEWARD);
    }

    /** The roles the sheet lets do the action: its permission entry, or the standing rule when blank. */
    public List<String> rolesFor(String sheetId, String action) {
        String v = setting(sheetId, permKey(action));
        if (v == null || v.isBlank()) return defaultRoles(action);
        List<String> out = new ArrayList<>();
        for (String r : v.split(",")) if (!r.isBlank()) out.add(r.trim());
        return out;
    }

    /** Whether the user's role on the sheet may do the action. */
    public boolean allows(String sheetId, String user, String action) {
        String role = roleOf(sheetId, user);
        return rolesFor(sheetId, action).contains(RESTRICTED.equals(role) ? CLERK : role);
    }

    /** The refusal of an action the user's role may not do. */
    public String refusal(String sheetId, String action, String what) {
        return "Only a " + String.join(" or ", rolesFor(sheetId, action)) + " can " + what + " on this sheet.";
    }

    /** Each action's permission entry as set, by key perm-<action>; blank for the standing rule. */
    public Map<String, String> perms(String sheetId) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String a : PERM_ACTIONS) {
            String v = setting(sheetId, permKey(a));
            out.put(permKey(a), v == null ? "" : v);
        }
        return out;
    }

    /** The keys whose values are dated: each recorded from a from-date. */
    public static final List<String> DATED = List.of(FLOOR, LATE_PCT, TERMS, gradeTermsKey("A"), gradeTermsKey("B"),
            gradeTermsKey("C"), CLERK_LIMIT, CAP, PROOF_THRESHOLD, NOTE_THRESHOLD, gradeGraceKey("A"), gradeGraceKey("B"),
            gradeGraceKey("C"), gradeProofKey("A"), gradeProofKey("B"), gradeProofKey("C"), ROUNDING, REVIEW_THRESHOLD,
            gradeClerkLimitKey("A"), gradeClerkLimitKey("B"), gradeClerkLimitKey("C"));

    /** Whether the key's values are dated. */
    public static boolean isDated(String key) {
        return DATED.contains(key);
    }

    /** The month (1 to 12) the sheet's fiscal year starts in; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        String v = setting(sheetId, FISCAL_START_MONTH);
        if (v == null || v.isBlank()) return DEFAULT_FISCAL_START_MONTH;
        try {
            int m = Integer.parseInt(v.trim());
            return m >= 1 && m <= 12 ? m : DEFAULT_FISCAL_START_MONTH;
        } catch (NumberFormatException e) {
            return DEFAULT_FISCAL_START_MONTH;
        }
    }

    /** The sheet's parent sheet id; blank for none. */
    public String parent(String sheetId) {
        return parentOf(jdbc, sheetId);
    }

    /** The parent sheet id named on the sheet; blank for none. */
    public static String parentOf(JdbcTemplate jdbc, String sheetId) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, PARENT);
        return found.isEmpty() || found.get(0) == null ? "" : found.get(0);
    }

    /**
     * The sheet's ancestors, nearest first: its parent, the parent's parent, and so on, at most
     * {@code levels} of them; stops at a sheet seen before.
     */
    public static List<String> ancestorsOf(JdbcTemplate jdbc, String sheetId, int levels) {
        List<String> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String at = sheetId;
        while (out.size() < levels) {
            String parent = parentOf(jdbc, at);
            if (parent.isEmpty() || !seen.add(parent)) break;
            out.add(parent);
            at = parent;
        }
        return out;
    }

    /** Every ancestor of the sheet, nearest first. */
    public List<String> ancestors(String sheetId) {
        return ancestorsOf(jdbc, sheetId, Integer.MAX_VALUE);
    }

    /** The sheet's today. */
    public LocalDate today(String sheetId) {
        List<java.sql.Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId);
        return found.isEmpty() || found.get(0) == null ? LocalDate.now() : found.get(0).toLocalDate();
    }

    /**
     * The setting's value: for a dated key the one in force on the sheet's today; null when unset
     * (or, for a dated key, when nothing is recorded on or before today).
     */
    public String setting(String sheetId, String key) {
        if (isDated(key)) return settingOn(sheetId, key, today(sheetId));
        List<String> found = jdbc.queryForList(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, key);
        return found.isEmpty() ? null : found.get(0);
    }

    /** A dated setting's value in force on the date: the one with the latest from-date on or before it; null for none. */
    public String settingOn(String sheetId, String key, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT setting_value FROM sheet_setting_dated WHERE sheet_id = ?"
                + " AND setting_key = ? AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY",
                String.class, sheetId, key, java.sql.Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Every value recorded for the dated keys, by key, oldest from-date first. */
    public Map<String, List<DatedValue>> history(String sheetId) {
        Map<String, List<DatedValue>> out = new LinkedHashMap<>();
        for (String key : DATED) out.put(key, new ArrayList<>());
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting_dated WHERE sheet_id = ?"
                + " ORDER BY setting_key, from_date",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> out
                        .computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                        .add(new DatedValue(rs.getDate(2).toLocalDate().toString(), rs.getString(3))),
                sheetId);
        return out;
    }

    /** Saves an undated setting, or a dated one from the sheet's today. */
    public void setSetting(String sheetId, String key, String value, String by) {
        if (isDated(key)) {
            setSettingFrom(sheetId, key, today(sheetId), value, by);
            return;
        }
        int n = jdbc.update("UPDATE sheet_setting SET setting_value = ?, set_by = ? WHERE sheet_id = ? AND setting_key = ?",
                value, by, sheetId, key);
        if (n == 0) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, setting_value, set_by) VALUES (?, ?, ?, ?)",
                    sheetId, key, value, by);
        }
        jdbc.update("INSERT INTO sheet_setting_log (sheet_id, setting_key, setting_value, made_on)"
                + " SELECT ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, key, value, sheetId);
    }

    /**
     * An undated setting's value as it stood at the end of the last save of it made while the sheet's
     * today was on or before the date; null when none was.
     */
    public String settingAsOf(String sheetId, String key, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT setting_value FROM sheet_setting_log WHERE sheet_id = ?"
                + " AND setting_key = ? AND made_on <= ? ORDER BY id DESC FETCH FIRST 1 ROW ONLY",
                String.class, sheetId, key, java.sql.Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * A dated setting's value in force on the day, counting only what was recorded while the sheet's
     * today was on or before the as-of date (the latest recording of each from-date); null for none.
     */
    public String settingOnAsOf(String sheetId, String key, LocalDate day, LocalDate asOf) {
        Map<LocalDate, String> byFrom = new java.util.HashMap<>();
        jdbc.query("SELECT from_date, setting_value FROM sheet_setting_dated_log WHERE sheet_id = ? AND setting_key = ?"
                + " AND made_on <= ? ORDER BY id", (org.springframework.jdbc.core.RowCallbackHandler) rs ->
                byFrom.put(rs.getDate(1).toLocalDate(), rs.getString(2)), sheetId, key, java.sql.Date.valueOf(asOf));
        LocalDate best = null;
        for (LocalDate from : byFrom.keySet()) {
            if (!from.isAfter(day) && (best == null || from.isAfter(best))) best = from;
        }
        return best == null ? null : byFrom.get(best);
    }

    /** The setting's value as of the date: a dated key's in force on it, an undated key's as saved by then. */
    public String settingAsOfDate(String sheetId, String key, LocalDate date) {
        return isDated(key) ? settingOnAsOf(sheetId, key, date, date) : settingAsOf(sheetId, key, date);
    }

    /** Every role set on the sheet by the date (the latest of each user), by user name. */
    public List<RoleResponse> rolesAsOf(String sheetId, LocalDate date) {
        Map<String, String> byUser = new java.util.TreeMap<>();
        jdbc.query("SELECT user_name, role_name FROM sheet_role_log WHERE sheet_id = ? AND made_on <= ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> byUser.put(rs.getString(1), rs.getString(2)),
                sheetId, java.sql.Date.valueOf(date));
        return byUser.entrySet().stream().map(e -> new RoleResponse(e.getKey(), e.getValue())).toList();
    }

    /** Every delegation made on the sheet by the date, oldest first. */
    public List<DelegationResponse> delegationsAsOf(String sheetId, LocalDate date) {
        return jdbc.query("SELECT id, user_name, from_date, to_date, delegated_by FROM sheet_delegation"
                + " WHERE sheet_id = ? AND made_on <= ? ORDER BY id",
                (rs, n) -> new DelegationResponse(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate().toString(),
                        rs.getDate(4).toLocalDate().toString(), rs.getString(5)),
                sheetId, java.sql.Date.valueOf(date));
    }

    /** Every value recorded for the dated keys by the date (the latest of each from-date), by key, oldest from-date first. */
    public Map<String, List<DatedValue>> historyAsOf(String sheetId, LocalDate date) {
        Map<String, java.util.TreeMap<LocalDate, String>> byKey = new LinkedHashMap<>();
        for (String key : DATED) byKey.put(key, new java.util.TreeMap<>());
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting_dated_log WHERE sheet_id = ?"
                + " AND made_on <= ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> byKey
                        .computeIfAbsent(rs.getString(1), k -> new java.util.TreeMap<>())
                        .put(rs.getDate(2).toLocalDate(), rs.getString(3)),
                sheetId, java.sql.Date.valueOf(date));
        Map<String, List<DatedValue>> out = new LinkedHashMap<>();
        byKey.forEach((key, values) -> {
            List<DatedValue> list = new ArrayList<>();
            values.forEach((from, v) -> list.add(new DatedValue(from.toString(), v)));
            out.put(key, list);
        });
        return out;
    }

    /** Records a dated setting's value from the date, replacing a value already recorded from that date. */
    public void setSettingFrom(String sheetId, String key, LocalDate from, String value, String by) {
        java.sql.Date d = java.sql.Date.valueOf(from);
        int n = jdbc.update("UPDATE sheet_setting_dated SET setting_value = ?, set_by = ? WHERE sheet_id = ?"
                + " AND setting_key = ? AND from_date = ?", value, by, sheetId, key, d);
        if (n == 0) {
            jdbc.update("INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value, set_by)"
                    + " VALUES (?, ?, ?, ?, ?)", sheetId, key, d, value, by);
        }
        jdbc.update("INSERT INTO sheet_setting_dated_log (sheet_id, setting_key, from_date, setting_value, made_on)"
                + " SELECT ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, key, d, value, sheetId);
        if (isPolicy(key)) {
            jdbc.update("INSERT INTO policy_version (sheet_id, version_no, setting_key, setting_value, from_date, made_on)"
                    + " SELECT ?, (SELECT COALESCE(MAX(version_no), 0) + 1 FROM policy_version WHERE sheet_id = ?), ?, ?, ?, today"
                    + " FROM sheet WHERE id = ?", sheetId, sheetId, key, value, d, sheetId);
        }
    }

    /** The policy settings: versioned together, every change to one of them a new policy version. */
    public static final List<String> POLICY = List.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT, CLERK_LIMIT);

    /** Whether the key is one of the policy settings. */
    public static boolean isPolicy(String key) {
        return POLICY.contains(key);
    }

    /**
     * The from-date of each policy version of the sheet, in version order (version 1 first); null for a
     * version with no from-date (it counts on every date). With an as-of date, only the versions made by then.
     */
    public List<String> policyFroms(String sheetId, LocalDate asOf) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ?"
                + (asOf == null ? "" : " AND made_on <= ?") + " ORDER BY version_no",
                (rs, n) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate().toString(),
                asOf == null ? new Object[] { sheetId } : new Object[] { sheetId, java.sql.Date.valueOf(asOf) });
    }

    /** A policy version: the policy setting it changed, its value, and its from-date (null: counts on every date). */
    public record PolicyVersion(int version, String key, String value, String from) {
    }

    /** Each policy version of the sheet, oldest first. With an as-of date, only the versions made by then. */
    public List<PolicyVersion> policyVersions(String sheetId, LocalDate asOf) {
        return jdbc.query("SELECT version_no, setting_key, setting_value, from_date FROM policy_version WHERE sheet_id = ?"
                + (asOf == null ? "" : " AND made_on <= ?") + " ORDER BY version_no",
                (rs, n) -> new PolicyVersion(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getDate(4) == null ? null : rs.getDate(4).toLocalDate().toString()),
                asOf == null ? new Object[] { sheetId } : new Object[] { sheetId, java.sql.Date.valueOf(asOf) });
    }

    /** The policy version in force on the date: how many versions have a from-date on or before it (or none). */
    public int policyVersionOn(String sheetId, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM policy_version WHERE sheet_id = ?"
                + " AND (from_date IS NULL OR from_date <= ?)", Integer.class, sheetId, java.sql.Date.valueOf(date));
        return n == null ? 0 : n;
    }

    /** The sheet's clerk limit in force on its today, or null for no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        String v = setting(sheetId, CLERK_LIMIT);
        return v == null || v.isEmpty() ? null : new BigDecimal(v);
    }

    /**
     * The clerk limit in force on the sheet's today for a claim of a person of the grade: the grade's own
     * when one is set then, else the sheet's; null for no limit.
     */
    public BigDecimal clerkLimit(String sheetId, String grade) {
        String own = grade == null || grade.isBlank() ? null : setting(sheetId, gradeClerkLimitKey(grade.trim()));
        return own != null && !own.isEmpty() ? new BigDecimal(own) : clerkLimit(sheetId);
    }

    /** The sheet's clerk limit in force on the date, or null for no limit. */
    public BigDecimal clerkLimitOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, CLERK_LIMIT, date);
        return v == null || v.isEmpty() ? null : new BigDecimal(v);
    }

    /**
     * The clerk limit in force on the date (a claim's own date) for a claim of a person of the grade: the
     * grade's own when one is set then, else the sheet's; null for no limit.
     */
    public BigDecimal clerkLimitOn(String sheetId, String grade, LocalDate date) {
        String own = grade == null || grade.isBlank() ? null : settingOn(sheetId, gradeClerkLimitKey(grade.trim()), date);
        return own != null && !own.isEmpty() ? new BigDecimal(own) : clerkLimitOn(sheetId, date);
    }

    /** The cap in force on the date, or null for none. */
    public BigDecimal capOn(String sheetId, LocalDate date) {
        if (date == null) return null;
        String v = settingOn(sheetId, CAP, date);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The sheet's cap in force on its today: the most a person's due-total may be, or null for none. */
    public BigDecimal cap(String sheetId) {
        String v = setting(sheetId, CAP);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The sheet's alert threshold (two decimals), or null when off. */
    public BigDecimal alertThreshold(String sheetId) {
        String v = setting(sheetId, ALERT_THRESHOLD);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The rounding mode in force on the date; null when none is (the policy date decides). */
    public java.math.RoundingMode roundingOn(String sheetId, LocalDate date) {
        return roundingMode(settingOn(sheetId, ROUNDING, date));
    }

    /** The rounding mode a stored value names; null for blank or none. */
    public static java.math.RoundingMode roundingMode(String v) {
        if ("half-up".equals(v)) return java.math.RoundingMode.HALF_UP;
        if ("half-even".equals(v)) return java.math.RoundingMode.HALF_EVEN;
        return null;
    }

    /** The proof threshold in force on the date, or null for none. */
    public BigDecimal proofThresholdOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, PROOF_THRESHOLD, date);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /**
     * The proof threshold in force for a claim of the grade on the date: the grade's own when one is set
     * then, else the sheet's; null for none.
     */
    public BigDecimal proofThresholdOn(String sheetId, String grade, LocalDate date) {
        String own = grade == null || grade.isBlank() ? null : settingOn(sheetId, gradeProofKey(grade.trim()), date);
        return own != null && !own.isEmpty() ? new BigDecimal(own).setScale(2) : proofThresholdOn(sheetId, date);
    }

    /** The review threshold in force on the date, or null for none. */
    public BigDecimal reviewThresholdOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, REVIEW_THRESHOLD, date);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The note threshold in force on the date, or null for none. */
    public BigDecimal noteThresholdOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, NOTE_THRESHOLD, date);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    /** The due-total capped at the cap (null for none); an n/a due-total (null) stays n/a. */
    public static BigDecimal capped(BigDecimal due, BigDecimal cap) {
        return capped(due, cap, null);
    }

    /**
     * The due-total held to the cap less the person's cut total (null for none), not below 0.00: the cap
     * covers the due-total and the cut total together. No cap (null) leaves it as is; n/a (null) stays n/a.
     */
    public static BigDecimal capped(BigDecimal due, BigDecimal cap, BigDecimal cutTotal) {
        if (due == null || cap == null) return due;
        BigDecimal room = cutTotal == null ? cap : cap.subtract(cutTotal);
        if (room.signum() < 0) room = BigDecimal.ZERO;
        room = room.setScale(2);
        return due.compareTo(room) <= 0 ? due : room;
    }

    /** The sheet's floor in force on its today. */
    public BigDecimal floor(String sheetId) {
        return floorOn(sheetId, today(sheetId));
    }

    /** The floor in force on the date: the least a claim's live due may be (1.00 before any from-date). */
    public BigDecimal floorOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, FLOOR, date);
        return new BigDecimal(v == null || v.isEmpty() ? DEFAULT_FLOOR : v).setScale(2);
    }

    /** The sheet's late percent in force on its today. */
    public BigDecimal latePct(String sheetId) {
        return latePctOn(sheetId, today(sheetId));
    }

    /** The late percent in force on the date: charged on an overdue claim's figure per full 30 days (0.00 before any from-date). */
    public BigDecimal latePctOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, LATE_PCT, date);
        return new BigDecimal(v == null || v.isEmpty() ? DEFAULT_LATE_PCT : v).setScale(2);
    }

    /** The sheet's policy date as set (yyyy-mm-dd), or blank for the sheet's today. */
    public String policyDate(String sheetId) {
        String v = setting(sheetId, POLICY_DATE);
        return v == null ? "" : v;
    }

    /** The sheet's entry date as set (yyyy-mm-dd), or blank for off. */
    public String entryDate(String sheetId) {
        String v = setting(sheetId, ENTRY_DATE);
        return v == null ? "" : v;
    }

    /** The sheet's period-numbering-from date as set (yyyy-mm-dd), or blank for off. */
    public String periodNumberingFrom(String sheetId) {
        String v = setting(sheetId, PERIOD_NUMBERING_FROM);
        return v == null ? "" : v;
    }

    /** The sheet's grace days as set (whole days), or blank for off. */
    public String graceDays(String sheetId) {
        String v = setting(sheetId, GRACE_DAYS);
        return v == null ? "" : v;
    }

    /** The sheet's escalation gap as set (whole days), or blank for off. */
    public String escalateAfter(String sheetId) {
        String v = setting(sheetId, ESCALATE_AFTER);
        return v == null ? "" : v;
    }

    /** The sheet's maximum of open claims per person, or null for none. */
    public Integer maxOpen(String sheetId) {
        String v = setting(sheetId, MAX_OPEN);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The sheet's review SLA as set (whole days), or blank for none. */
    public String reviewSla(String sheetId) {
        String v = setting(sheetId, REVIEW_SLA);
        return v == null ? "" : v;
    }

    /** The sheet's pending SLA as set (whole days), or blank for none. */
    public String pendingSla(String sheetId) {
        String v = setting(sheetId, PENDING_SLA);
        return v == null ? "" : v;
    }

    /** The grade a person gets when none is given (quick-add, a blank import grade): as set, A when blank. */
    public String defaultGrade(String sheetId) {
        String v = setting(sheetId, DEFAULT_GRADE);
        return v == null || v.isEmpty() ? "A" : v;
    }

    /** The sheet's proof kinds as set (comma separated), or blank for none. */
    public String proofKindsText(String sheetId) {
        String v = setting(sheetId, PROOF_KINDS);
        return v == null ? "" : v;
    }

    /** The sheet's proof kinds, in the order set; empty for none. */
    public List<String> proofKinds(String sheetId) {
        String v = proofKindsText(sheetId);
        List<String> out = new java.util.ArrayList<>();
        for (String part : v.split(",")) {
            if (!part.trim().isEmpty()) out.add(part.trim());
        }
        return out;
    }

    /** The sheet's terms in force on its today. */
    public int terms(String sheetId) {
        return termsOn(sheetId, today(sheetId));
    }

    /** The sheet's terms in days in force on the date: a claim is due by its date plus these (14 before any from-date). */
    public int termsOn(String sheetId, LocalDate date) {
        String v = settingOn(sheetId, TERMS, date);
        return Integer.parseInt(v == null || v.isEmpty() ? DEFAULT_TERMS : v);
    }

    /** The terms of a grade in force on the date: its own when it has them then, else the sheet's. */
    public int gradeTermsOn(String sheetId, String grade, LocalDate date) {
        String own = grade == null ? null : settingOn(sheetId, gradeTermsKey(grade.trim()), date);
        return own != null && !own.isEmpty() ? Integer.parseInt(own) : termsOn(sheetId, date);
    }

    /** The grace days of a grade in force on the date: 0 when it has none then (or no grade is given). */
    public int gradeGraceOn(String sheetId, String grade, LocalDate date) {
        String v = grade == null ? null : settingOn(sheetId, gradeGraceKey(grade.trim()), date);
        return v == null || v.isEmpty() ? 0 : Integer.parseInt(v);
    }

    /** Each grade's own terms in days in force on the sheet's today, by grade; blank for a grade that uses the sheet's terms. */
    public Map<String, String> gradeTerms(String sheetId) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String g : GRADES) {
            String v = setting(sheetId, gradeTermsKey(g));
            out.put(g, v == null ? "" : v);
        }
        return out;
    }

    /** A dated setting's value from its from-date (yyyy-mm-dd); the value null or blank for none / the default. */
    public record DatedValue(String from, String value) {
    }
}
