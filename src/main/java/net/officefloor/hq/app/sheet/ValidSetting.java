package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated setting change: the key and its value, null when cleared; a date setting carries its date instead.
 *  {@code from} is the from-date given for a dated setting, null when none was (it then applies from the sheet's
 *  today). */
public record ValidSetting(String key, BigDecimal value, LocalDate date, LocalDate from, String roles, String parent) {
    public ValidSetting(String key, BigDecimal value, LocalDate date, LocalDate from, String roles) {
        this(key, value, date, from, roles, null);
    }

    /** The parent sheet setting: the parent's id (blank: none). */
    public static ValidSetting parentSheet(String parent) {
        return new ValidSetting(ValidateSetting.PARENT, null, null, null, null, parent);
    }

    /** The default grade setting: the grade (blank: none, A applies), carried like the parent's text. */
    public static ValidSetting defaultGrade(String grade) {
        return new ValidSetting(ValidateSetting.DEFAULT_GRADE, null, null, null, null, grade);
    }

    /** The proof kinds setting: the kinds (comma separated; blank: none), carried like the parent's text. */
    public static ValidSetting proofKinds(String kinds) {
        return new ValidSetting(ValidateSetting.PROOF_KINDS, null, null, null, null, kinds);
    }

    /** The score log switch: on, or blank (off), carried like the parent's text. */
    public static ValidSetting scoreLog(String value) {
        return new ValidSetting(ValidateSetting.SCORE_LOG, null, null, null, null, value);
    }

    public ValidSetting(String key, BigDecimal value, LocalDate date, LocalDate from) {
        this(key, value, date, from, null);
    }

    public ValidSetting(String key, BigDecimal value, LocalDate date) {
        this(key, value, date, null, null);
    }

    /** A permission setting: the roles (comma separated; blank: the standing rule). */
    public static ValidSetting permission(String key, String roles) {
        return new ValidSetting(key, null, null, null, roles);
    }

    public ValidSetting(String key, BigDecimal value) {
        this(key, value, null, null, null);
    }

    /** Whether the setting is recorded by from-date (all but the policy date, entry date, period numbering from, grace days and permissions). */
    public boolean dated() {
        return !ValidateSetting.POLICY_DATE.equals(key) && !ValidateSetting.PERIOD_NUMBERING_FROM.equals(key)
                && !ValidateSetting.GRACE_DAYS.equals(key) && !ValidateSetting.ESCALATE_AFTER.equals(key)
                && !ValidateSetting.REVIEW_SLA.equals(key) && !ValidateSetting.PENDING_SLA.equals(key) && !ValidateSetting.MAX_OPEN.equals(key) && !ValidateSetting.ENTRY_DATE.equals(key)
                && !ValidateSetting.POT.equals(key) && !ValidateSetting.ALERT_THRESHOLD.equals(key) && !ValidateSetting.FISCAL_START_MONTH.equals(key) && !ValidateSetting.PARENT.equals(key)
                && !ValidateSetting.PROOF_KINDS.equals(key) && !ValidateSetting.DEFAULT_GRADE.equals(key)
                && !ValidateSetting.SCORE_MID.equals(key) && !ValidateSetting.SCORE_HIGH.equals(key)
                && !ValidateSetting.SCORE_LOG.equals(key)
                && Permissions.actionOf(key) == null;
    }

    /** The value as audited: blank when cleared. */
    public String text() {
        if (ValidateSetting.ROUNDING.equals(key)) {
            return RoundingSetting.text(value);
        }
        return parent != null ? parent : roles != null ? roles : date != null ? date.toString() : value == null ? "" : value.toPlainString();
    }
}
