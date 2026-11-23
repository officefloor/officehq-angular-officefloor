package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.officefloor.hq.app.claim.Dues;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's settings (by key) and the roles assigned to user names on it. */
@Repository
public class SettingsRepository {

    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    /** The floor a sheet starts with. */
    public static final String DEFAULT_FLOOR = "1.00";
    public static final String TERMS = "terms";
    /** The terms (days) a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;
    /** The grades that may have terms of their own (setting terms-<grade>). */
    public static final List<String> GRADES = List.of("A", "B", "C");
    /** The form of a grade's code: one to three capital letters. */
    public static final java.util.regex.Pattern GRADE_CODE = java.util.regex.Pattern.compile("^[A-Z]{1,3}$");

    /** The key of a grade's own terms. */
    public static String termsKey(String grade) {
        return TERMS + "-" + grade;
    }

    /** The key of a grade's grace days: whole days after a claim's due-by before it is overdue (dated; blank: none). */
    public static String graceKey(String grade) {
        return "grace-" + grade;
    }

    /** The key of a grade's own proof threshold (dated, two decimals; blank: none, the sheet's threshold applies). */
    public static String proofKey(String grade) {
        return PROOF_THRESHOLD + "-" + grade;
    }

    /** The key of a grade's own clerk limit (dated, two decimals; blank: none, the sheet's limit applies). */
    public static String clerkKey(String grade) {
        return CLERK_LIMIT + "-" + grade;
    }

    public static final String LATE_PCT = "late-pct";
    /** The late percent a sheet starts with. */
    public static final String DEFAULT_LATE_PCT = "0.00";

    /** The date from which claims round half to even (before it, half up); blank: the sheet's today. */
    public static final String POLICY_DATE = "policy-date";

    /** The date from which (the sheet's today on or after it) an opened claim is numbered within its period; blank: off. */
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";

    /** The default date of a new claim while set, in place of the sheet's today; blank: off (undated). */
    public static final String ENTRY_DATE = "entry-date";

    /** The whole days after a period's to-date before a change of today closes it; blank: off (undated). */
    public static final String GRACE_DAYS = "grace-days";

    /** The whole days since a claim's previous reminder at which reminding it escalates it; blank: off (undated). */
    public static final String ESCALATE_AFTER = "escalate-after";

    /** The whole days a REVIEW claim may wait from its review day before it is review-late; blank: none (undated). */
    public static final String REVIEW_SLA = "review-sla";
    /** The whole days a PENDING claim may wait from its pending day before it is pending-late; blank: none (undated). */
    public static final String PENDING_SLA = "pending-sla";

    /** The score at or above which a person is in the MID band (whole number); blank: none (undated). */
    public static final String SCORE_MID = "score-mid";

    /** The score at or above which a person is in the HIGH band (whole number); blank: none (undated). */
    public static final String SCORE_HIGH = "score-high";

    /** While "on", a change of today writes each person's score on the day being left (SCORE); blank: off (undated). */
    public static final String SCORE_LOG = "score-log";

    /** The most OPEN or PENDING claims a person may have (whole number); blank: none (undated). */
    public static final String MAX_OPEN = "max-open";

    /** The most OPEN or PENDING claims a person may have; empty: none. */
    public java.util.Optional<Integer> maxOpen(String sheetId) {
        return get(sheetId, MAX_OPEN).filter(v -> !v.isBlank()).map(Integer::valueOf);
    }

    /** The pot shared out among a balanced pool's members (two decimals); blank: none (undated). */
    public static final String POT = "pot";

    /** The due-total above which a person is alerted (two decimals); blank: off (undated). */
    public static final String ALERT_THRESHOLD = "alert-threshold";

    /** The sheet whose rates fill the dates this sheet has no rate in force for (a sheet id); blank: none (undated). */
    public static final String PARENT = net.officefloor.hq.app.rate.RateRepository.PARENT_KEY;

    /** Whether the score log switch is on. */
    public boolean scoreLog(String sheetId) {
        return get(sheetId, SCORE_LOG).map("on"::equals).orElse(false);
    }

    /** The month (1 to 12) a fiscal year starts in; blank: 1 (undated). */
    public static final String FISCAL_START_MONTH = "fiscal-start-month";

    /** The most a person's due-total can be (two decimals); blank: no cap. */
    public static final String CAP = "cap";

    /** The due above which a claim of a date cannot be settled or approved without a proof (two decimals); blank: none. */
    public static final String PROOF_THRESHOLD = "proof-threshold";

    /** The kinds of proof, comma separated, a claim above the proof threshold needs one of each of; blank: none (undated). */
    public static final String PROOF_KINDS = "proof-kinds";
    /** The grade a new person takes when added without one (quick-add, an import line with a blank grade); blank: A (undated). */
    public static final String DEFAULT_GRADE = "default-grade";
    /** The grade a new person takes while no default grade is set. */
    public static final String FALLBACK_GRADE = "A";

    /** The kinds a proof can be. */
    public static final List<String> PROOF_KIND_LIST = List.of("receipt", "photo");

    /** The due above which a claim of a date cannot be opened with an empty note (two decimals); blank: none. */
    public static final String NOTE_THRESHOLD = "note-threshold";

    /** The due above which a claim of a date goes to REVIEW when opened, instead of OPEN (two decimals); blank: none. */
    public static final String REVIEW_THRESHOLD = "review-threshold";

    /** How a claim of a date rounds its live figures: half-up or half-even (dated; blank: none, the policy date decides). */
    public static final String ROUNDING = "rounding";

    /** The rounding modes a sheet may set. */
    public static final List<String> ROUNDING_MODES = List.of("half-up", "half-even");

    /** The actions whose permitted roles are set (setting perm-<action>, undated). */
    public static final List<String> PERM_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    /** The key of an action's permitted roles. */
    public static String permKey(String action) {
        return "perm-" + action;
    }

    /** The standing rule for an action whose permission entry is blank. */
    public static List<Role> defaultPermitted(String action) {
        return switch (action) {
            case "reassign", "reopen" -> List.of(Role.STEWARD);
            default -> List.of(Role.CLERK, Role.STEWARD);
        };
    }

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The setting's value (empty: blank). */
    public Optional<String> get(String sheetId, String key) {
        return jdbc.query("SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, key).stream().findFirst();
    }

    /** The month (1 to 12) the sheet's fiscal year starts in; 1 unless set. */
    public int fiscalStartMonth(String sheetId) {
        return get(sheetId, FISCAL_START_MONTH).filter(v -> v.matches("\\d{1,2}")).map(Integer::parseInt).orElse(1);
    }

    /** The sheet's parent sheet ("" for none); not dated, so read from the live store also while shown as of a date. */
    public String parent(String sheetId) {
        return jdbc.query("SELECT setting_value FROM PUBLIC.sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, PARENT).stream().findFirst().orElse("");
    }

    /** The sheets naming this sheet as their parent, in id order; read from the live store. */
    public List<String> children(String sheetId) {
        return jdbc.query("SELECT sheet_id FROM PUBLIC.sheet_setting WHERE setting_key = ? AND setting_value = ? ORDER BY sheet_id",
                (rs, n) -> rs.getString(1), PARENT, sheetId);
    }

    /** Set the setting (blank removes it). */
    public void set(String sheetId, String key, String value) {
        jdbc.update("DELETE FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?", sheetId, key);
        if (value != null && !value.isEmpty()) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, setting_value) VALUES (?, ?, ?)",
                    sheetId, key, value);
        }
    }

    /** The settings that carry a figure: each is dated, kept as values from from-dates. */
    public static final List<String> DATED = List.of(CLERK_LIMIT, FLOOR, TERMS, termsKey("A"), termsKey("B"),
            termsKey("C"), LATE_PCT, CAP, PROOF_THRESHOLD, NOTE_THRESHOLD, graceKey("A"), graceKey("B"), graceKey("C"),
            proofKey("A"), proofKey("B"), proofKey("C"), ROUNDING, REVIEW_THRESHOLD, clerkKey("A"), clerkKey("B"), clerkKey("C"));

    /** Whether the key is a dated setting. */
    public static boolean isDated(String key) {
        return DATED.contains(key);
    }

    /** A dated setting's recorded values, by from-date ('' for a blank value). */
    public NavigableMap<LocalDate, String> history(String sheetId, String key) {
        NavigableMap<LocalDate, String> m = new TreeMap<>();
        jdbc.query("SELECT from_date, setting_value FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ?",
                rs -> {
                    m.put(rs.getObject(1, LocalDate.class), rs.getString(2));
                }, sheetId, key);
        return m;
    }

    /** Every dated setting's recorded values on the sheet, by key then from-date. */
    public Map<String, NavigableMap<LocalDate, String>> histories(String sheetId) {
        Map<String, NavigableMap<LocalDate, String>> m = new LinkedHashMap<>();
        for (String key : DATED) {
            m.put(key, new TreeMap<>());
        }
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting_dated WHERE sheet_id = ?",
                rs -> {
                    m.computeIfAbsent(rs.getString(1), k -> new TreeMap<>())
                            .put(rs.getObject(2, LocalDate.class), rs.getString(3));
                }, sheetId);
        return m;
    }

    /** Record a dated setting's value from a from-date (replacing a value already recorded from that date). */
    public void setFrom(String sheetId, String key, LocalDate from, String value) {
        jdbc.update("DELETE FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ? AND from_date = ?",
                sheetId, key, from);
        jdbc.update("INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value) VALUES (?, ?, ?, ?)",
                sheetId, key, from, value == null ? "" : value);
    }

    /** The value in force on a date: the latest from-date on or before it (empty: none recorded then, or blank). */
    public static Optional<String> on(NavigableMap<LocalDate, String> history, LocalDate date) {
        if (date == null) {
            return Optional.empty();
        }
        Map.Entry<LocalDate, String> e = history.floorEntry(date);
        return e == null || e.getValue().isEmpty() ? Optional.empty() : Optional.of(e.getValue());
    }

    /** The sheet's today (null when there is no sheet). */
    public LocalDate today(String sheetId) {
        return jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, n) -> rs.getObject(1, LocalDate.class), sheetId)
                .stream().findFirst().orElse(null);
    }

    /** A dated setting's value in force on the sheet's today (empty: none, or blank). */
    public Optional<String> current(String sheetId, String key) {
        return on(history(sheetId, key), today(sheetId));
    }

    /** The clerk limit in force on a date (empty: no limit). */
    public Optional<BigDecimal> clerkLimit(String sheetId, LocalDate date) {
        return on(history(sheetId, CLERK_LIMIT), date).map(BigDecimal::new);
    }

    /**
     * The clerk limit of a claim of a date whose person holds a grade: the grade's own limit in force on the date when
     * one is set, else the sheet's in force on the date (empty: no limit).
     */
    public Optional<BigDecimal> clerkLimit(String sheetId, String grade, LocalDate date) {
        if (grade != null) {
            Optional<BigDecimal> own = on(history(sheetId, clerkKey(grade)), date).map(BigDecimal::new);
            if (own.isPresent()) return own;
        }
        return clerkLimit(sheetId, date);
    }

    /** The settings versioned together as the sheet's policy: every change to one of them is a new policy version. */
    public static final List<String> POLICY = List.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT, CLERK_LIMIT);

    /** Whether the key is one of the policy settings. */
    public static boolean isPolicy(String key) {
        return POLICY.contains(key);
    }

    /** Record a change to a policy setting as the sheet's next policy version (a null from-date counts always). */
    public void addPolicyVersion(String sheetId, String key, LocalDate from, String value) {
        jdbc.update("INSERT INTO policy_version (sheet_id, version_no, setting_key, from_date, setting_value)"
                + " SELECT ?, COALESCE(MAX(version_no), 0) + 1, ?, ?, ? FROM policy_version WHERE sheet_id = ?",
                sheetId, key, from, value == null ? "" : value, sheetId);
    }

    /** The from-dates of the sheet's policy versions, in version order (null: no from-date). */
    public List<LocalDate> policyVersions(String sheetId) {
        return jdbc.query("SELECT from_date FROM policy_version WHERE sheet_id = ? ORDER BY version_no",
                (rs, n) -> rs.getObject(1, LocalDate.class), sheetId);
    }

    /** One policy version: its number, from-date (null: none), setting key and value. */
    public record PolicyVersion(int version, LocalDate from, String key, String value) {
    }

    /** The sheet's policy versions, oldest first. */
    public List<PolicyVersion> policyVersionList(String sheetId) {
        return jdbc.query("SELECT version_no, from_date, setting_key, setting_value FROM policy_version WHERE sheet_id = ?"
                + " ORDER BY version_no", (rs, n) -> new PolicyVersion(rs.getInt(1), rs.getObject(2, LocalDate.class),
                        rs.getString(3), rs.getString(4)), sheetId);
    }

    /** The dates of the sheet's claims (null: none). */
    public List<LocalDate> claimDates(String sheetId) {
        return jdbc.query("SELECT claim_date FROM claim WHERE sheet_id = ?",
                (rs, n) -> rs.getObject(1, LocalDate.class), sheetId);
    }

    /** The policy version in force on a date: how many versions have a from-date on or before it (or none). */
    public static int policyVersionOn(List<LocalDate> versions, LocalDate date) {
        int n = 0;
        for (LocalDate from : versions) {
            if (from == null || (date != null && !from.isAfter(date))) n++;
        }
        return n;
    }

    /** The alert threshold: a person's due-total above it is alerted (empty: off; undated). */
    public Optional<BigDecimal> alertThreshold(String sheetId) {
        return jdbc.query("SELECT setting_value FROM PUBLIC.sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, ALERT_THRESHOLD).stream().findFirst()
                .filter(v -> !v.isBlank()).map(BigDecimal::new);
    }

    /** The cap by date: the most a person's due-total can be, as in force on a date (null: no cap). */
    public Function<LocalDate, BigDecimal> capOn(String sheetId) {
        NavigableMap<LocalDate, String> h = history(sheetId, CAP);
        return date -> on(h, date).map(BigDecimal::new).orElse(null);
    }

    /** The grade a new person takes when added without one: the default grade, or A while it is blank or retired. */
    public String defaultGrade(String sheetId) {
        String v = get(sheetId, DEFAULT_GRADE).orElse("");
        return v.isBlank() || isRetiredGrade(sheetId, v) ? FALLBACK_GRADE : v;
    }

    /** The proof kinds the sheet lists (empty: none). */
    public List<String> proofKinds(String sheetId) {
        String v = get(sheetId, PROOF_KINDS).orElse("");
        return v.isBlank() ? List.of() : List.of(v.split(","));
    }

    /** The proof threshold in force on a date (empty: none). */
    public Optional<BigDecimal> proofThreshold(String sheetId, LocalDate date) {
        return on(history(sheetId, PROOF_THRESHOLD), date).map(BigDecimal::new);
    }

    /**
     * The proof threshold of a claim of a date whose person holds a grade on that date: the grade's own threshold in
     * force on the date when one is set, else the sheet's (empty: none).
     */
    public Optional<BigDecimal> proofThreshold(String sheetId, String grade, LocalDate date) {
        if (grade != null) {
            Optional<BigDecimal> own = on(history(sheetId, proofKey(grade)), date).map(BigDecimal::new);
            if (own.isPresent()) return own;
        }
        return proofThreshold(sheetId, date);
    }

    /** The note threshold in force on a date (empty: none). */
    public Optional<BigDecimal> noteThreshold(String sheetId, LocalDate date) {
        return on(history(sheetId, NOTE_THRESHOLD), date).map(BigDecimal::new);
    }

    /** The review threshold in force on a date (empty: none). */
    public Optional<BigDecimal> reviewThreshold(String sheetId, LocalDate date) {
        return on(history(sheetId, REVIEW_THRESHOLD), date).map(BigDecimal::new);
    }

    /** The floor by date: the least a live due can be for a claim of that date (1.00 before any from-date). */
    public Function<LocalDate, BigDecimal> floor(String sheetId) {
        NavigableMap<LocalDate, String> h = history(sheetId, FLOOR);
        return date -> new BigDecimal(on(h, date).orElse(DEFAULT_FLOOR));
    }

    /** The sheet's terms in force on a date: the days after its date by which a claim of that date is due (14 before any from-date). */
    public int terms(String sheetId, LocalDate date) {
        return on(history(sheetId, TERMS), date).map(Integer::parseInt).orElse(DEFAULT_TERMS);
    }

    /** The terms of a grade on a date: its own (terms-<grade>) in force then when set, else the sheet's terms then. */
    public int termsFor(String sheetId, String grade, LocalDate date) {
        return on(history(sheetId, termsKey(grade)), date).map(Integer::parseInt)
                .orElseGet(() -> terms(sheetId, date));
    }

    /**
     * A claim's due-by as fixed when it is created: the terms-th business day after its date, the terms being those in
     * force on the day it is created (the sheet's today now): the person's own then when they have them, else those of
     * the grade they had then, else the sheet's then; business days skip every Saturday, Sunday and the sheet's holidays
     * now. A null person is a new one: the default grade, without terms of their own.
     */
    public LocalDate dueBy(String sheetId, net.officefloor.hq.app.person.Person person, LocalDate date) {
        LocalDate on = createdOn(sheetId, date);
        String grade = person == null ? defaultGrade(sheetId) : person.gradeOn(on);
        Integer personTerms = person == null ? null : person.termsOn(on);
        return businessDaysAfter(date, personTerms != null ? personTerms : termsFor(sheetId, grade, on), holidays(sheetId));
    }

    /** The day a claim created now is created on: the sheet's today (the claim's date when the sheet has none). */
    private LocalDate createdOn(String sheetId, LocalDate date) {
        List<LocalDate> today = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, n) -> rs.getObject(1, LocalDate.class), sheetId);
        return today.isEmpty() || today.get(0) == null ? date : today.get(0);
    }

    /** The terms-th business day after a date, counting forward from the day after it and skipping every Saturday, Sunday and holiday (terms 0: the date itself). */
    public static LocalDate businessDaysAfter(LocalDate date, int terms, java.util.Set<LocalDate> holidays) {
        LocalDate due = date;
        for (int left = terms; left > 0; ) {
            due = due.plusDays(1);
            if (isBusinessDay(due, holidays)) {
                left--;
            }
        }
        return due;
    }

    /** How many business days fall after {@code date} up to and including {@code dueBy} (0 when it is not after the date): the terms a due-by was fixed with. */
    public static int businessDaysBetween(LocalDate date, LocalDate dueBy, java.util.Set<LocalDate> holidays) {
        int days = 0;
        for (LocalDate d = date.plusDays(1); !d.isAfter(dueBy); d = d.plusDays(1)) {
            if (isBusinessDay(d, holidays)) {
                days++;
            }
        }
        return days;
    }

    /** Whether a day is a business day: not a Saturday, Sunday or one of the holidays. */
    public static boolean isBusinessDay(LocalDate day, java.util.Set<LocalDate> holidays) {
        java.time.DayOfWeek d = day.getDayOfWeek();
        return d != java.time.DayOfWeek.SATURDAY && d != java.time.DayOfWeek.SUNDAY && !holidays.contains(day);
    }

    /** The sheet's holidays, by date. */
    public java.util.SortedSet<LocalDate> holidays(String sheetId) {
        return new java.util.TreeSet<>(jdbc.query("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ?",
                (rs, n) -> rs.getObject(1, LocalDate.class), sheetId));
    }

    /** The sheet's retired grades. */
    public java.util.SortedSet<String> retiredGrades(String sheetId) {
        return new java.util.TreeSet<>(jdbc.query("SELECT grade FROM sheet_retired_grade WHERE sheet_id = ?",
                (rs, n) -> rs.getString(1), sheetId));
    }

    /** Whether the grade is retired on the sheet. */
    public boolean isRetiredGrade(String sheetId, String grade) {
        return retiredGrades(sheetId).contains(grade);
    }

    /** Retire a grade on the sheet. */
    public void retireGrade(String sheetId, String grade) {
        jdbc.update("INSERT INTO sheet_retired_grade (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** The sheet's grades, in order: A, B and C, then the ones added to it, oldest first. */
    public List<String> grades(String sheetId) {
        List<String> out = new java.util.ArrayList<>(GRADES);
        out.addAll(jdbc.query("SELECT grade FROM PUBLIC.sheet_grade WHERE sheet_id = ? ORDER BY position",
                (rs, n) -> rs.getString(1), sheetId));
        return out;
    }

    /** Whether the grade is one of the sheet's grades. */
    public boolean isGrade(String sheetId, String grade) {
        return grade != null && grades(sheetId).contains(grade);
    }

    /** Add a grade to the sheet's grades, after the ones it has. */
    public void addGrade(String sheetId, String grade) {
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade, position) SELECT ?, ?, COALESCE(MAX(position), 0) + 1"
                + " FROM sheet_grade WHERE sheet_id = ?", sheetId, grade, sheetId);
    }

    /** Add a date to the sheet's holidays. */
    public void addHoliday(String sheetId, LocalDate date) {
        jdbc.update("INSERT INTO sheet_holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, date);
    }

    /** The sheet's void reasons, in the order added. */
    public java.util.List<String> voidReasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM sheet_void_reason WHERE sheet_id = ? ORDER BY position",
                String.class, sheetId);
    }

    /** Add a reason (trimmed, not yet on the list) to the end of the sheet's void reasons. */
    public void addVoidReason(String sheetId, String reason) {
        jdbc.update("INSERT INTO sheet_void_reason (sheet_id, reason, position) VALUES (?, ?,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM sheet_void_reason WHERE sheet_id = ?))", sheetId, reason, sheetId);
    }

    /** The late percent by date: charged on an overdue claim for each full 30-day boundary falling on that date (0.00 before any from-date). */
    public Function<LocalDate, BigDecimal> latePct(String sheetId) {
        NavigableMap<LocalDate, String> h = history(sheetId, LATE_PCT);
        return date -> new BigDecimal(on(h, date).orElse(DEFAULT_LATE_PCT));
    }

    /** The policy date as set (empty: blank, so the sheet's today). */
    public Optional<LocalDate> policyDate(String sheetId) {
        return get(sheetId, POLICY_DATE).map(LocalDate::parse);
    }

    /** The period numbering from-date as set (empty: blank, so off). */
    public Optional<LocalDate> periodNumberingFrom(String sheetId) {
        return get(sheetId, PERIOD_NUMBERING_FROM).map(LocalDate::parse);
    }

    /** The entry date as set (empty: blank, so off). */
    public Optional<LocalDate> entryDate(String sheetId) {
        return get(sheetId, ENTRY_DATE).map(LocalDate::parse);
    }

    /** The date a new claim takes when none is given: the entry date while set, else {@code today}. */
    public LocalDate newClaimDate(String sheetId, LocalDate today) {
        return entryDate(sheetId).orElse(today);
    }

    /** The escalation gap in days as set (empty: blank, so no escalation). */
    public Optional<Integer> escalateAfter(String sheetId) {
        return get(sheetId, ESCALATE_AFTER).filter(v -> v.matches("\\d+")).map(Integer::parseInt);
    }

    /** The grace days as set (empty: blank, so no auto close). */
    public Optional<Integer> graceDays(String sheetId) {
        return get(sheetId, GRACE_DAYS).map(Integer::parseInt);
    }

    /** What makes the late charge on the sheet as of {@code today}. */
    public Dues.Late late(String sheetId, LocalDate today) {
        return new Dues.Late(today, latePct(sheetId), policyDate(sheetId).orElse(today), graceOf(sheetId), roundingOn(sheetId));
    }

    /** The rounding mode by date: the one in force on a claim's date (null: none, the policy date decides). */
    public Function<LocalDate, java.math.RoundingMode> roundingOn(String sheetId) {
        NavigableMap<LocalDate, String> h = history(sheetId, ROUNDING);
        return date -> roundingMode(on(h, date).orElse(null));
    }

    /** The rounding mode a setting value names (null: blank or none). */
    public static java.math.RoundingMode roundingMode(String value) {
        if ("half-up".equals(value)) return java.math.RoundingMode.HALF_UP;
        if ("half-even".equals(value)) return java.math.RoundingMode.HALF_EVEN;
        return null;
    }

    /**
     * The grace days of a claim: those of its person's grade in force on the claim's date, as in force on that date
     * (0: none). Read from the store once, when first asked.
     */
    public java.util.function.ToIntFunction<net.officefloor.hq.app.claim.Claim> graceOf(String sheetId) {
        Map<String, NavigableMap<LocalDate, String>> grace = new LinkedHashMap<>();
        for (String g : GRADES) {
            grace.put(g, history(sheetId, graceKey(g)));
        }
        if (grace.values().stream().allMatch(Map::isEmpty)) {
            return c -> 0;
        }
        Map<Long, List<GradeAt>> grades = new java.util.HashMap<>();
        jdbc.query("SELECT pg.person_id, pg.from_date, pg.grade FROM person_grade pg JOIN person p ON p.id = pg.person_id"
                + " WHERE p.sheet_id = ?", rs -> {
                    grades.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new GradeAt(rs.getObject(2, LocalDate.class), rs.getString(3)));
                }, sheetId);
        return c -> {
            String grade = gradeOn(grades.getOrDefault(c.personId(), List.of()), c.date());
            NavigableMap<LocalDate, String> h = grade == null ? null : grace.get(grade);
            return h == null ? 0 : on(h, c.date()).map(Integer::parseInt).orElse(0);
        };
    }

    /** A grade a person holds from a date (null: from the beginning). */
    private record GradeAt(LocalDate from, String grade) {
    }

    /** The grade in force on a date: the one with the latest from-date on or before it (null: none recorded). */
    private static String gradeOn(List<GradeAt> grades, LocalDate date) {
        GradeAt best = null;
        for (GradeAt g : grades) {
            if (g.from() != null && date != null && g.from().isAfter(date)) continue;
            if (best == null || (best.from() != null ? g.from() != null && g.from().isAfter(best.from()) : g.from() != null)) {
                best = g;
            }
        }
        return best == null ? null : best.grade();
    }

    /** Every setting on the sheet, by key; one not set is absent. */
    public Map<String, String> all(String sheetId) {
        Map<String, String> m = new LinkedHashMap<>();
        jdbc.query("SELECT setting_key, setting_value FROM sheet_setting WHERE sheet_id = ? ORDER BY setting_key",
                rs -> {
                    m.put(rs.getString(1), rs.getString(2));
                }, sheetId);
        return m;
    }

    /** The error shown when a viewer tries to change anything. */
    public static final String VIEWER_REFUSED = "A viewer can change nothing on this sheet";

    /** The error shown when anyone tries to change an archived sheet. */
    public static final String ARCHIVED_REFUSED = "This sheet is archived: nothing on it can be changed";

    /** Whether the sheet is archived: everything on it stays visible and nothing can be changed. */
    public boolean isArchived(String sheetId) {
        if (sheetId == null) return false;
        return jdbc.query("SELECT archived FROM sheet WHERE id = ?", (rs, n) -> rs.getBoolean(1), sheetId.trim())
                .stream().findFirst().orElse(false);
    }

    /** Whether the user is a viewer on the sheet, who may see everything and change nothing. */
    public boolean isViewer(String sheetId, String user) {
        if (sheetId == null || user == null || user.isBlank()) return false;
        return roleOf(sheetId.trim(), user.trim()) == Role.VIEWER;
    }

    /**
     * The user's role on the sheet in every rule: the role assigned (clerk when none, or restricted), or steward while the sheet's
     * today is inside a delegation of the steward role to the user.
     */
    public Role roleOf(String sheetId, String user) {
        Role assigned = assignedRoleOf(sheetId, user);
        if (assigned != Role.STEWARD && delegatorOf(sheetId, user).isPresent()) {
            return Role.STEWARD;
        }
        // A restricted user takes every action as a clerk does; the role only narrows the people list they see.
        return assigned == Role.RESTRICTED ? Role.CLERK : assigned;
    }

    /**
     * The steward who delegated the steward role to the user, when the user is not a steward by role and the sheet's
     * today is inside a delegation to them (the latest made, when more than one is).
     */
    public Optional<String> delegatorOf(String sheetId, String user) {
        if (sheetId == null || user == null) return Optional.empty();
        LocalDate today = today(sheetId);
        if (today == null) return Optional.empty();
        return jdbc.query("SELECT delegator FROM sheet_delegation WHERE sheet_id = ? AND user_name = ?"
                + " AND from_date <= ? AND to_date >= ? ORDER BY id DESC",
                (rs, n) -> rs.getString(1), sheetId, user, today, today).stream().findFirst();
    }

    /** Record a delegation of the steward role by a steward to a user name, for an inclusive range. */
    public void addDelegation(String sheetId, String delegator, String user, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, delegator, user_name, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                sheetId, delegator, user, from, to);
    }

    /** The delegations made on the sheet, in the order they were made. */
    public List<DelegationResponse> delegations(String sheetId) {
        return jdbc.query("SELECT delegator, user_name, from_date, to_date FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new DelegationResponse(rs.getString(1), rs.getString(2),
                        rs.getObject(3, LocalDate.class).toString(), rs.getObject(4, LocalDate.class).toString()),
                sheetId);
    }

    /** The role assigned to the user on the sheet, ignoring delegations: clerk when none is assigned. */
    public Role assignedRoleOf(String sheetId, String user) {
        return jdbc.query("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                (rs, n) -> Role.parse(rs.getString(1)).orElse(Role.CLERK), sheetId, user)
                .stream().findFirst().orElse(Role.CLERK);
    }

    /** Whether the user's role on the sheet may take the action: the roles set for it, or the standing rule when blank. */
    public boolean permits(String sheetId, String action, String user) {
        Role role = roleOf(sheetId, user);
        String set = get(sheetId, permKey(action)).orElse("").trim();
        if (set.isEmpty()) {
            return defaultPermitted(action).contains(role);
        }
        for (String part : set.split(",")) {
            if (Role.parse(part).orElse(null) == role) return true;
        }
        return false;
    }

    /** Each action's permitted roles as set on the sheet ("" for the standing rule), by action. */
    public Map<String, String> perms(String sheetId) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String action : PERM_ACTIONS) {
            m.put(action, get(sheetId, permKey(action)).orElse(""));
        }
        return m;
    }

    /** Assign (insert or replace) the user's role on the sheet. */
    public void setRole(String sheetId, String user, Role role) {
        jdbc.update("DELETE FROM sheet_role WHERE sheet_id = ? AND user_name = ?", sheetId, user);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role) VALUES (?, ?, ?)", sheetId, user, role.label());
    }

    /** The roles assigned on the sheet, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, n) -> new RoleResponse(rs.getString(1), rs.getString(2)), sheetId);
    }
}
