package net.officefloor.hq.app.settings;

import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/settings: change a setting (clerk-limit: an amount with up to two
 *  decimals, blank for no limit; floor: an amount with up to two decimals, the least a claim's live
 *  due can be; terms: a whole number of business days, a new claim's due-by being that many after its date;
 *  terms-<grade>: a whole number of days for that grade (blank: the sheet's terms); late-pct: a percent
 *  with up to two decimals, the share of an overdue claim's figure added per full 30 days overdue;
 *  policy-date: yyyy-mm-dd, blank for the sheet's today, before which a claim's date rounds half up;
 *  rounding: half-up or half-even, blank for none, the mode every live figure of a claim whose date it is in force on
 *  rounds by in place of the policy date's rule; cap: an amount with up to two decimals, blank for no cap, the most a person's due-total can be;
 *  proof-threshold: an amount with up to two decimals, blank for none, above which a claim's due needs a proof to be settled or approved;
 *  clerk-limit-<grade>: an amount with up to two decimals for that grade (blank: the sheet's clerk limit);
 *  proof-threshold-<grade>: an amount with up to two decimals for that grade (blank: the sheet's proof threshold);
 *  review-threshold: an amount with up to two decimals, blank for none, above which a claim's due goes to REVIEW when opened;
 *  note-threshold: an amount with up to two decimals, blank for none, above which a claim's due needs a note to be opened;
 *  period-numbering-from: yyyy-mm-dd, blank for off, from which opened claims are numbered within their period;
 *  entry-date: yyyy-mm-dd, blank for off, the default date of a new claim in place of the sheet's today (not dated);
 *  grace-<grade>: a whole number of days for that grade (blank: none), added to the due-by of a claim whose person's
 *  grade in force on its date is that grade before it is overdue and before its late charge's 30-day boundaries count;
 *  pot: an amount with up to two decimals, blank for none, split among each balanced pool's members (not dated);
 *  parent: a sheet id, blank for none, whose rates (then its parent's, up to three levels up) serve a grade with no rate
 *  in force on a date here; not this sheet, nor one with this sheet as an ancestor, and a sheet that has been loaded (not dated);
 *  alert-threshold: an amount with up to two decimals, blank for off, above which a person whose due-total crosses it is alerted (not dated);
 *  proof-kinds: a comma separated list of proof kinds (receipt, photo), blank for none, each of which a claim above the proof threshold needs a proof of (not dated);
 *  default-grade: A, B or C, blank for A, the grade quick-add gives a new person and an imported line with a blank grade takes (not dated);
 *  score-mid, score-high: a whole number, blank for unset; while both are set each person shows a band (not dated);
 *  score-log: on, or blank for off; while on a today change writes each person's score on the day being left (not dated);
 *  pending-sla: a whole number of days, blank for none, a PENDING claim's allowance before it is pending-late (not dated);
 *  review-sla: a whole number of days, blank for none, a REVIEW claim's allowance before it is review-late (not dated);
 *  max-open: a whole number, blank for none, the most OPEN or PENDING claims a person may hold when a claim of theirs is opened (not dated);
 *  escalate-after: a whole number of days, blank for off, the gap since a claim's previous reminder at which reminding it escalates it (not dated);
 *  fiscal-start-month: a whole number from 1 to 12, the month a fiscal year starts (not dated);
 *  grace-days: a whole number of days, blank for off, after a period's to-date before a today change closes it (not dated);
 *  perm-<action> for open, settle, void, reassign, close, reopen and today: a comma separated list of roles that may take it,
 *  blank for the standing rule, not dated) and return the sheet's settings.
 *  The floor, rounding, late-pct, terms, terms-<grade>, grace-<grade>, clerk-limit, clerk-limit-<grade>, cap, proof-threshold, proof-threshold-<grade>, note-threshold and review-threshold are dated: the value is recorded from
 *  the request's from-date (blank: the sheet's today), replacing one already recorded from that date. A floor, rounding, late-pct, policy-date or cap change records the figures it moved. */
public class SetSetting {

    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final java.util.Set<String> GRADES = java.util.Set.of("A", "B", "C");
    private static final java.util.Set<String> PROOF_KINDS = java.util.Set.of("receipt", "photo");
    private static final Pattern MONTH = Pattern.compile("0?[1-9]|1[0-2]");
    private static final Pattern SCORE = Pattern.compile("-?\\d{1,9}");
    private static final Pattern DAYS = Pattern.compile("\\d{1,4}");
    private static final Pattern MONEY = Pattern.compile("\\d{1,9}(\\.\\d{1,2})?");

    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SettingRequest request,
            SheetStore sheets, SettingsStore store, GradeStore grades, Rollup rollup, Audit audit, ObjectResponse<Settings> response)
            throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String key = request == null || request.key() == null ? "" : request.key().trim();
        String value = request == null || request.value() == null ? "" : request.value().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (store.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (store.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String policyValue = "";
        if ("floor".equals(key)) {
            if (!MONEY.matcher(value).matches())
                throw new InvalidSettingException("Enter a floor of 0.00 or more, with up to two decimals.");
            long cents = cents(value);
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, key, from, cents);
            policyValue = SettingsStore.money(cents);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
            rollup.audit(sheet, user, before);
        } else if (DatedSettings.ROUNDING.equals(key)) {
            Long code = null;
            if (!value.isEmpty()) {
                code = DatedSettings.roundingCode(value);
                if (code == null)
                    throw new InvalidSettingException("Enter a rounding mode of half-up or half-even, or leave it blank for none.");
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, key, from, code);
            policyValue = code == null ? "" : value;
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
            rollup.audit(sheet, user, before);
        } else if ("late-pct".equals(key)) {
            if (!MONEY.matcher(value).matches())
                throw new InvalidSettingException("Enter a late percent of 0.00 or more, with up to two decimals.");
            long bp = cents(value);
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, key, from, bp);
            policyValue = SettingsStore.money(bp);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
            rollup.audit(sheet, user, before);
        } else if ("policy-date".equals(key)) {
            java.time.LocalDate date = null;
            if (!value.isEmpty()) {
                if (!ISO_DATE.matcher(value).matches())
                    throw new InvalidSettingException("Enter a policy date as yyyy-mm-dd, or leave it blank.");
                try {
                    date = java.time.LocalDate.parse(value);
                } catch (java.time.format.DateTimeParseException e) {
                    throw new InvalidSettingException("Enter a policy date as yyyy-mm-dd, or leave it blank.");
                }
            }
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setPolicyDate(sheet, date);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (date == null ? "" : date.toString()));
            rollup.audit(sheet, user, before);
        } else if ("period-numbering-from".equals(key)) {
            java.time.LocalDate date = null;
            if (!value.isEmpty()) {
                String invalid = "Enter a period numbering date as yyyy-mm-dd, or leave it blank.";
                if (!ISO_DATE.matcher(value).matches()) throw new InvalidSettingException(invalid);
                try {
                    date = java.time.LocalDate.parse(value);
                } catch (java.time.format.DateTimeParseException e) {
                    throw new InvalidSettingException(invalid);
                }
            }
            store.setPeriodNumberingFrom(sheet, date);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (date == null ? "" : date.toString()));
        } else if ("entry-date".equals(key)) {
            java.time.LocalDate date = null;
            if (!value.isEmpty()) {
                String invalid = "Enter an entry date as yyyy-mm-dd, or leave it blank.";
                if (!ISO_DATE.matcher(value).matches()) throw new InvalidSettingException(invalid);
                try {
                    date = java.time.LocalDate.parse(value);
                } catch (java.time.format.DateTimeParseException e) {
                    throw new InvalidSettingException(invalid);
                }
            }
            store.setEntryDate(sheet, date);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (date == null ? "" : date.toString()));
        } else if ("pot".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a pot of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            // the pot moves the cuts, which the cap covers
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setPot(sheet, cents);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (cents == null ? "" : SettingsStore.money(cents)));
            rollup.audit(sheet, user, before);
        } else if ("alert-threshold".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter an alert threshold of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            store.setAlertThreshold(sheet, cents);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (cents == null ? "" : SettingsStore.money(cents)));
        } else if ("parent".equals(key)) {
            String parent = value.isEmpty() ? null : value;
            if (parent != null) {
                if (parent.equals(sheet)) throw new InvalidSettingException("A sheet cannot be its own parent.");
                if (sheets.today(parent) == null)
                    throw new InvalidSettingException("Load the parent sheet first: there is no sheet " + parent + ".");
                // walk up from the parent named: meeting this sheet would make a loop
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (String at = parent; at != null && seen.add(at); at = store.parent(at))
                    if (at.equals(sheet))
                        throw new InvalidSettingException("Sheet " + parent + " has this sheet as an ancestor, so it cannot be its parent.");
            }
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setParent(sheet, parent);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (parent == null ? "" : parent));
            rollup.audit(sheet, user, before);
        } else if ("fiscal-start-month".equals(key)) {
            if (!MONTH.matcher(value).matches())
                throw new InvalidSettingException("Enter a fiscal year start month as a whole number from 1 to 12.");
            int month = Integer.parseInt(value);
            store.setFiscalStartMonth(sheet, month);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + month);
        } else if ("proof-kinds".equals(key)) {
            java.util.List<String> kinds = new java.util.ArrayList<>();
            if (!value.isEmpty()) {
                for (String part : value.split(",", -1)) {
                    String kind = part.trim();
                    if (!PROOF_KINDS.contains(kind))
                        throw new InvalidSettingException("Enter proof kinds as a comma separated list of receipt and photo, or leave it blank.");
                    if (!kinds.contains(kind)) kinds.add(kind);
                }
            }
            String list = String.join(",", kinds);
            store.setProofKinds(sheet, list.isEmpty() ? null : list);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + list);
        } else if ("default-grade".equals(key)) {
            if (!value.isEmpty() && !grades.exists(sheet, value))
                throw new InvalidSettingException("Choose a default grade from the sheet's grades, or leave it blank for A.");
            store.setDefaultGrade(sheet, value.isEmpty() ? null : value);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + value);
        } else if ("score-mid".equals(key) || "score-high".equals(key)) {
            Integer score = null;
            if (!value.isEmpty()) {
                if (!SCORE.matcher(value).matches())
                    throw new InvalidSettingException("Enter a score threshold as a whole number, or leave it blank.");
                score = Integer.parseInt(value);
            }
            if ("score-mid".equals(key)) store.setScoreMid(sheet, score);
            else store.setScoreHigh(sheet, score);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (score == null ? "" : score.toString()));
        } else if ("score-log".equals(key)) {
            if (!value.isEmpty() && !"on".equals(value))
                throw new InvalidSettingException("Enter on for the score log, or leave it blank for off.");
            store.setScoreLog(sheet, "on".equals(value));
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + value);
        } else if ("review-sla".equals(key)) {
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter a review SLA as a whole number of days, 0 or more, or leave it blank.");
                days = Integer.parseInt(value);
            }
            store.setReviewSla(sheet, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (days == null ? "" : days.toString()));
        } else if ("pending-sla".equals(key)) {
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter a pending SLA as a whole number of days, 0 or more, or leave it blank.");
                days = Integer.parseInt(value);
            }
            store.setPendingSla(sheet, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (days == null ? "" : days.toString()));
        } else if ("max-open".equals(key)) {
            Integer max = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter a maximum of open claims as a whole number, 0 or more, or leave it blank.");
                max = Integer.parseInt(value);
            }
            store.setMaxOpen(sheet, max);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (max == null ? "" : max.toString()));
        } else if ("escalate-after".equals(key)) {
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter an escalation gap as a whole number of days, 0 or more, or leave it blank.");
                days = Integer.parseInt(value);
            }
            store.setEscalateAfter(sheet, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (days == null ? "" : days.toString()));
        } else if ("grace-days".equals(key)) {
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter grace days as a whole number of days, 0 or more, or leave them blank.");
                days = Integer.parseInt(value);
            }
            store.setGraceDays(sheet, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (days == null ? "" : days.toString()));
        } else if ("cap".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a cap of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, key, from, cents);
            policyValue = cents == null ? "" : SettingsStore.money(cents);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
            rollup.audit(sheet, user, before);
        } else if ("proof-threshold".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a proof threshold of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            audit.change("SETTING_CHANGED", sheet, user,
                    fields(key, cents == null ? "" : SettingsStore.money(cents), fromText));
        } else if (key.startsWith("clerk-limit-") && GRADES.contains(key.substring("clerk-limit-".length()))) {
            String grade = key.substring("clerk-limit-".length());
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a clerk limit for grade " + grade
                            + " of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            audit.change("SETTING_CHANGED", sheet, user,
                    fields(key, cents == null ? "" : SettingsStore.money(cents), fromText));
        } else if (key.startsWith("proof-threshold-") && GRADES.contains(key.substring("proof-threshold-".length()))) {
            String grade = key.substring("proof-threshold-".length());
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a proof threshold for grade " + grade
                            + " of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            audit.change("SETTING_CHANGED", sheet, user,
                    fields(key, cents == null ? "" : SettingsStore.money(cents), fromText));
        } else if ("note-threshold".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a note threshold of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            audit.change("SETTING_CHANGED", sheet, user,
                    fields(key, cents == null ? "" : SettingsStore.money(cents), fromText));
        } else if ("review-threshold".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a review threshold of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            audit.change("SETTING_CHANGED", sheet, user,
                    fields(key, cents == null ? "" : SettingsStore.money(cents), fromText));
        } else if ("clerk-limit".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a clerk limit of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, cents);
            policyValue = cents == null ? "" : SettingsStore.money(cents);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
        } else if ("terms".equals(key)) {
            if (!DAYS.matcher(value).matches())
                throw new InvalidSettingException("Enter terms as a whole number of days, 0 or more.");
            int days = Integer.parseInt(value);
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, (long) days);
            policyValue = Integer.toString(days);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, policyValue, fromText));
        } else if (key.startsWith("terms-") && GRADES.contains(key.substring("terms-".length()))) {
            String grade = key.substring("terms-".length());
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter terms for grade " + grade
                            + " as a whole number of days, 0 or more, or leave them blank.");
                days = Integer.parseInt(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            store.setDated(sheet, key, from, days == null ? null : (long) days);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, days == null ? "" : days.toString(), fromText));
        } else if (key.startsWith("grace-") && GRADES.contains(key.substring("grace-".length()))) {
            String grade = key.substring("grace-".length());
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter grace days for grade " + grade
                            + " as a whole number of days, 0 or more, or leave them blank.");
                days = Integer.parseInt(value);
            }
            java.time.LocalDate from = from(fromText, sheets.today(sheet));
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, key, from, days == null ? null : (long) days);
            audit.change("SETTING_CHANGED", sheet, user, fields(key, days == null ? "" : days.toString(), fromText));
            rollup.audit(sheet, user, before);
        } else if (key.startsWith("perm-")
                && SettingsStore.STANDING_PERMISSIONS.containsKey(key.substring("perm-".length()))) {
            String action = key.substring("perm-".length());
            java.util.LinkedHashSet<String> roles = new java.util.LinkedHashSet<>();
            for (String part : value.split(",")) {
                String r = part.trim();
                if (r.isEmpty()) continue;
                if (!Role.CLERK.equals(r) && !Role.STEWARD.equals(r))
                    throw new InvalidSettingException("Enter who may " + action
                            + " as a comma separated list of roles (clerk, steward), or leave it blank.");
                roles.add(r);
            }
            String joined = String.join(",", roles);
            store.setPermission(sheet, action, joined);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + joined);
        } else {
            throw new InvalidSettingException("Unknown setting.");
        }
        // every change to a policy setting is the sheet's next policy version
        if (SettingsStore.POLICY_KEYS.contains(key))
            store.addPolicyVersion(sheet, key, policyValue, from(fromText, sheets.today(sheet)), user);
        response.send(store.get(sheet));
    }

    /** The date a dated setting is in force from: the one given, else the sheet's today. */
    private static java.time.LocalDate from(String from, java.time.LocalDate today) throws InvalidSettingException {
        if (from.isEmpty()) return today;
        String invalid = "Enter a from-date as yyyy-mm-dd, or leave it blank for the sheet's today.";
        if (!ISO_DATE.matcher(from).matches()) throw new InvalidSettingException(invalid);
        try {
            return java.time.LocalDate.parse(from);
        } catch (java.time.format.DateTimeParseException e) {
            throw new InvalidSettingException(invalid);
        }
    }

    /** The SETTING_CHANGED fields of a dated setting: key, value, then from when one was given. */
    private static String[] fields(String key, String value, String from) {
        return from.isEmpty() ? new String[] {"key=" + key, "value=" + value}
                : new String[] {"key=" + key, "value=" + value, "from=" + from};
    }

    private static long cents(String value) {
        String[] parts = value.split("\\.");
        return Long.parseLong(parts[0]) * 100
                + (parts.length > 1 ? Long.parseLong((parts[1] + "0").substring(0, 2)) : 0);
    }
}
