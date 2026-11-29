package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's roles per user name and its settings per key. */
@Repository
public class SettingRepository {
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String POLICY_DATE = "policy-date";
    public static final String CAP = "cap";
    /** Dated rounding mode (half-up or half-even; blank: none): a claim whose date has one in force rounds its live figures by it, else by the policy date. */
    public static final String ROUNDING = "rounding";
    /** A claim whose due is above the proof threshold in force on its date cannot be settled or approved without a proof. */
    public static final String PROOF_THRESHOLD = "proof-threshold";
    /** A claim whose due is above the note threshold in force on its date cannot be opened with an empty note. */
    public static final String NOTE_THRESHOLD = "note-threshold";
    /** A claim whose due is above the review threshold in force on its date goes to REVIEW when opened. Dated; blank: none. */
    public static final String REVIEW_THRESHOLD = "review-threshold";
    /** The grades that may have their own terms (terms-&lt;grade&gt;). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    /** Whole days after a period's to-date before a change of today closes it; blank: off. Not dated. */
    public static final String GRACE_DAYS = "grace-days";
    /** Undated escalation gap in days: a reminder at least this many days after the previous one escalates the claim; blank: off. */
    public static final String ESCALATE_AFTER = "escalate-after";
    /** Undated review SLA in days: a REVIEW claim whose review day plus them is before the sheet's today is review-late; blank: none. */
    public static final String REVIEW_SLA = "review-sla";
    /** Undated pending SLA in days: a PENDING claim whose pending day plus them is before the sheet's today is pending-late; blank: none. */
    public static final String PENDING_SLA = "pending-sla";
    /** Undated maximum of OPEN or PENDING claims per person: opening a claim beyond it is refused; blank: none. */
    public static final String MAX_OPEN = "max-open";
    /** Undated default grade of a new person from the quick-add bar or an import line with a blank grade; blank: A. */
    public static final String DEFAULT_GRADE = "default-grade";
    /** Dated per-grade grace days (grace-&lt;grade&gt;): a claim is overdue only once its due-by plus them is before the sheet's today; blank: none. */
    public static final String GRACE = "grace";
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    /** The default date of a new claim while set (yyyy-mm-dd); blank: off, the sheet's today. Not dated. */
    public static final String ENTRY_DATE = "entry-date";
    /** The pot (two decimals) split among a balanced pool's members as their cuts; blank: none. Not dated. */
    public static final String POT = "pot";
    /** The alert threshold (two decimals): a person whose due-total crosses above it is audited as ALERT; blank: off. Not dated. */
    public static final String ALERT_THRESHOLD = "alert-threshold";
    /** The score at or above which a person's band is MID (whole number; blank: no bands). Not dated. */
    public static final String SCORE_MID = "score-mid";
    /** The score at or above which a person's band is HIGH (whole number; blank: no bands). Not dated. */
    public static final String SCORE_HIGH = "score-high";
    /** The score log switch (on, or blank: off). Not dated: while on, a change of today writes SCORE lines. */
    public static final String SCORE_LOG = "score-log";
    /** The parent sheet's id (not dated): a grade with no rate in force on a date takes its ancestors' rate. */
    public static final String PARENT = "parent";
    /** The month (1 to 12) the sheet's fiscal year starts in; not dated. */
    public static final String FISCAL_START_MONTH = "fiscal-start-month";
    /** The proof kinds (not dated; comma separated, blank: none): while set, a claim above the proof threshold needs a proof of each. */
    public static final String PROOF_KINDS = "proof-kinds";
    /** The kinds a proof may have. */
    public static final List<String> PROOF_KIND_VALUES = List.of("receipt", "photo");
    /** The late percent of a sheet that never set one. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");
    /** The terms (days) of a sheet that never set them. */
    public static final int DEFAULT_TERMS = 14;
    /** The floor of a sheet that never set one. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    private final JdbcTemplate jdbc;

    public SettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's assigned roles, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString(1), rs.getString(2)), sheetId);
    }

    /**
     * A user's role on the sheet in every rule: steward while the sheet's today is inside a delegation
     * of the steward role to them, else their own role.
     */
    public String role(String sheetId, String user) {
        return delegator(sheetId, user) != null ? "steward" : ownRole(sheetId, user);
    }

    /** A user's own role on the sheet, ignoring delegations: clerk unless assigned otherwise. */
    public String ownRole(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? "clerk" : found.get(0);
    }

    /** Record a delegation of the steward role to a user, by a steward, from a date to a date, inclusive. */
    public void addDelegation(String sheetId, String user, String by, java.time.LocalDate from, java.time.LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, delegated_by, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                sheetId, user, by, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));
    }

    /** The sheet's delegations of the steward role, in the order they were made. */
    public List<DelegationResponse> delegations(String sheetId) {
        return jdbc.query("SELECT id, user_name, delegated_by, from_date, to_date FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new DelegationResponse(rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getDate(4).toLocalDate().toString(), rs.getDate(5).toLocalDate().toString()), sheetId);
    }

    /**
     * The steward who delegated the steward role to a user for a range holding the sheet's today (the
     * latest such delegation), or null when none is in force.
     */
    public String delegator(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT d.delegated_by FROM sheet_delegation d JOIN sheet s ON s.id = d.sheet_id"
                        + " WHERE d.sheet_id = ? AND d.user_name = ? AND s.today BETWEEN d.from_date AND d.to_date ORDER BY d.id DESC",
                String.class, sheetId, user);
        return found.isEmpty() ? null : found.get(0);
    }

    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** A setting's value, or null when it is not set. */
    public String get(String sheetId, String key) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_val FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", String.class,
                sheetId, key);
        return found.isEmpty() ? null : found.get(0);
    }

    public void set(String sheetId, String key, String value) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_val) KEY (sheet_id, setting_key) VALUES (?, ?, ?)",
                sheetId, key, value);
    }

    /** Whether a key is dated: its values are recorded from a from-date. */
    public static boolean isDated(String key) {
        return CLERK_LIMIT.equals(key) || FLOOR.equals(key) || TERMS.equals(key) || LATE_PCT.equals(key)
                || CAP.equals(key) || ROUNDING.equals(key) || PROOF_THRESHOLD.equals(key) || NOTE_THRESHOLD.equals(key) || REVIEW_THRESHOLD.equals(key) || GRADES.stream().anyMatch(g -> (TERMS + "-" + g).equals(key) || (GRACE + "-" + g).equals(key) || (PROOF_THRESHOLD + "-" + g).equals(key) || (CLERK_LIMIT + "-" + g).equals(key));
    }

    /**
     * A dated setting's recorded values by from-date (yyyy-mm-dd; a value may be null for blank) and
     * its starting value (null when it has none), in force before every from-date.
     */
    public record Dated(java.util.NavigableMap<String, String> values, String start) {
        /** The value in force on a date (yyyy-mm-dd): the latest from-date on or before it, else the starting value. */
        public String on(String date) {
            if (date == null) return start;
            java.util.Map.Entry<String, String> e = values.floorEntry(date);
            return e == null ? start : e.getValue();
        }

        /** The value in force on a date, or null when blank or none. */
        public String on(java.time.LocalDate date) {
            String v = on(date == null ? null : date.toString());
            return v == null || v.isEmpty() ? null : v;
        }
    }

    /** One recorded value of a dated setting. */
    public record DatedValue(String from, String value) {
    }

    /** A dated setting's recorded values with its starting value. */
    public Dated dated(String sheetId, String key) {
        java.util.TreeMap<String, String> m = new java.util.TreeMap<>();
        jdbc.query("SELECT from_date, setting_val FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ? ORDER BY from_date",
                (java.sql.ResultSet rs) -> {
                    m.put(rs.getDate(1).toLocalDate().toString(), rs.getString(2));
                }, sheetId, key);
        String start = FLOOR.equals(key) ? DEFAULT_FLOOR.toPlainString()
                : LATE_PCT.equals(key) ? DEFAULT_LATE_PCT.toPlainString()
                : TERMS.equals(key) ? String.valueOf(DEFAULT_TERMS) : null;
        return new Dated(m, start);
    }

    /** Record a dated setting's value from a date; a value already recorded from that date is replaced. */
    public void setDated(String sheetId, String key, java.time.LocalDate from, String value) {
        jdbc.update("MERGE INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_val) KEY (sheet_id, setting_key, from_date) VALUES (?, ?, ?, ?)",
                sheetId, key, java.sql.Date.valueOf(from), value);
    }

    /** The policy settings: every change to one of them is a new policy version. */
    public static final List<String> POLICY_KEYS = List.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT, CLERK_LIMIT);

    /** Whether a key is one of the policy settings, versioned together. */
    public static boolean isPolicy(String key) {
        return POLICY_KEYS.contains(key);
    }

    /** Record a new policy version (numbered one past the latest) for a change of a policy setting. */
    public void addPolicyVersion(String sheetId, String key, java.time.LocalDate from, String value) {
        jdbc.update("INSERT INTO policy_version (sheet_id, version_no, setting_key, from_date, setting_val)"
                + " SELECT ?, COALESCE(MAX(version_no), 0) + 1, ?, ?, ? FROM policy_version WHERE sheet_id = ?",
                sheetId, key, from == null ? null : java.sql.Date.valueOf(from), value, sheetId);
    }

    /** Each policy version's from-date (yyyy-mm-dd; null: none, in force always), in version order. */
    public List<String> policyVersionFroms(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY version_no",
                (rs, n) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate().toString(), sheetId);
    }

    /** One policy version: its number, from-date (yyyy-mm-dd; null: none, in force always), key, value and how many claims it is the policy version of. */
    public record PolicyVersion(int version, String from, String key, String value, int claims) {}

    /**
     * Every policy version, oldest first, with how many of the sheet's claims (all but DELETED) it is
     * the policy version of: a claim's is the count of versions whose from-date is on or before its date (or none).
     */
    public List<PolicyVersion> policyVersions(String sheetId) {
        List<String[]> rows = jdbc.query("SELECT version_no, from_date, setting_key, setting_val FROM policy_version WHERE sheet_id = ? ORDER BY version_no",
                (rs, n) -> new String[] { String.valueOf(rs.getInt(1)),
                        rs.getDate(2) == null ? null : rs.getDate(2).toLocalDate().toString(), rs.getString(3), rs.getString(4) }, sheetId);
        List<String> dates = jdbc.query("SELECT claim_date FROM claim WHERE sheet_id = ? AND status <> 'DELETED'",
                (rs, n) -> rs.getDate(1).toLocalDate().toString(), sheetId);
        int[] counts = new int[rows.size() + 1];
        for (String d : dates) {
            int v = 0;
            for (String[] r : rows) if (r[1] == null || r[1].compareTo(d) <= 0) v++;
            counts[v]++;
        }
        List<PolicyVersion> out = new java.util.ArrayList<>();
        for (String[] r : rows) {
            int v = Integer.parseInt(r[0]);
            out.add(new PolicyVersion(v, r[1], r[2], r[3] == null ? "" : r[3], v < counts.length ? counts[v] : 0));
        }
        return out;
    }

    /** Every dated setting's recorded values, by key, earliest first. */
    public java.util.Map<String, List<DatedValue>> datedValues(String sheetId) {
        java.util.Map<String, List<DatedValue>> m = new java.util.TreeMap<>();
        jdbc.query("SELECT setting_key, from_date, setting_val FROM sheet_setting_dated WHERE sheet_id = ? ORDER BY setting_key, from_date",
                (java.sql.ResultSet rs) -> {
                    m.computeIfAbsent(rs.getString(1), k -> new java.util.ArrayList<>())
                            .add(new DatedValue(rs.getDate(2).toLocalDate().toString(), rs.getString(3)));
                }, sheetId);
        return m;
    }

    /** The sheet's today, or null when it was never loaded. */
    public java.time.LocalDate today(String sheetId) {
        List<java.sql.Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId);
        return net.officefloor.hq.app.preview.Preview.apply(found.isEmpty() || found.get(0) == null ? null : found.get(0).toLocalDate());
    }

    /** A dated setting's value in force on the sheet's today, or null when blank or none. */
    private String onToday(String sheetId, String key) {
        return dated(sheetId, key).on(today(sheetId));
    }

    /** The clerk limit in force on the sheet's today, or null for no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        String v = onToday(sheetId, CLERK_LIMIT);
        return v == null ? null : new BigDecimal(v);
    }

    /**
     * The clerk limit in force on the sheet's today for a grade: the grade's own (clerk-limit-&lt;grade&gt;)
     * in force on it when one is set, else the sheet's; null for no limit.
     */
    public BigDecimal clerkLimit(String sheetId, String grade) {
        String own = grade == null || !GRADES.contains(grade) ? null : onToday(sheetId, CLERK_LIMIT + "-" + grade);
        if (own != null) return new BigDecimal(own);
        return clerkLimit(sheetId);
    }

    /**
     * The clerk limit in force on a date (a claim's own date) for a grade: the grade's own
     * (clerk-limit-&lt;grade&gt;) in force on it when one is set, else the sheet's; null for no limit.
     */
    public BigDecimal clerkLimitOn(String sheetId, String grade, java.time.LocalDate on) {
        String own = grade == null || !GRADES.contains(grade) ? null : dated(sheetId, CLERK_LIMIT + "-" + grade).on(on);
        if (own != null) return new BigDecimal(own);
        String v = dated(sheetId, CLERK_LIMIT).on(on);
        return v == null ? null : new BigDecimal(v);
    }

    /** The clerk limit in force on the sheet's today as text, or null for no limit. */
    public String clerkLimitText(String sheetId) {
        return onToday(sheetId, CLERK_LIMIT);
    }

    /** The floor (two decimals) in force on the sheet's today. 1.00 before any is recorded. */
    public BigDecimal floor(String sheetId) {
        return new BigDecimal(onToday(sheetId, FLOOR)).setScale(2);
    }

    /** The floors by from-date: a claim's live due is at least the one in force on its date. */
    public Dated floors(String sheetId) {
        return dated(sheetId, FLOOR);
    }

    /** The cap (two decimals) in force on the sheet's today: a person's due-total is at most this; null when none. */
    public BigDecimal cap(String sheetId) {
        String v = onToday(sheetId, CAP);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /** The caps by from-date: a person's due-total is at most the one in force on the date of their latest claim that counts. */
    public Dated caps(String sheetId) {
        return dated(sheetId, CAP);
    }

    /** The cap (two decimals) in force on a date, or null when blank or none. */
    public static BigDecimal capOn(Dated caps, java.time.LocalDate on) {
        String v = caps.on(on);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /** The proof threshold (two decimals) in force on a date, or null when blank or none. */
    public BigDecimal proofThresholdOn(String sheetId, java.time.LocalDate on) {
        String v = dated(sheetId, PROOF_THRESHOLD).on(on);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /**
     * The proof threshold (two decimals) in force on a date for a grade: the grade's own
     * (proof-threshold-&lt;grade&gt;) in force on it when one is set, else the sheet's; null when none.
     */
    public BigDecimal proofThresholdOn(String sheetId, String grade, java.time.LocalDate on) {
        String own = grade == null || !GRADES.contains(grade) ? null : dated(sheetId, PROOF_THRESHOLD + "-" + grade).on(on);
        if (own != null) return new BigDecimal(own).setScale(2);
        return proofThresholdOn(sheetId, on);
    }

    /** The note threshold (two decimals) in force on a date, or null when blank or none. */
    public BigDecimal noteThresholdOn(String sheetId, java.time.LocalDate on) {
        String v = dated(sheetId, NOTE_THRESHOLD).on(on);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /** The review threshold (two decimals) in force on a date, or null when blank or none. */
    public BigDecimal reviewThresholdOn(String sheetId, java.time.LocalDate on) {
        String v = dated(sheetId, REVIEW_THRESHOLD).on(on);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /** The late percent (two decimals) in force on the sheet's today. 0.00 before any is recorded. */
    public BigDecimal latePct(String sheetId) {
        return new BigDecimal(onToday(sheetId, LATE_PCT)).setScale(2);
    }

    /** The late percents by from-date: an overdue claim is charged, per 30-day boundary, the one in force on that boundary date. */
    public Dated latePcts(String sheetId) {
        return dated(sheetId, LATE_PCT);
    }

    /** The rounding modes by from-date: a claim whose date has one in force rounds its live figures by it. */
    public Dated roundings(String sheetId) {
        return dated(sheetId, ROUNDING);
    }

    /** The policy date as set (yyyy-mm-dd), or null when blank (then it is the sheet's today). */
    public String policyDateSet(String sheetId) {
        String v = get(sheetId, POLICY_DATE);
        return v == null || v.isEmpty() ? null : v;
    }

    /**
     * The policy date in force: as set, else the sheet's {@code today}. A claim dated before it rounds
     * half up; one dated on or after it rounds half to even.
     */
    public java.time.LocalDate policyDate(String sheetId, java.time.LocalDate today) {
        String v = policyDateSet(sheetId);
        return v == null ? today : java.time.LocalDate.parse(v);
    }

    /** The entry date as set (yyyy-mm-dd), or null when blank (off). */
    public String entryDateSet(String sheetId) {
        String v = get(sheetId, ENTRY_DATE);
        return v == null || v.isEmpty() ? null : v;
    }

    /** A new claim's default date: the entry date while set, else the sheet's {@code today}. */
    public java.time.LocalDate entryDate(String sheetId, java.time.LocalDate today) {
        String v = entryDateSet(sheetId);
        return v == null ? today : java.time.LocalDate.parse(v);
    }

    /** The pot as set (two decimals), or null when blank (none). */
    public String parentSet(String sheetId) {
        String v = get(sheetId, PARENT);
        return v == null || v.isEmpty() ? null : v;
    }

    /** Every sheet below this one through parent settings (a cycle is followed once), in id order. */
    public java.util.List<String> descendants(String sheetId) {
        java.util.Set<String> seen = new java.util.TreeSet<>();
        java.util.Deque<String> todo = new java.util.ArrayDeque<>(java.util.List.of(sheetId));
        while (!todo.isEmpty()) {
            for (String child : children(todo.pop())) {
                if (!child.equals(sheetId) && seen.add(child)) todo.push(child);
            }
        }
        return new java.util.ArrayList<>(seen);
    }

    /** The ids of the sheets naming this one as their parent, in id order. */
    public java.util.List<String> children(String sheetId) {
        return jdbc.queryForList("SELECT sheet_id FROM sheet_setting WHERE setting_key = ? AND setting_val = ? ORDER BY sheet_id",
                String.class, PARENT, sheetId);
    }

    /** The score threshold set under the key (score-mid or score-high), or null when blank. */
    public Integer scoreThreshold(String sheetId, String key) {
        String v = get(sheetId, key);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** Whether the score log is on. */
    public boolean scoreLog(String sheetId) {
        return "on".equals(get(sheetId, SCORE_LOG));
    }

    /** The alert threshold as set (two decimals), or null when blank (off). */
    public String alertThresholdSet(String sheetId) {
        String v = get(sheetId, ALERT_THRESHOLD);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The alert threshold (two decimals), or null when blank (off). */
    public BigDecimal alertThreshold(String sheetId) {
        String v = alertThresholdSet(sheetId);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }

    /** The pot as set, or null when blank (none). */
    public String potSet(String sheetId) {
        String v = get(sheetId, POT);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The proof kinds as set, in the order listed; empty when blank (none). */
    public List<String> proofKinds(String sheetId) {
        String v = get(sheetId, PROOF_KINDS);
        if (v == null || v.isBlank()) return List.of();
        return java.util.Arrays.stream(v.split(",")).map(String::trim).filter(k -> !k.isEmpty()).toList();
    }

    /** The month (1 to 12) the sheet's fiscal year starts in; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        String v = get(sheetId, FISCAL_START_MONTH);
        return v == null || v.isEmpty() ? 1 : Integer.parseInt(v);
    }

    /** The grace days as set, or null when blank (off). */
    public Integer graceDays(String sheetId) {
        String v = get(sheetId, GRACE_DAYS);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The escalation gap in days as set, or null when blank (off). */
    public Integer escalateAfter(String sheetId) {
        String v = get(sheetId, ESCALATE_AFTER);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The default grade as set, or null when blank (A). */
    public String defaultGradeSet(String sheetId) {
        String v = get(sheetId, DEFAULT_GRADE);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The grade a new person takes when none is given: the default grade, or A when blank. */
    public String defaultGrade(String sheetId) {
        String v = defaultGradeSet(sheetId);
        return v == null ? "A" : v;
    }

    /** The review SLA in days as set, or null when blank (none). */
    public Integer reviewSla(String sheetId) {
        String v = get(sheetId, REVIEW_SLA);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The pending SLA in days as set, or null when blank (none). */
    public Integer pendingSla(String sheetId) {
        String v = get(sheetId, PENDING_SLA);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The maximum of OPEN or PENDING claims per person as set, or null when blank (none). */
    public Integer maxOpen(String sheetId) {
        String v = get(sheetId, MAX_OPEN);
        return v == null || v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** The period numbering from-date as set (yyyy-mm-dd), or null when blank (period numbering off). */
    public String periodNumberingFromSet(String sheetId) {
        String v = get(sheetId, PERIOD_NUMBERING_FROM);
        return v == null || v.isEmpty() ? null : v;
    }

    /** The period numbering from-date, or null when off. */
    public java.time.LocalDate periodNumberingFrom(String sheetId) {
        String v = periodNumberingFromSet(sheetId);
        return v == null ? null : java.time.LocalDate.parse(v);
    }

    /** The terms in days in force on the sheet's today. 14 before any are recorded. */
    public int terms(String sheetId) {
        return Integer.parseInt(onToday(sheetId, TERMS));
    }

    /** Each grade's own terms in days in force on the sheet's today, by grade; a grade without its own is absent (it uses the sheet's terms). */
    public java.util.Map<String, Integer> gradeTerms(String sheetId) {
        java.time.LocalDate today = today(sheetId);
        java.util.Map<String, Integer> m = new java.util.TreeMap<>();
        for (String g : GRADES) {
            String v = dated(sheetId, TERMS + "-" + g).on(today);
            if (v != null) m.put(g, Integer.parseInt(v));
        }
        return m;
    }

    /**
     * The terms (days) in force on a date for a grade (null: none): the grade's own, else the sheet's,
     * else the starting 14.
     */
    public int termsOn(String sheetId, String grade, java.time.LocalDate on) {
        String own = grade == null ? null : dated(sheetId, TERMS + "-" + grade).on(on);
        if (own != null) return Integer.parseInt(own);
        return Integer.parseInt(dated(sheetId, TERMS).on(on.toString()));
    }

    /** Each grade's grace days by from-date (grace-&lt;grade&gt;), by grade. */
    public java.util.Map<String, Dated> graces(String sheetId) {
        java.util.Map<String, Dated> m = new java.util.HashMap<>();
        for (String g : GRADES) m.put(g, dated(sheetId, GRACE + "-" + g));
        return m;
    }

    /** The actions whose roles are set by the permission matrix (perm-&lt;action&gt;). */
    public static final List<String> PERM_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");
    /** The roles a user may hold. */
    public static final List<String> ROLES = List.of("clerk", "steward");

    /** The standing rule for an action when its permission entry is blank. */
    public static String defaultPerm(String action) {
        return "reassign".equals(action) || "reopen".equals(action) ? "steward" : "clerk,steward";
    }

    /** Each action's permission entry as set, by action ("" when blank: the standing rule). */
    public java.util.Map<String, String> perms(String sheetId) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        for (String a : PERM_ACTIONS) {
            String v = get(sheetId, "perm-" + a);
            m.put(a, v == null ? "" : v);
        }
        return m;
    }

    /**
     * A viewer sees everything and may change nothing, and nobody may change an archived sheet:
     * refuse any change the user would make.
     */
    public void refuseViewer(String sheetId, String user) throws net.officefloor.hq.app.sheet.InvalidSheetException {
        refuseArchived(sheetId);
        if ("viewer".equals(role(sheetId, user)))
            throw new net.officefloor.hq.app.sheet.InvalidSheetException("A viewer may not change anything.");
    }

    /** Nothing on an archived sheet may be changed. */
    public void refuseArchived(String sheetId) throws net.officefloor.hq.app.sheet.InvalidSheetException {
        List<Boolean> found = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId);
        if (!found.isEmpty() && Boolean.TRUE.equals(found.get(0)))
            throw new net.officefloor.hq.app.sheet.InvalidSheetException("The sheet is archived.");
    }

    /** Whether a user's role on the sheet may take an action of the permission matrix. */
    public boolean allowed(String sheetId, String action, String user) {
        String v = get(sheetId, "perm-" + action);
        if (v == null || v.isBlank()) v = defaultPerm(action);
        String role = role(sheetId, user);
        // a restricted user only sees fewer people; in every rule they act as a clerk
        if ("restricted".equals(role)) role = "clerk";
        return java.util.Arrays.asList(v.split(",")).contains(role);
    }
}
