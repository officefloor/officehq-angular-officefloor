package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Change a sheet setting. clerk-limit takes an amount with at most two decimals, or blank for no limit;
 * floor takes an amount with at most two decimals (a claim's live due is at least it); terms takes a
 * whole number of days (a claim's due-by, fixed when it is created, is its date plus them); terms-&lt;grade&gt;
 * takes a whole number of days, or blank, for the terms of that grade (blank: the sheet's terms); late-pct takes a percent with at most
 * two decimals (an overdue claim's late charge); policy-date takes a yyyy-mm-dd date, or blank for the
 * sheet's today (a claim dated before it rounds half up, on or after it half to even); cap takes an
 * amount with at most two decimals, or blank for none (a person's due-total is at most it); proof-threshold takes an
 * amount with at most two decimals, or blank for none (a claim whose due is above the one in force on its date
 * cannot be settled or approved without a proof); note-threshold takes an amount with at most two decimals, or blank
 * for none (a claim whose due is above the one in force on its date cannot be opened with an empty note). A change of the floor, the late percent, the policy date or the cap audits the
 * figures it moved. A refused change writes nothing.
 * <p>
 * rounding (dated) takes half-up or half-even, or blank for none: a claim whose date has one in force
 * rounds every live figure by it, else by the policy date. Its change audits the figures it moved.
 * <p>
 * Every setting that carries a figure (all but the policy date and the period numbering date) is
 * dated: a save records its value from a from-date (blank: the sheet's today), keeping the values
 * already recorded; a save from a from-date already recorded replaces that value. SETTING_CHANGED
 * ends with from=&lt;date&gt; when a from-date was given.
 * <p>
 * perm-&lt;action&gt; (open, settle, void, reassign, close, reopen, today; not dated) takes the comma separated
 * roles that may take the action, or blank for the standing rule.
 * <p>
 * entry-date (not dated) takes a yyyy-mm-dd date, or blank for off: while set it is the default date
 * of a new claim (the claim form, the quick-add bar, a pasted line and a correction).
 * <p>
 * grace-&lt;grade&gt; (dated) takes a whole number of days, or blank for none: a claim whose person's grade
 * in force on its date has grace in force on that date is overdue only once its due-by plus them is
 * before the sheet's today, and its late charge's 30-day boundaries count from that day.
 * <p>
 * proof-threshold-&lt;grade&gt; (dated) takes an amount with at most two decimals, or blank for none: a
 * claim whose person's grade in force on its date has one in force on that date uses it in place of the
 * sheet's proof threshold.
 * <p>
 * alert-threshold (not dated) takes an amount with at most two decimals, or blank for off: after a
 * change's ROLLUP and TOTALS lines, each person whose due-total went from at or below it (or n/a) to
 * above it is audited as ALERT, in list order.
 * <p>
 * pot (not dated) takes an amount with at most two decimals, or blank for none: a balanced pool's
 * members each take a cut of it.
 * <p>
 * parent (not dated) takes the id of a sheet that exists, or blank for none; not this sheet nor one that
 * has this sheet as an ancestor: a grade with no rate in force on a date takes the parent's, then its
 * parent's, up to three levels up. Its change audits the figures it moved.
 * <p>
 * fiscal-start-month (not dated) takes a whole number from 1 to 12 (1 unless set): the month the sheet's
 * fiscal year starts in. A fiscal year is named FY&lt;yyyy&gt; by the calendar year its first day falls in.
 * <p>
 * grace-days (not dated) takes a whole number of days, or blank for off: a change of the sheet's today
 * closes every open period whose to-date plus them is before the new today.
 * <p>
 * escalate-after (not dated) takes a whole number of days, or blank for off: reminding a claim whose
 * previous reminder was at least that many days before the sheet's today escalates it (ESCALATE after
 * the REMIND line), once per claim ever.
 * <p>
 * proof-kinds (not dated) takes a comma separated list of proof kinds (receipt, photo), or blank for none:
 * while set, a claim above the proof threshold needs at least one proof of each listed kind before it can
 * be settled or approved.
 * <p>
 * default-grade (not dated) takes one of the grades, or blank for A: the grade the quick-add bar gives a
 * new person and an import line with a blank grade uses. Its change changes no one.
 * <p>
 * clerk-limit-&lt;grade&gt; (dated) takes an amount with at most two decimals, or blank for none: for a
 * claim whose person's grade on the sheet's today has one in force on the claim's date, it is the clerk
 * limit in place of the sheet's. A claim's clerk limit is the one in force on its own date; a person's
 * cap the one in force on the date of their latest claim that counts (else the sheet's today).
 * <p>
 * The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together:
 * every change to one of them records a new policy version, numbered from 1 in the order made, with
 * the from-date its value is recorded from.
 * <p>
 * score-mid and score-high (not dated) take a whole number, or blank: while both are set, each person
 * shows a band, HIGH at or above score-high, MID at or above score-mid, else LOW.
 * <p>
 * score-log (not dated) takes on, or blank for off: while on, a change of the sheet's today writes one
 * SCORE line per person (in list order) with their score on the day being left, before the SNAPSHOT lines.
 * <p>
 * review-sla (not dated) takes a whole number of days, or blank for none: a REVIEW claim whose review
 * day (the sheet's today when it went to REVIEW) plus them is before the sheet's today is review-late.
 * <p>
 * pending-sla (not dated) takes a whole number of days, or blank for none: a PENDING claim whose pending
 * day (the sheet's today when it last went to PENDING) plus them is before the sheet's today is pending-late.
 * <p>
 * max-open (not dated) takes a whole number, or blank for none: opening a claim (alone, in bulk or by a
 * paste) is refused while its person already has that many OPEN or PENDING claims.
 */
public class ChangeSetting {
    public void change(@PathVariable("sheetId") String sheetId, @RequestBody SettingRequest request,
            SheetRepository sheets, SettingRepository settings, net.officefloor.hq.app.grade.GradeRepository grades,
            Audit audit, Rollup rollup, ObjectResponse<SettingsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String key = request == null || request.key() == null ? "" : request.key().trim();
        boolean floor = SettingRepository.FLOOR.equals(key);
        boolean gradeTerms = SettingRepository.GRADES.stream().anyMatch(g -> (SettingRepository.TERMS + "-" + g).equals(key));
        boolean terms = SettingRepository.TERMS.equals(key) || gradeTerms;
        boolean gradeGrace = SettingRepository.GRADES.stream().anyMatch(g -> (SettingRepository.GRACE + "-" + g).equals(key));
        boolean late = SettingRepository.LATE_PCT.equals(key);
        boolean policy = SettingRepository.POLICY_DATE.equals(key);
        boolean numbering = SettingRepository.PERIOD_NUMBERING_FROM.equals(key);
        boolean entry = SettingRepository.ENTRY_DATE.equals(key);
        boolean cap = SettingRepository.CAP.equals(key);
        boolean rounding = SettingRepository.ROUNDING.equals(key);
        boolean proof = SettingRepository.PROOF_THRESHOLD.equals(key)
                || SettingRepository.GRADES.stream().anyMatch(g -> (SettingRepository.PROOF_THRESHOLD + "-" + g).equals(key));
        boolean note = SettingRepository.NOTE_THRESHOLD.equals(key);
        boolean review = SettingRepository.REVIEW_THRESHOLD.equals(key);
        boolean grace = SettingRepository.GRACE_DAYS.equals(key);
        boolean escalate = SettingRepository.ESCALATE_AFTER.equals(key);
        boolean reviewSla = SettingRepository.REVIEW_SLA.equals(key);
        boolean pendingSla = SettingRepository.PENDING_SLA.equals(key);
        boolean maxOpen = SettingRepository.MAX_OPEN.equals(key);
        boolean pot = SettingRepository.POT.equals(key);
        boolean alert = SettingRepository.ALERT_THRESHOLD.equals(key);
        boolean parent = SettingRepository.PARENT.equals(key);
        boolean score = SettingRepository.SCORE_MID.equals(key) || SettingRepository.SCORE_HIGH.equals(key);
        boolean scoreLog = SettingRepository.SCORE_LOG.equals(key);
        boolean fiscal = SettingRepository.FISCAL_START_MONTH.equals(key);
        boolean kinds = SettingRepository.PROOF_KINDS.equals(key);
        boolean defaultGrade = SettingRepository.DEFAULT_GRADE.equals(key);
        boolean limit = SettingRepository.CLERK_LIMIT.equals(key)
                || SettingRepository.GRADES.stream().anyMatch(g -> (SettingRepository.CLERK_LIMIT + "-" + g).equals(key));
        boolean perm = key.startsWith("perm-") && SettingRepository.PERM_ACTIONS.contains(key.substring(5));
        if (!score && !scoreLog && !defaultGrade && !perm && !kinds && !limit && !floor && !terms && !late && !policy && !numbering && !entry && !cap && !rounding && !proof && !note && !review && !grace && !escalate && !reviewSla && !pendingSla && !maxOpen && !gradeGrace && !pot && !alert && !parent && !fiscal) throw new InvalidSheetException("Unknown setting.");
        String raw = request.value() == null ? "" : request.value().trim();
        String value;
        if (score) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("-?\\d{1,9}"))
                throw new InvalidSheetException("Enter the score " + (SettingRepository.SCORE_MID.equals(key) ? "mid" : "high")
                        + " threshold as a whole number, or leave it blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (scoreLog) {
            if (raw.isEmpty()) value = null;
            else if (!raw.equals("on")) throw new InvalidSheetException("Enter the score log as on, or leave it blank.");
            else value = raw;
        } else if (defaultGrade) {
            if (raw.isEmpty()) value = null;
            else if (!grades.all(id).contains(raw))
                throw new InvalidSheetException("Choose one of the sheet's grades as the default grade, or leave it blank for A.");
            else value = raw;
        } else if (rounding) {
            if (raw.isEmpty()) value = null;
            else if (!raw.equals("half-up") && !raw.equals("half-even"))
                throw new InvalidSheetException("Enter the rounding mode as half-up or half-even, or leave it blank.");
            else value = raw;
        } else if (fiscal) {
            if (!raw.matches("\\d{1,2}") || Integer.parseInt(raw) < 1 || Integer.parseInt(raw) > 12)
                throw new InvalidSheetException("Enter the fiscal year start month as a whole number from 1 to 12.");
            value = String.valueOf(Integer.parseInt(raw));
        } else if (parent) {
            value = raw.isEmpty() ? null : raw;
            if (value != null) {
                if (value.equals(id)) throw new InvalidSheetException("A sheet cannot be its own parent.");
                if (sheets.today(value) == null)
                    throw new InvalidSheetException("The parent sheet " + value + " does not exist; load it first.");
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (String a = settings.parentSet(value); a != null && seen.add(a); a = settings.parentSet(a))
                    if (a.equals(id))
                        throw new InvalidSheetException("The sheet " + value + " has this sheet as an ancestor.");
            }
        } else if (kinds) {
            if (raw.isEmpty()) value = null;
            else {
                java.util.LinkedHashSet<String> listed = new java.util.LinkedHashSet<>();
                for (String k : raw.split(",", -1)) {
                    String t = k.trim();
                    if (!SettingRepository.PROOF_KIND_VALUES.contains(t))
                        throw new InvalidSheetException("Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank.");
                    listed.add(t);
                }
                value = String.join(",", listed);
            }
        } else if (perm) {
            if (raw.isEmpty()) value = null;
            else {
                java.util.LinkedHashSet<String> roles = new java.util.LinkedHashSet<>();
                for (String r : raw.split(",", -1)) {
                    String t = r.trim();
                    if (!SettingRepository.ROLES.contains(t))
                        throw new InvalidSheetException("Enter the roles allowed to " + key.substring(5)
                                + " as a comma separated list of clerk and steward, or leave it blank.");
                    roles.add(t);
                }
                value = String.join(",", roles);
            }
        } else if (policy || numbering || entry) {
            if (raw.isEmpty()) value = null;
            else {
                try {
                    if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new java.time.DateTimeException(raw);
                    value = java.time.LocalDate.parse(raw).toString();
                } catch (java.time.DateTimeException e) {
                    throw new InvalidSheetException(entry
                            ? "Enter the entry date as yyyy-mm-dd, or leave it blank."
                            : numbering
                            ? "Enter the period numbering from-date as yyyy-mm-dd, or leave it blank."
                            : "Enter the policy date as yyyy-mm-dd, or leave it blank.");
                }
            }
        } else if (grace) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the grace days as a whole number of days, or leave them blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (escalate) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the escalation gap as a whole number of days, or leave it blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (reviewSla) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the review SLA as a whole number of days, or leave it blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (pendingSla) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the pending SLA as a whole number of days, or leave it blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (maxOpen) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the maximum of open claims as a whole number, or leave it blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (gradeGrace) {
            if (raw.isEmpty()) value = null;
            else if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException("Enter the grade's grace days as a whole number of days, or leave them blank.");
            else value = String.valueOf(Integer.parseInt(raw));
        } else if (gradeTerms && raw.isEmpty()) {
            value = null;
        } else if (terms) {
            if (!raw.matches("\\d{1,4}"))
                throw new InvalidSheetException(gradeTerms
                        ? "Enter the grade's terms as a whole number of days, or leave them blank."
                        : "Enter the terms as a whole number of days.");
            value = String.valueOf(Integer.parseInt(raw));
        } else if (raw.isEmpty() && !floor && !late) {
            value = null;
        } else {
            if (!raw.matches("\\d{1,9}(\\.\\d{1,2})?"))
                throw new InvalidSheetException(late
                        ? "Enter the late percent with at most two decimals."
                        : floor
                        ? "Enter the floor as an amount with at most two decimals."
                        : proof
                        ? "Enter the proof threshold as an amount with at most two decimals, or leave it blank."
                        : note
                        ? "Enter the note threshold as an amount with at most two decimals, or leave it blank."
                        : review
                        ? "Enter the review threshold as an amount with at most two decimals, or leave it blank."
                        : alert
                        ? "Enter the alert threshold as an amount with at most two decimals, or leave it blank."
                        : pot
                        ? "Enter the pot as an amount with at most two decimals, or leave it blank."
                        : cap
                        ? "Enter the cap as an amount with at most two decimals, or leave it blank."
                        : "Enter the clerk limit as an amount with at most two decimals, or leave it blank.");
            value = new BigDecimal(raw).setScale(2).toPlainString();
        }
        boolean dated = SettingRepository.isDated(key);
        String fromRaw = request.from() == null ? "" : request.from().trim();
        java.time.LocalDate from = null;
        if (dated && !fromRaw.isEmpty()) {
            try {
                if (!fromRaw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new java.time.DateTimeException(fromRaw);
                from = java.time.LocalDate.parse(fromRaw);
            } catch (java.time.DateTimeException e) {
                throw new InvalidSheetException("Enter the from-date as yyyy-mm-dd, or leave it blank for the sheet's today.");
            }
        }
        java.time.LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        Rollup.Snapshot figuresBefore = floor || late || policy || rounding || cap || pot || gradeGrace || parent ? rollup.snapshot(id) : null;
        if (dated) settings.setDated(id, key, from == null ? today : from, value);
        // every change to a policy setting is a new policy version, from the date its value is recorded from
        if (SettingRepository.isPolicy(key)) settings.addPolicyVersion(id, key, from == null ? today : from, value);
        else settings.set(id, key, value);
        audit.record("SETTING_CHANGED sheet=" + id + " by=" + by + " key=" + key + " value=" + (value == null ? "" : value)
                + (from == null ? "" : " from=" + from));
        if (figuresBefore != null) rollup.report(id, by, figuresBefore);
        response.send(SettingsResponse.of(id, settings));
    }
}
