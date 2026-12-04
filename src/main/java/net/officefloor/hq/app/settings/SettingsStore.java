package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored roles and settings, kept per sheet. */
@Service
public class SettingsStore {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    /** Sees every screen and figure and can change nothing. */
    public static final String VIEWER = "viewer";
    /** Acts as a clerk; on the people list sees only the people of their crews and their own person. */
    public static final String RESTRICTED = "restricted";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");
    public static final String TERMS = "terms";
    /** The terms (days) a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;
    /** The grades that can have their own terms (key terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    public static final String LATE_PCT = "late-pct";
    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    public static final String POLICY_DATE = "policy-date";
    /** The rounding mode (half-up or half-even) a claim dated while it is in force rounds its live figures by
     * (dated like the floor); blank: none (the policy date decides). */
    public static final String ROUNDING = "rounding";
    /** The rounding modes that can be set. */
    public static final List<String> ROUNDING_MODES = List.of("half-up", "half-even");
    /** The date from which claims opened are numbered within their period; blank: off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** The most a person's due-total can be (two decimals); blank: no cap. */
    public static final String CAP = "cap";
    /** The due above which a claim needs a proof to be settled or approved (two decimals); blank: none. */
    public static final String PROOF_THRESHOLD = "proof-threshold";
    /** The due above which a claim cannot be opened with an empty note (two decimals); blank: none. */
    public static final String NOTE_THRESHOLD = "note-threshold";
    /** The due above which an opened claim goes to REVIEW for a steward (two decimals); blank: none. */
    public static final String REVIEW_THRESHOLD = "review-threshold";

    /** Whole days after a period's to-date before a today change closes it; blank: off (not dated). */
    public static final String GRACE_DAYS = "grace-days";

    /** The default date of a new claim in place of the sheet's today; blank: off (not dated). */
    public static final String ENTRY_DATE = "entry-date";

    /** The pot each balanced pool shares out among its members (two decimals); blank: none (not dated). */
    public static final String POT = "pot";

    /** The due-total above which a person's crossing writes an ALERT line (two decimals); blank: off (not dated). */
    public static final String ALERT_THRESHOLD = "alert-threshold";

    /** Whole days between a claim's reminders at which a reminder escalates it; blank: off (not dated). */
    public static final String ESCALATE_AFTER = "escalate-after";

    /** Whole days a claim may stay in REVIEW after its review day before it is review-late; blank: none (not dated). */
    public static final String REVIEW_SLA = "review-sla";

    /** Whole days a claim may stay PENDING after its pending day before it is pending-late; blank: none (not dated). */
    public static final String PENDING_SLA = "pending-sla";
    /** The score at or above which a person's band is MID (whole number); blank: none (not dated). */
    public static final String SCORE_MID = "score-mid";
    /** The score at or above which a person's band is HIGH (whole number); blank: none (not dated). */
    public static final String SCORE_HIGH = "score-high";
    /** The score log switch: on writes a SCORE line per person when the sheet's today changes; blank: off (not dated). */
    public static final String SCORE_LOG = "score-log";
    /** The most OPEN or PENDING claims a person may have; opening one more is refused (whole number); blank: none (not dated). */
    public static final String MAX_OPEN = "max-open";
    /** The kinds of proof a claim above the proof threshold needs one of each (comma separated); blank: none. Not dated. */
    public static final String PROOF_KINDS = "proof-kinds";
    /** The grade a person added by the quick-add bar, or by an import line with a blank grade, is given;
     * blank: A. Not dated. */
    public static final String DEFAULT_GRADE = "default-grade";
    /** A proof's kinds. */
    public static final String RECEIPT = "receipt";
    public static final String PHOTO = "photo";
    public static final List<String> PROOF_KIND_VALUES = List.of(RECEIPT, PHOTO);

    /** The month (1 to 12) each fiscal year starts on; 1 unless set (not dated). */
    public static final String FISCAL_START_MONTH = "fiscal-start-month";

    /** The sheet whose rates apply for a grade with no rate in force here (not dated; kept on the sheet's
     * own row, so an as-of view still shows it); blank: none. */
    public static final String PARENT = "parent";

    /** The actions whose roles the permission matrix sets (key perm-<action>; not dated). */
    public static final List<String> PERM_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");
    /** The standing rule of each action: the roles that may do it while its entry is blank. */
    private static final Map<String, List<String>> PERM_DEFAULTS = Map.of("open", List.of(CLERK, STEWARD), "settle",
            List.of(CLERK, STEWARD), "void", List.of(CLERK, STEWARD), "close", List.of(CLERK, STEWARD), "reassign",
            List.of(STEWARD), "reopen", List.of(STEWARD), "today", List.of(CLERK, STEWARD));

    /** The settings key of an action's permission entry. */
    public static String permKey(String action) {
        return "perm-" + action;
    }

    /** The keys whose values are dated: each is recorded from a from-date. */
    public static final List<String> DATED_KEYS = List.of(CLERK_LIMIT, FLOOR, TERMS, termsKey("A"), termsKey("B"),
            termsKey("C"), LATE_PCT, CAP, PROOF_THRESHOLD, NOTE_THRESHOLD, graceKey("A"), graceKey("B"), graceKey("C"),
            proofThresholdKey("A"), proofThresholdKey("B"), proofThresholdKey("C"), ROUNDING, REVIEW_THRESHOLD,
            clerkLimitKey("A"), clerkLimitKey("B"), clerkLimitKey("C"));

    /** The policy settings, versioned together: every change to one of them is a new policy version. */
    public static final List<String> POLICY_KEYS = List.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT, CLERK_LIMIT);

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public SettingsStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    /** The data layer, for the static lineage lookups. */
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    public Settings load(String sheetId) {
        List<Role> roles = jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new Role(rs.getString(1), rs.getString(2)), sheetId);
        LocalDate today = sheets.today(sheetId);
        BigDecimal limit = clerkLimit(sheetId);
        BigDecimal cap = cap(sheetId);
        BigDecimal proofThreshold = proofThreshold(sheetId, today);
        BigDecimal noteThreshold = noteThreshold(sheetId, today);
        BigDecimal reviewThreshold = reviewThreshold(sheetId, today);
        Map<String, List<DatedValue>> dated = new LinkedHashMap<>();
        for (String key : DATED_KEYS) {
            dated.put(key, history(sheetId, key).entries());
        }
        return new Settings(roles, limit == null ? null : limit.toPlainString(),
                floor(sheetId, today).toPlainString(), String.valueOf(terms(sheetId, today)),
                latePct(sheetId, today).toPlainString(),
                policyDate(sheetId) == null ? null : policyDate(sheetId).toString(),
                periodNumberingFrom(sheetId) == null ? null : periodNumberingFrom(sheetId).toString(),
                gradeTermsText(sheetId, "A", today), gradeTermsText(sheetId, "B", today),
                gradeTermsText(sheetId, "C", today), cap == null ? null : cap.toPlainString(),
                proofThreshold == null ? null : proofThreshold.toPlainString(), dated, permissions(sheetId),
                graceDays(sheetId) == null ? null : String.valueOf(graceDays(sheetId)), delegations(sheetId),
                noteThreshold == null ? null : noteThreshold.toPlainString(),
                entryDate(sheetId) == null ? null : entryDate(sheetId).toString(),
                gradeGraceText(sheetId, "A", today), gradeGraceText(sheetId, "B", today),
                gradeGraceText(sheetId, "C", today), gradeProofThresholdText(sheetId, "A", today),
                gradeProofThresholdText(sheetId, "B", today), gradeProofThresholdText(sheetId, "C", today),
                pot(sheetId) == null ? null : pot(sheetId).toPlainString(), parent(sheetId),
                String.valueOf(fiscalStartMonth(sheetId)),
                alertThreshold(sheetId) == null ? null : alertThreshold(sheetId).toPlainString(),
                history(sheetId, ROUNDING).on(today),
                reviewThreshold == null ? null : reviewThreshold.toPlainString(),
                escalateAfter(sheetId) == null ? null : String.valueOf(escalateAfter(sheetId)),
                reviewSla(sheetId) == null ? null : String.valueOf(reviewSla(sheetId)),
                proofKinds(sheetId).isEmpty() ? null : String.join(",", proofKinds(sheetId)),
                defaultGradeSetting(sheetId), gradeClerkLimitText(sheetId, "A", today),
                gradeClerkLimitText(sheetId, "B", today), gradeClerkLimitText(sheetId, "C", today),
                wholeSetting(sheetId, SCORE_MID), wholeSetting(sheetId, SCORE_HIGH),
                scoreLog(sheetId) ? "on" : null, wholeSetting(sheetId, MAX_OPEN),
                wholeSetting(sheetId, PENDING_SLA), policyVersions(sheetId));
    }

    /** Each action's permission entry as set (a comma separated list of roles); blank: the standing rule. */
    public Map<String, String> permissions(String sheetId) {
        Map<String, String> found = new LinkedHashMap<>();
        for (String action : PERM_ACTIONS) {
            found.put(action, "");
        }
        jdbc.query("SELECT setting_key, setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key LIKE 'perm-%'",
                (java.sql.ResultSet rs) -> {
                    String action = rs.getString(1).substring("perm-".length());
                    if (found.containsKey(action)) {
                        found.put(action, rs.getString(2) == null ? "" : rs.getString(2));
                    }
                }, sheetId);
        return found;
    }

    /** Record an action's permission entry (blank: the standing rule). */
    public void setPermission(String sheetId, String action, String roles) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, permKey(action), roles == null || roles.isEmpty() ? null : roles);
    }

    /** Whether the user's role on the sheet may do the action: the roles its entry lists, else the standing rule. */
    public boolean allowed(String sheetId, String user, String action) {
        String entry = permissions(sheetId).getOrDefault(action, "");
        List<String> roles = entry.isEmpty() ? PERM_DEFAULTS.get(action) : List.of(entry.split(","));
        return roles.contains(asRule(role(sheetId, user)));
    }

    /** The role a rule treats a role as: a restricted user is a clerk in every rule. */
    public static String asRule(String role) {
        return RESTRICTED.equals(role) ? CLERK : role;
    }

    /** Whether the sheet is archived: every change to it is refused. */
    public boolean isArchived(String sheetId) {
        return sheets.archived(sheetId);
    }

    /** Whether the user's role on the sheet is viewer: every change by them is refused. */
    public boolean isViewer(String sheetId, String user) {
        return VIEWER.equals(role(sheetId, user));
    }

    /** The user's role on the sheet in every rule: steward while a delegation to them covers the sheet's today, else as assigned. */
    public String role(String sheetId, String user) {
        String assigned = assignedRole(sheetId, user);
        if (!STEWARD.equals(assigned) && delegator(sheetId, user) != null) {
            return STEWARD;
        }
        return assigned;
    }

    /** Every delegation made on the sheet, in the order they were made. */
    public List<Delegation> delegations(String sheetId) {
        return jdbc.query("SELECT steward, user_name, from_date, to_date FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new Delegation(rs.getString(1), rs.getString(2), rs.getDate(3).toLocalDate().toString(),
                        rs.getDate(4).toLocalDate().toString()),
                sheetId);
    }

    /** Record a steward's delegation of the steward role to a user, from-date to to-date inclusive. */
    public void addDelegation(String sheetId, String steward, String user, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, steward, user_name, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                sheetId, steward, user, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));
    }

    /** The steward whose delegation to the user covers the sheet's today (the latest made); null when none does. */
    public String delegator(String sheetId, String user) {
        java.sql.Date today = java.sql.Date.valueOf(sheets.today(sheetId));
        List<String> found = jdbc.query("SELECT steward FROM sheet_delegation WHERE sheet_id = ? AND user_name = ? "
                + "AND from_date <= ? AND to_date >= ? ORDER BY id DESC", (rs, i) -> rs.getString(1), sheetId, user,
                today, today);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The user's role on the sheet as assigned: clerk unless assigned otherwise (delegations aside). */
    public String assignedRole(String sheetId, String user) {
        List<String> found = jdbc.query("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                (rs, i) -> rs.getString(1), sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** A value recorded for a dated key from a from-date (yyyy-mm-dd); a null value is a blank one. */
    public record DatedValue(String from, String value) {
    }

    /** The values recorded for a dated key, oldest from-date first. */
    public record History(List<DatedValue> entries) {

        /** Whether any value is recorded on or before the date. */
        public boolean has(LocalDate date) {
            return find(date) != null;
        }

        /** The value in force on the date (latest from-date on or before it); null when blank or none. */
        public String on(LocalDate date) {
            DatedValue v = find(date);
            return v == null ? null : v.value();
        }

        private DatedValue find(LocalDate date) {
            String d = date.toString();
            DatedValue best = null;
            for (DatedValue v : entries) {
                if (v.from().compareTo(d) <= 0) {
                    best = v;
                }
            }
            return best;
        }

        /** A decimal in force on the date (two decimals), else the starting value. */
        public BigDecimal decimalOn(LocalDate date, BigDecimal start) {
            String v = on(date);
            return v == null || v.isEmpty() ? start : new BigDecimal(v).setScale(2);
        }

        /** Whole days in force on the date, else the starting value (null: none). */
        public Integer daysOn(LocalDate date, Integer start) {
            String v = on(date);
            return v == null || v.isEmpty() ? start : Integer.valueOf(v);
        }
    }

    /** Every value recorded for a dated key on the sheet. */
    public History history(String sheetId, String key) {
        return new History(jdbc.query("SELECT from_date, setting_value FROM sheet_setting_dated "
                + "WHERE sheet_id = ? AND setting_key = ? ORDER BY from_date",
                (rs, i) -> new DatedValue(rs.getDate(1).toLocalDate().toString(), rs.getString(2)), sheetId, key));
    }

    /** Record a dated key's value from a date; a value already recorded from that date is replaced. */
    public void setDated(String sheetId, String key, LocalDate from, String value) {
        jdbc.update("MERGE INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value) "
                + "KEY (sheet_id, setting_key, from_date) VALUES (?, ?, ?, ?)", sheetId, key,
                java.sql.Date.valueOf(from), value);
        jdbc.update("INSERT INTO sheet_setting_dated_history (sheet_id, setting_key, from_date, setting_value, made_on) "
                + "VALUES (?, ?, ?, ?, ?)", sheetId, key, java.sql.Date.valueOf(from), value,
                java.sql.Date.valueOf(sheets.today(sheetId)));
        if (POLICY_KEYS.contains(key)) {
            Integer last = jdbc.queryForObject("SELECT MAX(version) FROM policy_version WHERE sheet_id = ?",
                    Integer.class, sheetId);
            jdbc.update("INSERT INTO policy_version (sheet_id, version, setting_key, from_date, made_on, setting_value) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", sheetId, last == null ? 1 : last + 1, key, java.sql.Date.valueOf(from),
                    java.sql.Date.valueOf(sheets.today(sheetId)), value);
        }
    }

    /** The from-date of each policy version, in the order made (null: none, the version counts always). */
    public List<String> policyVersions(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY version", (rs, i) -> {
            java.sql.Date d = rs.getDate(1);
            return d == null ? null : d.toLocalDate().toString();
        }, sheetId);
    }

    /**
     * Each policy version, oldest first, as one line: its number, its from-date (start when it has none), its
     * key=value, and the count of the sheet's claims whose policy version it is (the version in force on the
     * claim's date).
     */
    public List<String> policyLines(String sheetId) {
        List<String> versions = policyVersions(sheetId);
        int[] counts = new int[versions.size() + 1];
        for (String date : jdbc.query("SELECT claim_date FROM claim WHERE sheet_id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate().toString(), sheetId)) {
            counts[policyOn(versions, date)]++;
        }
        return jdbc.query("SELECT version, from_date, setting_key, setting_value FROM policy_version "
                + "WHERE sheet_id = ? ORDER BY version", (rs, i) -> {
                    int version = rs.getInt(1);
                    java.sql.Date d = rs.getDate(2);
                    String value = rs.getString(4);
                    return version + " " + (d == null ? "start" : d.toLocalDate().toString()) + " " + rs.getString(3)
                            + "=" + (value == null ? "" : value) + " "
                            + (version < counts.length ? counts[version] : 0);
                }, sheetId);
    }

    /** The policy version in force on a date: the number of versions from on or before it (one with no from-date counts always). */
    public static int policyOn(List<String> versions, String date) {
        int n = 0;
        for (String from : versions) {
            if (from == null || (date != null && from.compareTo(date) <= 0)) {
                n++;
            }
        }
        return n;
    }

    /** The clerk limit in force on the sheet's today (two decimals); null when there is no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        return clerkLimit(sheetId, sheets.today(sheetId));
    }

    /** The clerk limit in force on a date (two decimals); null when there is no limit. */
    public BigDecimal clerkLimit(String sheetId, LocalDate date) {
        return history(sheetId, CLERK_LIMIT).decimalOn(date, null);
    }

    /** The key of a grade's own clerk limit (dated like the floor; blank: none). */
    public static String clerkLimitKey(String grade) {
        return CLERK_LIMIT + "-" + grade;
    }

    /** A grade's own clerk limit in force on a date (two decimals); null when it has none (a null grade has none). */
    public BigDecimal gradeClerkLimit(String sheetId, String grade, LocalDate date) {
        return grade == null ? null : history(sheetId, clerkLimitKey(grade)).decimalOn(date, null);
    }

    private String gradeClerkLimitText(String sheetId, String grade, LocalDate date) {
        BigDecimal l = gradeClerkLimit(sheetId, grade, date);
        return l == null ? null : l.toPlainString();
    }

    /**
     * The clerk limit in force for a claim dated on a date whose person holds a grade: the grade's own limit on
     * that date when one is set, else the sheet's on that date (null: no limit).
     */
    public BigDecimal clerkLimitOf(String sheetId, String grade, LocalDate date) {
        BigDecimal own = gradeClerkLimit(sheetId, grade, date);
        return own != null ? own : clerkLimit(sheetId, date);
    }

    /** The floor in force on a date (two decimals): the least a claim's live due can be; 1.00 before any is set. */
    public BigDecimal floor(String sheetId, LocalDate date) {
        return history(sheetId, FLOOR).decimalOn(date, DEFAULT_FLOOR);
    }

    /** The terms in force on a date: the days after a claim's date it is due by; 14 before any is set. */
    public int terms(String sheetId, LocalDate date) {
        return history(sheetId, TERMS).daysOn(date, DEFAULT_TERMS);
    }

    /** The key of a grade's own terms. */
    public static String termsKey(String grade) {
        return TERMS + "-" + grade;
    }

    /** A grade's own terms in force on a date (whole days); null when it has none (it uses the sheet's terms). */
    public Integer gradeTerms(String sheetId, String grade, LocalDate date) {
        return history(sheetId, termsKey(grade)).daysOn(date, null);
    }

    private String gradeTermsText(String sheetId, String grade, LocalDate date) {
        Integer t = gradeTerms(sheetId, grade, date);
        return t == null ? null : String.valueOf(t);
    }

    /** The terms in force for a grade on a date: its own, else the sheet's (a null grade takes the sheet's). */
    public int termsOf(String sheetId, String grade, LocalDate date) {
        Integer own = grade == null ? null : gradeTerms(sheetId, grade, date);
        return own != null ? own : terms(sheetId, date);
    }

    /** The key of a grade's grace days (dated like the floor; blank: none). */
    public static String graceKey(String grade) {
        return "grace-" + grade;
    }

    /** A grade's grace days in force on a date (whole days); null when it has none (a null grade has none). */
    public Integer gradeGrace(String sheetId, String grade, LocalDate date) {
        return grade == null ? null : history(sheetId, graceKey(grade)).daysOn(date, null);
    }

    private String gradeGraceText(String sheetId, String grade, LocalDate date) {
        Integer g = gradeGrace(sheetId, grade, date);
        return g == null ? null : String.valueOf(g);
    }

    /**
     * The date a claim's overdue days count from: its due-by plus the grace days of the grade its person holds on
     * the claim's date in force on that date (none: the due-by). {@code graceOn} gives a grade's grace on a date.
     */
    public static String overdueFrom(String dueBy, String claimDate, String grade,
            java.util.function.BiFunction<String, LocalDate, Integer> graceOn) {
        if (dueBy == null || claimDate == null || grade == null) {
            return dueBy;
        }
        Integer grace = graceOn.apply(grade, LocalDate.parse(claimDate));
        return grace == null || grace == 0 ? dueBy : LocalDate.parse(dueBy).plusDays(grace).toString();
    }

    /** The late percent in force on a date (two decimals), charged per full 30 days a claim is overdue; 0.00 before any is set. */
    public BigDecimal latePct(String sheetId, LocalDate date) {
        return history(sheetId, LATE_PCT).decimalOn(date, DEFAULT_LATE_PCT);
    }

    /** The policy date set on the sheet; null when blank (the sheet's today is the policy date). */
    public java.time.LocalDate policyDate(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, POLICY_DATE);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : java.time.LocalDate.parse(v);
    }

    public void setPolicyDate(String sheetId, java.time.LocalDate date) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, POLICY_DATE, date == null ? null : date.toString());
    }

    /** The period numbering from-date; null when blank (off). */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, PERIOD_NUMBERING_FROM);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : java.time.LocalDate.parse(v);
    }

    public void setPeriodNumberingFrom(String sheetId, java.time.LocalDate date) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, PERIOD_NUMBERING_FROM, date == null ? null : date.toString());
    }

    /** The grace days; null when blank (off). */
    public Integer graceDays(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, GRACE_DAYS);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    public void setGraceDays(String sheetId, Integer days) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, GRACE_DAYS, days == null ? null : String.valueOf(days));
    }

    /** The entry date; null when blank (off). */
    public LocalDate entryDate(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, ENTRY_DATE);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : LocalDate.parse(v);
    }

    public void setEntryDate(String sheetId, LocalDate date) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, ENTRY_DATE, date == null ? null : date.toString());
    }

    /** The pot (two decimals); null when blank (none). */
    public BigDecimal pot(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, POT);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    public void setPot(String sheetId, BigDecimal pot) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, POT, pot == null ? null : pot.setScale(2).toPlainString());
    }

    /** The alert threshold (two decimals); null when blank (off). */
    public BigDecimal alertThreshold(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, ALERT_THRESHOLD);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    public void setAlertThreshold(String sheetId, BigDecimal threshold) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, ALERT_THRESHOLD,
                threshold == null ? null : threshold.setScale(2).toPlainString());
    }

    /** The escalation gap (whole days); null when blank (off). */
    public Integer escalateAfter(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, ESCALATE_AFTER);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    public void setEscalateAfter(String sheetId, Integer days) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, ESCALATE_AFTER, days == null ? null : String.valueOf(days));
    }

    /** The proof kinds a claim above the proof threshold needs one of each, as set; empty when none. */
    public List<String> proofKinds(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, PROOF_KINDS);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? List.of() : List.of(v.split(","));
    }

    public void setProofKinds(String sheetId, List<String> kinds) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, PROOF_KINDS, kinds.isEmpty() ? null : String.join(",", kinds));
    }

    /** The default grade as set; null when blank. */
    public String defaultGradeSetting(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, DEFAULT_GRADE);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The grade a new person takes when none is given: the default grade, or A when it is blank. */
    public String defaultGrade(String sheetId) {
        String v = defaultGradeSetting(sheetId);
        return v == null ? "A" : v;
    }

    public void setDefaultGrade(String sheetId, String grade) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, DEFAULT_GRADE, grade == null || grade.isEmpty() ? null : grade);
    }

    /** Whether the score log switch is on. */
    public boolean scoreLog(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, SCORE_LOG);
        return !found.isEmpty() && "on".equals(found.get(0));
    }

    public void setScoreLog(String sheetId, boolean on) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, SCORE_LOG, on ? "on" : null);
    }

    /** An undated whole-number setting as stored; null when blank (none). */
    public String wholeSetting(String sheetId, String key) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, key);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : v;
    }

    public void setWholeSetting(String sheetId, String key, Integer value) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, key, value == null ? null : String.valueOf(value));
    }

    /** The maximum of OPEN or PENDING claims per person; null when blank (none). */
    public Integer maxOpen(String sheetId) {
        String v = wholeSetting(sheetId, MAX_OPEN);
        return v == null ? null : Integer.valueOf(v);
    }

    /**
     * Refuse opening one more claim of the person when the sheet has a maximum of open claims and the person
     * already has that many OPEN or PENDING claims (the person's row is locked so two opens at once wait for each other).
     */
    public void refuseIfAtMaxOpen(String sheetId, long personId)
            throws net.officefloor.hq.app.sheet.InvalidSheetRequestException {
        Integer max = maxOpen(sheetId);
        if (max == null) {
            return;
        }
        jdbc.query("SELECT id FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE", (rs, i) -> rs.getLong(1),
                sheetId, personId);
        Integer open = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                + "AND status IN ('OPEN', 'PENDING')", Integer.class, sheetId, personId);
        if (open != null && open >= max) {
            throw new net.officefloor.hq.app.sheet.InvalidSheetRequestException(
                    "This person already has " + open + " open claims: the sheet allows at most " + max + ".");
        }
    }

    /** The review SLA (whole days); null when blank (none). */
    public Integer reviewSla(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, REVIEW_SLA);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    public void setReviewSla(String sheetId, Integer days) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, REVIEW_SLA, days == null ? null : String.valueOf(days));
    }

    /** The month (1 to 12) each fiscal year starts on; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, FISCAL_START_MONTH);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? 1 : Integer.parseInt(v);
    }

    public void setFiscalStartMonth(String sheetId, int month) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, FISCAL_START_MONTH, String.valueOf(month));
    }

    /** The parent sheet's id; null when none. */
    public String parent(String sheetId) {
        return parentOf(jdbc, sheetId);
    }

    /** The parent sheet's id as stored; null when none. */
    public static String parentOf(JdbcTemplate jdbc, String sheetId) {
        List<String> found = jdbc.query("SELECT parent FROM sheet WHERE id = ?", (rs, i) -> rs.getString(1), sheetId);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The sheet followed by its ancestors, at most {@code levels} of them, stopping at a repeat. */
    public static List<String> lineage(JdbcTemplate jdbc, String sheetId, int levels) {
        List<String> chain = new java.util.ArrayList<>();
        chain.add(sheetId);
        String at = sheetId;
        for (int i = 0; i < levels; i++) {
            at = parentOf(jdbc, at);
            if (at == null || chain.contains(at)) {
                break;
            }
            chain.add(at);
        }
        return chain;
    }

    /** The sheet this sheet was cloned from; null when it is not a clone. */
    public static String sourceOf(JdbcTemplate jdbc, String sheetId) {
        List<String> found = jdbc.query("SELECT cloned_from FROM sheet WHERE id = ?", (rs, i) -> rs.getString(1), sheetId);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : v;
    }

    /**
     * The sheets whose rates apply, nearest first: the sheet and its ancestors (at most {@code levels}), then
     * the sheet it was cloned from and so on up that sheet's parents and source; each sheet once.
     */
    public static List<String> rateLineage(JdbcTemplate jdbc, String sheetId, int levels) {
        List<String> chain = new java.util.ArrayList<>();
        String at = sheetId;
        while (at != null && !chain.contains(at)) {
            for (String s : lineage(jdbc, at, levels)) {
                if (!chain.contains(s)) {
                    chain.add(s);
                }
            }
            at = sourceOf(jdbc, at);
        }
        return chain;
    }

    /**
     * The sheets of the tree the sheet is in: its top-most ancestor and every sheet below it, in id order
     * (just the sheet when it has no parent and no child).
     */
    public static List<String> tree(JdbcTemplate jdbc, String sheetId) {
        String root = sheetId;
        java.util.Set<String> up = new java.util.HashSet<>();
        up.add(root);
        for (String at = parentOf(jdbc, root); at != null && up.add(at); at = parentOf(jdbc, at)) {
            root = at;
        }
        java.util.TreeSet<String> all = new java.util.TreeSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        all.add(root);
        todo.add(root);
        while (!todo.isEmpty()) {
            for (String child : jdbc.query("SELECT id FROM sheet WHERE parent = ?", (rs, i) -> rs.getString(1),
                    todo.poll())) {
                if (all.add(child)) {
                    todo.add(child);
                }
            }
        }
        all.add(sheetId);
        return new java.util.ArrayList<>(all);
    }

    public void setParent(String sheetId, String parent) {
        sheets.today(sheetId); // the sheet's row exists
        jdbc.update("UPDATE sheet SET parent = ? WHERE id = ?", parent == null || parent.isEmpty() ? null : parent,
                sheetId);
    }

    /** The default date of a new claim: the entry date while it is set, else the sheet's today. */
    public LocalDate claimDate(String sheetId) {
        LocalDate entry = entryDate(sheetId);
        return entry != null ? entry : sheets.today(sheetId);
    }

    /** The cap in force on the sheet's today (two decimals): the most a person's due-total can be; null when there is none. */
    public BigDecimal cap(String sheetId) {
        return cap(sheetId, sheets.today(sheetId));
    }

    /** The cap in force on a date (two decimals); null when there is none. */
    public BigDecimal cap(String sheetId, LocalDate date) {
        return history(sheetId, CAP).decimalOn(date, null);
    }

    /** The proof threshold in force on a date (two decimals); null when there is none. */
    public BigDecimal proofThreshold(String sheetId, LocalDate date) {
        return history(sheetId, PROOF_THRESHOLD).decimalOn(date, null);
    }

    /** The key of a grade's own proof threshold (dated like the floor; blank: none). */
    public static String proofThresholdKey(String grade) {
        return PROOF_THRESHOLD + "-" + grade;
    }

    /** A grade's own proof threshold in force on a date (two decimals); null when it has none (a null grade has none). */
    public BigDecimal gradeProofThreshold(String sheetId, String grade, LocalDate date) {
        return grade == null ? null : history(sheetId, proofThresholdKey(grade)).decimalOn(date, null);
    }

    private String gradeProofThresholdText(String sheetId, String grade, LocalDate date) {
        BigDecimal t = gradeProofThreshold(sheetId, grade, date);
        return t == null ? null : t.toPlainString();
    }

    /**
     * The proof threshold in force for a claim of a grade on a date: the grade's own when one is set, else the
     * sheet's (null: none).
     */
    public BigDecimal proofThresholdOf(String sheetId, String grade, LocalDate date) {
        BigDecimal own = gradeProofThreshold(sheetId, grade, date);
        return own != null ? own : proofThreshold(sheetId, date);
    }

    /** The review threshold in force on a date (two decimals); null when there is none. */
    public BigDecimal reviewThreshold(String sheetId, LocalDate date) {
        return history(sheetId, REVIEW_THRESHOLD).decimalOn(date, null);
    }

    /** The note threshold in force on a date (two decimals); null when there is none. */
    public BigDecimal noteThreshold(String sheetId, LocalDate date) {
        return history(sheetId, NOTE_THRESHOLD).decimalOn(date, null);
    }

    /** A due-total held to the cap: the cap when it is above it; null (n/a) or no cap leaves it as it is. */
    public static BigDecimal capped(BigDecimal dueTotal, BigDecimal cap) {
        return dueTotal == null || cap == null || dueTotal.compareTo(cap) <= 0 ? dueTotal : cap.setScale(2);
    }

    /**
     * A due-total held to the cap less the person's cut total (not below 0.00): the cap covers their due-total plus
     * their cut total. null (n/a) or no cap leaves it as it is; a null cut total counts as 0.00.
     */
    public static BigDecimal capped(BigDecimal dueTotal, BigDecimal cap, BigDecimal cutTotal) {
        if (cap == null || cutTotal == null) {
            return capped(dueTotal, cap);
        }
        return capped(dueTotal, cap.subtract(cutTotal).max(BigDecimal.ZERO).setScale(2));
    }

    /** A live due raised to the floor; null (no rate) stays null. */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        return due == null || due.compareTo(floor) >= 0 ? due : floor.setScale(2);
    }

    /** Remove every role and setting (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM sheet_role");
        jdbc.update("DELETE FROM sheet_delegation");
        jdbc.update("DELETE FROM sheet_setting");
        jdbc.update("DELETE FROM sheet_setting_dated");
        jdbc.update("DELETE FROM sheet_setting_dated_history");
        jdbc.update("DELETE FROM policy_version");
    }
}
