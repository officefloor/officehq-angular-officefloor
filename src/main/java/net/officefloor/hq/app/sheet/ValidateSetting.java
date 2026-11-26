package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a setting change: the key is clerk-limit, its value blank (no limit) or 0 or more with at most two
 * decimals; or floor, its value 0 or more with at most two decimals (never blank); or terms, a whole number of days
 * (0 to 9999, never blank); or terms-A, terms-B or terms-C, a grade's own terms (0 to 9999 days; blank clears them,
 * so the grade uses the sheet's terms); or late-pct, a percent 0 or more with at most two decimals (never blank); or policy-date or
 * period-numbering-from, blank or a date (yyyy-mm-dd); or cap, proof-threshold, note-threshold or review-threshold, blank (none) or 0 or more with at most two decimals.
 * Or perm-open, perm-settle, perm-void, perm-reassign, perm-close, perm-reopen or perm-today: blank (the standing rule) or a comma
 * separated list of roles (clerk, steward) that may take that action.
 * Or grace-days, blank (off) or a whole number of days (0 to 9999).
 * Or escalate-after, the escalation gap: blank (off) or a whole number of days (0 to 9999), not dated.
 * Or review-sla, the review SLA: blank (none) or a whole number of days (0 to 9999), not dated.
 * Or max-open, the maximum of OPEN or PENDING claims per person: blank (none) or a whole number (0 to 9999), not dated.
 * Or grace-A, grace-B or grace-C, a grade's grace days (dated; blank: none), 0 to 9999.
 * Or proof-threshold-A, proof-threshold-B or proof-threshold-C, a grade's proof threshold (dated; blank: none, the sheet's applies).
 * Or clerk-limit-A, clerk-limit-B or clerk-limit-C, a grade's clerk limit (dated; blank: none, the sheet's applies).
 * Or parent, blank (none) or the id of the parent sheet (not dated; checked against the store when applied).
 * Or pot, blank (none) or 0 or more with at most two decimals (not dated).
 * Or alert-threshold, blank (off) or 0 or more with at most two decimals (not dated).
 * Or proof-kinds, blank (none) or a comma separated list of proof kinds (receipt, photo) (not dated).
 * Or fiscal-start-month, a whole number 1 to 12 (not dated; never blank).
 * Or rounding, blank (none: the policy date decides) or half-up or half-even (dated).
 * Or default-grade, blank (A) or one of the grades A, B or C (not dated).
 * Or score-mid or score-high, a score threshold: blank (none) or a whole number, -99999 to 99999 (not dated).
 * Or score-log, the score log switch: blank (off) or on (not dated).
 * Or entry-date, blank (off) or a date (yyyy-mm-dd): while set, the default date of a new claim.
 * All but the policy date, entry date, grace days, period numbering from and permissions may carry a from-date (blank or yyyy-mm-dd).
 */
public class ValidateSetting {
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String CAP = "cap";
    public static final String PROOF_THRESHOLD = "proof-threshold";
    public static final String NOTE_THRESHOLD = "note-threshold";
    public static final String REVIEW_THRESHOLD = "review-threshold";
    public static final String FLOOR = "floor";
    public static final String ROUNDING = "rounding";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String POLICY_DATE = "policy-date";
    public static final String PERIOD_NUMBERING_FROM = "period-numbering-from";
    public static final String GRACE_DAYS = "grace-days";
    public static final String ESCALATE_AFTER = "escalate-after";
    public static final String REVIEW_SLA = "review-sla";
    public static final String PENDING_SLA = "pending-sla";
    public static final String MAX_OPEN = "max-open";
    public static final String ENTRY_DATE = "entry-date";
    public static final String POT = "pot";
    public static final String ALERT_THRESHOLD = "alert-threshold";
    public static final String PARENT = "parent";
    public static final String FISCAL_START_MONTH = "fiscal-start-month";
    public static final String PROOF_KINDS = "proof-kinds";
    public static final String DEFAULT_GRADE = "default-grade";
    public static final String SCORE_MID = "score-mid";
    public static final String SCORE_HIGH = "score-high";
    public static final String SCORE_LOG = "score-log";

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody SettingRequest request,
            SheetRepository repository, Out<ValidSetting> setting)
            throws InvalidSettingException {
        String key = request == null || request.key() == null ? "" : request.key().trim();
        String text = request == null || request.value() == null ? "" : request.value().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        ValidSetting valid = parse(key, text);
        if (DEFAULT_GRADE.equals(key) && !text.isEmpty() && !repository.isGrade(sheetId, text)) {
            throw new InvalidSettingException("A default grade must be blank (A) or one of the sheet's grades");
        }
        if (fromText.isEmpty()) {
            setting.set(valid);
            return;
        }
        if (!valid.dated()) {
            throw new InvalidSettingException("The policy date, entry date, period numbering from, grace days, escalation gap, review SLA, pending SLA, maximum of open claims, pot, alert threshold, score thresholds, score log, parent, proof kinds, default grade, fiscal year start month and permissions are not dated");
        }
        try {
            if (!fromText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new java.time.format.DateTimeParseException("bad", fromText, 0);
            }
            setting.set(new ValidSetting(valid.key(), valid.value(), valid.date(), java.time.LocalDate.parse(fromText)));
        } catch (java.time.format.DateTimeParseException e) {
            throw new InvalidSettingException("A from-date must be blank or a date (yyyy-mm-dd)");
        }
    }

    private static ValidSetting parse(String key, String text) throws InvalidSettingException {
        if (FISCAL_START_MONTH.equals(key)) {
            if (!text.matches("\\d{1,2}") || Integer.parseInt(text) < 1 || Integer.parseInt(text) > 12) {
                throw new InvalidSettingException("A fiscal year start month must be a whole number, 1 to 12");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (PROOF_KINDS.equals(key)) {
            java.util.LinkedHashSet<String> kinds = new java.util.LinkedHashSet<>();
            if (!text.isEmpty()) {
                for (String k : text.split(",", -1)) {
                    String kind = k.trim().toLowerCase(java.util.Locale.ROOT);
                    if (!ProofKinds.ALL.contains(kind)) {
                        throw new InvalidSettingException("Proof kinds must be blank or a comma separated list of kinds (receipt, photo)");
                    }
                    kinds.add(kind);
                }
            }
            return ValidSetting.proofKinds(String.join(",", kinds));
        }
        if (SCORE_LOG.equals(key)) {
            String v = text.toLowerCase(java.util.Locale.ROOT);
            if (!v.isEmpty() && !"on".equals(v)) {
                throw new InvalidSettingException("The score log must be blank (off) or on");
            }
            return ValidSetting.scoreLog(v);
        }
        if (DEFAULT_GRADE.equals(key)) {
            if (!text.isEmpty() && !text.matches("[A-Z]{1,3}")) {
                throw new InvalidSettingException("A default grade must be blank (A) or one of the sheet's grades");
            }
            return ValidSetting.defaultGrade(text);
        }
        if (PARENT.equals(key)) {
            if (text.length() > 200) {
                throw new InvalidSettingException("A parent sheet id must be at most 200 characters");
            }
            return ValidSetting.parentSheet(text);
        }
        if (Permissions.actionOf(key) != null) {
            if (text.isEmpty()) {
                return ValidSetting.permission(key, "");
            }
            java.util.LinkedHashSet<String> roles = new java.util.LinkedHashSet<>();
            for (String r : text.split(",", -1)) {
                String role = r.trim().toLowerCase(java.util.Locale.ROOT);
                if (!ValidateRole.ACTING_ROLES.contains(role)) {
                    throw new InvalidSettingException("A permission must be blank or a comma separated list of roles (clerk, steward)");
                }
                roles.add(role);
            }
            return ValidSetting.permission(key, String.join(",", roles));
        }
        if (GRACE_DAYS.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("Grace days must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (SCORE_MID.equals(key) || SCORE_HIGH.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("-?\\d{1,5}")) {
                throw new InvalidSettingException("A score threshold must be blank or a whole number");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (ESCALATE_AFTER.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("An escalation gap must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (REVIEW_SLA.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("A review SLA must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (PENDING_SLA.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("A pending SLA must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (MAX_OPEN.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("A maximum of open claims must be blank or a whole number, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (TERMS.equals(key)) {
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("Terms must be a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (GradeTerms.gradeOf(key) != null) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("Terms must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (GradeGrace.gradeOf(key) != null) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,4}")) {
                throw new InvalidSettingException("Grace days must be blank or a whole number of days, 0 to 9999");
            }
            return new ValidSetting(key, new BigDecimal(Integer.parseInt(text)));
        }
        if (POLICY_DATE.equals(key) || PERIOD_NUMBERING_FROM.equals(key) || ENTRY_DATE.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null, null);
            }
            try {
                if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    throw new java.time.format.DateTimeParseException("bad", text, 0);
                }
                return new ValidSetting(key, null, java.time.LocalDate.parse(text));
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSettingException((POLICY_DATE.equals(key) ? "A policy date" : ENTRY_DATE.equals(key) ? "An entry date" : "Period numbering from")
                        + " must be blank or a date (yyyy-mm-dd)");
            }
        }
        if (LATE_PCT.equals(key)) {
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A late percent must be 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (PROOF_THRESHOLD.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A proof threshold must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (GradeClerkLimit.gradeOf(key) != null) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d+(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A clerk limit must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (GradeProofThreshold.gradeOf(key) != null) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A proof threshold must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (NOTE_THRESHOLD.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A note threshold must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (REVIEW_THRESHOLD.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A review threshold must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (POT.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A pot must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (ALERT_THRESHOLD.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("An alert threshold must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (CAP.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            if (!text.matches("\\d{1,15}(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A cap must be blank or 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (ROUNDING.equals(key)) {
            if (text.isEmpty()) {
                return new ValidSetting(key, null);
            }
            BigDecimal code = RoundingSetting.code(text);
            if (code == null) {
                throw new InvalidSettingException("A rounding mode must be blank, half-up or half-even");
            }
            return new ValidSetting(key, code);
        }
        if (FLOOR.equals(key)) {
            if (!text.matches("\\d+(\\.\\d{1,2})?")) {
                throw new InvalidSettingException("A floor must be 0.00 or more with at most two decimals");
            }
            return new ValidSetting(key, new BigDecimal(text).setScale(2));
        }
        if (!CLERK_LIMIT.equals(key)) {
            throw new InvalidSettingException("Unknown setting");
        }
        if (text.isEmpty()) {
            return new ValidSetting(key, null);
        }
        if (!text.matches("\\d+(\\.\\d{1,2})?")) {
            throw new InvalidSettingException("A clerk limit must be 0.00 or more with at most two decimals");
        }
        return new ValidSetting(key, new BigDecimal(text).setScale(2));
    }
}
