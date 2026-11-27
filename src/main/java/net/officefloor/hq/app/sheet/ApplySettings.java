package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Save a sheet's settings: the clerk limit (0.00 or more, at most two decimals; blank = no limit), the floor
 * (0.00 or more, at most two decimals) and the terms (whole days, 0 or more). Only the settings sent are
 * changed; all are checked before any is saved. A floor or late percent change
 * moves live dues, so its rollup is audited, as does a policy date change (yyyy-mm-dd, blank = the sheet's
 * today), which decides how live figures round. The period numbering from-date (yyyy-mm-dd, blank = off)
 * decides how claims opened from then on are numbered. The late percent is 0.00 or more with at most two decimals.
 * The cap (0.00 or more, at most two decimals; blank = none) caps each person's due-total; its rollup is audited.
 * Grace days can be set per grade (grace-A/B/C; whole days, 0 or more; blank = none; dated): a claim is overdue only
 * once its due-by plus the grace of its person's grade on its date is before today; its rollup is audited.
 * Terms can be set per grade (A, B or C; whole days, 0 or more; blank = none, the grade uses the sheet's terms).
 * The clerk limit, floor, terms (the sheet's and each grade's), late percent and cap are dated: a save records the
 * value from its from-date (yyyy-mm-dd; blank = the sheet's today), replacing one recorded for that from-date and
 * keeping the others. The note threshold (same form) is dated too. The proof threshold (0.00 or more, at most two decimals; blank = none) is dated too; its SETTING_CHANGED line ends with from=<date> when a from-date was given.
 * The proof threshold can be set per grade (proof-threshold-A/B/C; same form; blank = none; dated): a claim's threshold
 * is its person's grade's in force on the claim's date when one is set, else the sheet's.
 * The clerk limit can be set per grade (clerk-limit-A/B/C; same form; blank = none; dated): a claim's limit is its
 * person's grade's in force on the sheet's today when one is set, else the sheet's.
 * The permission matrix (perm-<action>: the roles, comma separated, that may take open, settle, void, reassign,
 * close, reopen or today; blank = the standing rule) is not dated, nor are the grace days (whole days, 0 or more; blank = off) or the entry date (yyyy-mm-dd; blank = off: the
 * default date of a new claim in place of the sheet's today) or the pot (0.00 or more, at most two decimals; blank =
 * none); a role other than clerk or steward is refused. The parent sheet (a sheet id; blank = none; not dated) is
 * refused when it is this sheet, a sheet that has this sheet as an ancestor, or a sheet never loaded; a grade with
 * no rate in force on a date here takes the parent's (see {@link SheetStore#rates}), so its rollup is audited.
 * The review threshold (0.00 or more, at most two decimals; blank = none) is dated like the floor: a claim whose
 * due is above the one in force on its date goes to REVIEW when opened (see {@link ApplyClaimStatus}).
 * The default grade (default-grade; A, B or C; blank = A; not dated): the grade a quick-added person and an
 * import line with a blank grade get; changing it changes no one.
 * The proof kinds (proof-kinds; a comma separated list of receipt, photo; blank = none; not dated): while set, a
 * claim above the proof threshold needs a proof of each listed kind before it can be settled or approved.
 * The fiscal year start month (fiscal-start-month; a whole number from 1 to 12; not dated) names each period's
 * fiscal year (see {@link FiscalYears}).
 * The alert threshold (0.00 or more, at most two decimals; blank = off; not dated): see {@link Rollup}.
 * The rounding mode (half-up or half-even; blank = none; dated like the floor): a claim whose date has one in force
 * rounds its live figures by it, else by the policy date; anything else is refused. It moves live dues, so its
 * rollup is audited.
 * The review SLA (review-sla; whole days, 0 or more; blank = none; not dated): a REVIEW claim whose review day plus
 * it is before the sheet's today is late for review.
 * The pending SLA (pending-sla; whole days, 0 or more; blank = none; not dated): a PENDING claim whose pending day
 * (the sheet's today it last went to PENDING) plus it is before the sheet's today is late pending.
 * The rounding mode, floor, cap, terms, late percent and clerk limit are the policy: every save of one of them is a
 * new policy version (see {@link SheetStore#addPolicyVersion}) from the same from-date.
 * The escalation gap (escalate-after; whole days, 0 or more; blank = off; not dated): see {@link RemindClaim}.
 */
public class ApplySettings {
    private static final String AMOUNT = "\\d{1,12}(\\.\\d{1,2})?";

    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String limitText = request == null || request.clerkLimit() == null ? null : request.clerkLimit().trim();
        String floorText = request == null || request.floor() == null ? null : request.floor().trim();
        String termsText = request == null || request.terms() == null ? null : request.terms().trim();
        String lateText = request == null || request.latePct() == null ? null : request.latePct().trim();
        String policyText = request == null || request.policyDate() == null ? null : request.policyDate().trim();
        String numberingText = request == null || request.periodNumberingFrom() == null ? null
                : request.periodNumberingFrom().trim();
        String capText = request == null || request.cap() == null ? null : request.cap().trim();
        String proofText = request == null || request.proofThreshold() == null ? null
                : request.proofThreshold().trim();
        BigDecimal proof = null;
        if (proofText != null && !proofText.isEmpty()) {
            if (!proofText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The proof threshold must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            proof = new BigDecimal(proofText).setScale(2);
        }
        String noteText = request == null || request.noteThreshold() == null ? null
                : request.noteThreshold().trim();
        BigDecimal note = null;
        if (noteText != null && !noteText.isEmpty()) {
            if (!noteText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The note threshold must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            note = new BigDecimal(noteText).setScale(2);
        }
        String reviewText = request == null || request.reviewThreshold() == null ? null
                : request.reviewThreshold().trim();
        BigDecimal review = null;
        if (reviewText != null && !reviewText.isEmpty()) {
            if (!reviewText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The review threshold must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            review = new BigDecimal(reviewText).setScale(2);
        }
        BigDecimal cap = null;
        if (capText != null && !capText.isEmpty()) {
            if (!capText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The cap must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            cap = new BigDecimal(capText).setScale(2);
        }
        BigDecimal limit = null;
        if (limitText != null && !limitText.isEmpty()) {
            if (!limitText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The clerk limit must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            limit = new BigDecimal(limitText).setScale(2);
        }
        BigDecimal floor = null;
        if (floorText != null) {
            if (!floorText.matches(AMOUNT)) {
                throw new InvalidSheetException("The floor must be a number of 0.00 or more with at most two decimals.");
            }
            floor = new BigDecimal(floorText).setScale(2);
        }
        Integer terms = null;
        if (termsText != null) {
            if (!termsText.matches("\\d{1,4}")) {
                throw new InvalidSheetException("The terms must be a whole number of days, 0 or more.");
            }
            terms = Integer.parseInt(termsText);
        }
        java.util.Map<String, Integer> gradeTerms = new java.util.TreeMap<>();
        if (request != null && request.gradeTerms() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeTerms().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!People.isGrade(store, id, grade)) {
                    throw new InvalidSheetException("The grade " + grade + " is not a grade on the sheet.");
                }
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (!text.isEmpty() && !text.matches("\\d{1,4}")) {
                    throw new InvalidSheetException(
                            "The terms for grade " + grade + " must be a whole number of days, 0 or more, or blank.");
                }
                gradeTerms.put(grade, text.isEmpty() ? null : Integer.parseInt(text));
            }
        }
        java.util.Map<String, Integer> gradeGrace = new java.util.TreeMap<>();
        if (request != null && request.gradeGrace() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeGrace().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!People.isGrade(store, id, grade)) {
                    throw new InvalidSheetException("The grade " + grade + " is not a grade on the sheet.");
                }
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (!text.isEmpty() && !text.matches("\\d{1,4}")) {
                    throw new InvalidSheetException(
                            "The grace for grade " + grade + " must be a whole number of days, 0 or more, or blank.");
                }
                gradeGrace.put(grade, text.isEmpty() ? null : Integer.parseInt(text));
            }
        }
        java.util.Map<String, BigDecimal> gradeProof = new java.util.TreeMap<>();
        if (request != null && request.gradeProofThreshold() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeProofThreshold().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!People.isGrade(store, id, grade)) {
                    throw new InvalidSheetException("The grade " + grade + " is not a grade on the sheet.");
                }
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (!text.isEmpty() && !text.matches(AMOUNT)) {
                    throw new InvalidSheetException("The proof threshold for grade " + grade
                            + " must be a number of 0.00 or more with at most two decimals, or blank.");
                }
                gradeProof.put(grade, text.isEmpty() ? null : new BigDecimal(text).setScale(2));
            }
        }
        java.util.Map<String, BigDecimal> gradeLimit = new java.util.TreeMap<>();
        if (request != null && request.gradeClerkLimit() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeClerkLimit().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!People.isGrade(store, id, grade)) {
                    throw new InvalidSheetException("The grade " + grade + " is not a grade on the sheet.");
                }
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (!text.isEmpty() && !text.matches(AMOUNT)) {
                    throw new InvalidSheetException("The clerk limit for grade " + grade
                            + " must be a number of 0.00 or more with at most two decimals, or blank.");
                }
                gradeLimit.put(grade, text.isEmpty() ? null : new BigDecimal(text).setScale(2));
            }
        }
        BigDecimal latePct = null;
        if (lateText != null) {
            if (!lateText.matches("\\d{1,5}(\\.\\d{1,2})?")) {
                throw new InvalidSheetException(
                        "The late percent must be a percent of 0.00 or more with at most two decimals.");
            }
            latePct = new BigDecimal(lateText).setScale(2);
        }
        java.time.LocalDate policy = null;
        if (policyText != null && !policyText.isEmpty()) {
            try {
                if (!policyText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    throw new java.time.format.DateTimeParseException("bad", policyText, 0);
                }
                policy = java.time.LocalDate.parse(policyText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetException("The policy date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        java.time.LocalDate numbering = null;
        if (numberingText != null && !numberingText.isEmpty()) {
            try {
                if (!numberingText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    throw new java.time.format.DateTimeParseException("bad", numberingText, 0);
                }
                numbering = java.time.LocalDate.parse(numberingText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetException("The period numbering from-date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        java.util.Map<String, java.time.LocalDate> from = new java.util.HashMap<>();
        if (request != null && request.from() != null) {
            for (java.util.Map.Entry<String, String> e : request.from().entrySet()) {
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (e.getKey() == null || text.isEmpty()) {
                    continue;
                }
                try {
                    if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) {
                        throw new java.time.format.DateTimeParseException("bad", text, 0);
                    }
                    from.put(e.getKey().trim(), java.time.LocalDate.parse(text));
                } catch (java.time.format.DateTimeParseException ex) {
                    throw new InvalidSheetException("The from-date must be a date (yyyy-mm-dd), or blank.");
                }
            }
        }
        String entryText = request == null || request.entryDate() == null ? null : request.entryDate().trim();
        java.time.LocalDate entry = null;
        if (entryText != null && !entryText.isEmpty()) {
            try {
                if (!entryText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    throw new java.time.format.DateTimeParseException("bad", entryText, 0);
                }
                entry = java.time.LocalDate.parse(entryText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetException("The entry date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        String potText = request == null || request.pot() == null ? null : request.pot().trim();
        BigDecimal pot = null;
        if (potText != null && !potText.isEmpty()) {
            if (!potText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The pot must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            pot = new BigDecimal(potText).setScale(2);
        }
        String alertText = request == null || request.alertThreshold() == null ? null
                : request.alertThreshold().trim();
        BigDecimal alert = null;
        if (alertText != null && !alertText.isEmpty()) {
            if (!alertText.matches(AMOUNT)) {
                throw new InvalidSheetException(
                        "The alert threshold must be a number of 0.00 or more with at most two decimals, or blank.");
            }
            alert = new BigDecimal(alertText).setScale(2);
        }
        String roundingText = request == null || request.rounding() == null ? null : request.rounding().trim();
        if (roundingText != null && !roundingText.isEmpty() && !roundingText.equals("half-up")
                && !roundingText.equals("half-even")) {
            throw new InvalidSheetException("The rounding mode must be half-up or half-even, or blank.");
        }
        String graceText = request == null || request.graceDays() == null ? null : request.graceDays().trim();
        Integer grace = null;
        if (graceText != null && !graceText.isEmpty()) {
            if (!graceText.matches("\\d{1,4}")) {
                throw new InvalidSheetException("The grace days must be a whole number of days, 0 or more, or blank.");
            }
            grace = Integer.parseInt(graceText);
        }
        String escalateText = request == null || request.escalateAfter() == null ? null
                : request.escalateAfter().trim();
        Integer escalate = null;
        if (escalateText != null && !escalateText.isEmpty()) {
            if (!escalateText.matches("\\d{1,4}")) {
                throw new InvalidSheetException(
                        "The escalation gap must be a whole number of days, 0 or more, or blank.");
            }
            escalate = Integer.parseInt(escalateText);
        }
        String scoreMidText = request == null || request.scoreMid() == null ? null : request.scoreMid().trim();
        Integer scoreMid = null;
        if (scoreMidText != null && !scoreMidText.isEmpty()) {
            if (!scoreMidText.matches("-?\\d{1,9}")) {
                throw new InvalidSheetException("The mid score threshold must be a whole number, or blank.");
            }
            scoreMid = Integer.parseInt(scoreMidText);
        }
        String scoreLogText = request == null || request.scoreLog() == null ? null : request.scoreLog().trim();
        if (scoreLogText != null && !scoreLogText.isEmpty() && !scoreLogText.equals("on")) {
            throw new InvalidSheetException("The score log must be on, or blank.");
        }
        String scoreHighText = request == null || request.scoreHigh() == null ? null : request.scoreHigh().trim();
        Integer scoreHigh = null;
        if (scoreHighText != null && !scoreHighText.isEmpty()) {
            if (!scoreHighText.matches("-?\\d{1,9}")) {
                throw new InvalidSheetException("The high score threshold must be a whole number, or blank.");
            }
            scoreHigh = Integer.parseInt(scoreHighText);
        }
        String slaText = request == null || request.reviewSla() == null ? null : request.reviewSla().trim();
        Integer sla = null;
        if (slaText != null && !slaText.isEmpty()) {
            if (!slaText.matches("\\d{1,4}")) {
                throw new InvalidSheetException("The review SLA must be a whole number of days, 0 or more, or blank.");
            }
            sla = Integer.parseInt(slaText);
        }
        String pendingSlaText = request == null || request.pendingSla() == null ? null : request.pendingSla().trim();
        Integer pendingSla = null;
        if (pendingSlaText != null && !pendingSlaText.isEmpty()) {
            if (!pendingSlaText.matches("\\d{1,4}")) {
                throw new InvalidSheetException("The pending SLA must be a whole number of days, 0 or more, or blank.");
            }
            pendingSla = Integer.parseInt(pendingSlaText);
        }
        String maxOpenText = request == null || request.maxOpen() == null ? null : request.maxOpen().trim();
        Integer maxOpen = null;
        if (maxOpenText != null && !maxOpenText.isEmpty()) {
            if (!maxOpenText.matches("\\d{1,6}")) {
                throw new InvalidSheetException("The maximum of open claims must be a whole number, 0 or more, or blank.");
            }
            maxOpen = Integer.parseInt(maxOpenText);
        }
        String kindsText = request == null || request.proofKinds() == null ? null : request.proofKinds().trim();
        String kinds = null;
        if (kindsText != null) {
            java.util.List<String> listed = new java.util.ArrayList<>();
            for (String k : kindsText.split(",", -1)) {
                String t = k.trim();
                if (t.isEmpty() && kindsText.isEmpty()) {
                    continue;
                }
                if (!SheetStore.PROOF_KINDS.contains(t) || listed.contains(t)) {
                    throw new InvalidSheetException("The proof kinds must be a comma separated list of "
                            + String.join(", ", SheetStore.PROOF_KINDS) + ", each at most once, or blank.");
                }
                listed.add(t);
            }
            kinds = String.join(",", listed);
        }
        String defaultGradeText = request == null || request.defaultGrade() == null ? null
                : request.defaultGrade().trim();
        if (defaultGradeText != null && !defaultGradeText.isEmpty() && !People.isGrade(store, id, defaultGradeText)) {
            throw new InvalidSheetException("The default grade must be one of the sheet's grades, or blank.");
        }
        String fiscalText = request == null || request.fiscalStartMonth() == null ? null
                : request.fiscalStartMonth().trim();
        int fiscal = 0;
        if (fiscalText != null) {
            if (!fiscalText.matches("\\d{1,2}") || Integer.parseInt(fiscalText) < 1
                    || Integer.parseInt(fiscalText) > 12) {
                throw new InvalidSheetException("The fiscal year start month must be a whole number from 1 to 12.");
            }
            fiscal = Integer.parseInt(fiscalText);
        }
        java.util.Map<String, String> perms = new java.util.LinkedHashMap<>();
        if (request != null && request.permissions() != null) {
            for (String action : Permissions.ACTIONS) {
                if (request.permissions().containsKey(action)) {
                    perms.put(action, Permissions.normalise(action, request.permissions().get(action)));
                }
            }
            for (String action : request.permissions().keySet()) {
                if (action == null || !Permissions.ACTIONS.contains(action)) {
                    throw new InvalidSheetException(
                            "The permission must be for open, settle, void, reassign, close, reopen or today.");
                }
            }
        }
        String parentText = request == null || request.parent() == null ? null : request.parent().trim();
        if (parentText != null && !parentText.isEmpty()) {
            if (parentText.equals(id)) {
                throw new InvalidSheetException("A sheet cannot be its own parent.");
            }
            if (!store.exists(parentText)) {
                throw new InvalidSheetException("The parent sheet " + parentText + " has never been loaded.");
            }
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String up = store.parent(parentText); up != null && seen.add(up); up = store.parent(up)) {
                if (up.equals(id)) {
                    throw new InvalidSheetException(
                            "The parent sheet " + parentText + " has this sheet as an ancestor.");
                }
            }
        }
        store.ensure(id);
        java.time.LocalDate today = store.today(id);
        if (limitText != null) {
            store.setDated(id, "clerk-limit", from.getOrDefault("clerk-limit", today),
                    limit == null ? null : limit.toPlainString());
            store.addPolicyVersion(id, "clerk-limit", from.getOrDefault("clerk-limit", today),
                    limit == null ? null : limit.toPlainString());
            audit.record(changed(id, user, "clerk-limit", limit == null ? "" : limit.toPlainString(), from));
        }
        for (java.util.Map.Entry<String, BigDecimal> e : gradeLimit.entrySet()) {
            String key = "clerk-limit-" + e.getKey();
            String v = e.getValue() == null ? null : e.getValue().toPlainString();
            store.setDated(id, key, from.getOrDefault(key, today), v);
            audit.record(changed(id, user, key, v == null ? "" : v, from));
        }
        if (floor != null) {
            Rollup before = Rollup.of(id, store);
            store.setDated(id, "floor", from.getOrDefault("floor", today), floor.toPlainString());
            store.addPolicyVersion(id, "floor", from.getOrDefault("floor", today),
                    floor.toPlainString());
            audit.record(changed(id, user, "floor", floor.toPlainString(), from));
            Rollup.record(before, id, user, store, audit);
        }
        if (terms != null) {
            store.setDated(id, "terms", from.getOrDefault("terms", today), String.valueOf(terms));
            store.addPolicyVersion(id, "terms", from.getOrDefault("terms", today),
                    String.valueOf(terms));
            audit.record(changed(id, user, "terms", String.valueOf(terms), from));
        }
        for (java.util.Map.Entry<String, Integer> e : gradeTerms.entrySet()) {
            String key = "terms-" + e.getKey();
            store.setDated(id, key, from.getOrDefault(key, today), e.getValue() == null ? null : e.getValue().toString());
            audit.record(changed(id, user, key, e.getValue() == null ? "" : e.getValue().toString(), from));
        }
        for (java.util.Map.Entry<String, Integer> e : gradeGrace.entrySet()) {
            Rollup before = Rollup.of(id, store);
            String key = "grace-" + e.getKey();
            store.setDated(id, key, from.getOrDefault(key, today), e.getValue() == null ? null : e.getValue().toString());
            audit.record(changed(id, user, key, e.getValue() == null ? "" : e.getValue().toString(), from));
            Rollup.record(before, id, user, store, audit);
        }
        if (latePct != null) {
            Rollup before = Rollup.of(id, store);
            store.setDated(id, "late-pct", from.getOrDefault("late-pct", today), latePct.toPlainString());
            store.addPolicyVersion(id, "late-pct", from.getOrDefault("late-pct", today),
                    latePct.toPlainString());
            audit.record(changed(id, user, "late-pct", latePct.toPlainString(), from));
            Rollup.record(before, id, user, store, audit);
        }
        if (policyText != null) {
            Rollup before = Rollup.of(id, store);
            store.setPolicyDate(id, policy);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=policy-date",
                    "value=" + (policy == null ? "" : policy.toString())));
            Rollup.record(before, id, user, store, audit);
        }
        if (roundingText != null) {
            Rollup before = Rollup.of(id, store);
            store.setDated(id, "rounding", from.getOrDefault("rounding", today),
                    roundingText.isEmpty() ? null : roundingText);
            store.addPolicyVersion(id, "rounding", from.getOrDefault("rounding", today),
                    roundingText.isEmpty() ? null : roundingText);
            audit.record(changed(id, user, "rounding", roundingText, from));
            Rollup.record(before, id, user, store, audit);
        }
        if (numberingText != null) {
            store.setPeriodNumberingFrom(id, numbering);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=period-numbering-from",
                    "value=" + (numbering == null ? "" : numbering.toString())));
        }
        if (capText != null) {
            Rollup before = Rollup.of(id, store);
            store.setDated(id, "cap", from.getOrDefault("cap", today), cap == null ? null : cap.toPlainString());
            store.addPolicyVersion(id, "cap", from.getOrDefault("cap", today),
                    cap == null ? null : cap.toPlainString());
            audit.record(changed(id, user, "cap", cap == null ? "" : cap.toPlainString(), from));
            Rollup.record(before, id, user, store, audit);
        }
        if (proofText != null) {
            store.setDated(id, "proof-threshold", from.getOrDefault("proof-threshold", today),
                    proof == null ? null : proof.toPlainString());
            audit.record(changed(id, user, "proof-threshold", proof == null ? "" : proof.toPlainString(), from));
        }
        for (java.util.Map.Entry<String, BigDecimal> e : gradeProof.entrySet()) {
            String key = "proof-threshold-" + e.getKey();
            String v = e.getValue() == null ? null : e.getValue().toPlainString();
            store.setDated(id, key, from.getOrDefault(key, today), v);
            audit.record(changed(id, user, key, v == null ? "" : v, from));
        }
        if (noteText != null) {
            store.setDated(id, "note-threshold", from.getOrDefault("note-threshold", today),
                    note == null ? null : note.toPlainString());
            audit.record(changed(id, user, "note-threshold", note == null ? "" : note.toPlainString(), from));
        }
        if (reviewText != null) {
            store.setDated(id, "review-threshold", from.getOrDefault("review-threshold", today),
                    review == null ? null : review.toPlainString());
            audit.record(changed(id, user, "review-threshold", review == null ? "" : review.toPlainString(), from));
        }
        if (graceText != null) {
            store.setGraceDays(id, grace);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=grace-days",
                    "value=" + (grace == null ? "" : grace.toString())));
        }
        if (escalateText != null) {
            store.setEscalateAfter(id, escalate);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=escalate-after",
                    "value=" + (escalate == null ? "" : escalate.toString())));
        }
        if (scoreMidText != null) {
            store.setScoreMid(id, scoreMid);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=score-mid",
                    "value=" + (scoreMid == null ? "" : scoreMid.toString())));
        }
        if (scoreHighText != null) {
            store.setScoreHigh(id, scoreHigh);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=score-high",
                    "value=" + (scoreHigh == null ? "" : scoreHigh.toString())));
        }
        if (scoreLogText != null) {
            store.setScoreLog(id, !scoreLogText.isEmpty());
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=score-log", "value=" + scoreLogText));
        }
        if (slaText != null) {
            store.setReviewSla(id, sla);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=review-sla",
                    "value=" + (sla == null ? "" : sla.toString())));
        }
        if (pendingSlaText != null) {
            store.setPendingSla(id, pendingSla);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=pending-sla",
                    "value=" + (pendingSla == null ? "" : pendingSla.toString())));
        }
        if (maxOpenText != null) {
            store.setMaxOpen(id, maxOpen);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=max-open",
                    "value=" + (maxOpen == null ? "" : maxOpen.toString())));
        }
        if (entryText != null) {
            store.setEntryDate(id, entry);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=entry-date",
                    "value=" + (entry == null ? "" : entry.toString())));
        }
        if (potText != null) {
            // the pot moves the cuts, and with a cap the cuts move the due-totals
            Rollup before = Rollup.of(id, store);
            store.setPot(id, pot);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=pot",
                    "value=" + (pot == null ? "" : pot.toPlainString())));
            Rollup.record(before, id, user, store, audit);
        }
        if (alertText != null) {
            store.setAlertThreshold(id, alert);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=alert-threshold",
                    "value=" + (alert == null ? "" : alert.toPlainString())));
        }
        if (parentText != null) {
            Rollup before = Rollup.of(id, store);
            store.setParent(id, parentText.isEmpty() ? null : parentText);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=parent", "value=" + parentText));
            Rollup.record(before, id, user, store, audit);
        }
        if (kindsText != null) {
            store.setProofKinds(id, kinds);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=proof-kinds", "value=" + kinds));
        }
        if (defaultGradeText != null) {
            store.setDefaultGrade(id, defaultGradeText);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=default-grade", "value=" + defaultGradeText));
        }
        if (fiscalText != null) {
            store.setFiscalStartMonth(id, fiscal);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=fiscal-start-month",
                    "value=" + fiscal));
        }
        for (java.util.Map.Entry<String, String> e : perms.entrySet()) {
            store.setPermission(id, e.getKey(), e.getValue());
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=perm-" + e.getKey(),
                    "value=" + e.getValue()));
        }
        sheet.set(SheetResponse.of(id, store));
    }

    /** A SETTING_CHANGED line for a dated setting: from=<date> at its end when a from-date was given. */
    private static String changed(String id, String user, String key, String value,
            java.util.Map<String, java.time.LocalDate> from) {
        java.time.LocalDate date = from.get(key);
        return date == null
                ? AuditLines.line("SETTING_CHANGED", id, user, "key=" + key, "value=" + value)
                : AuditLines.line("SETTING_CHANGED", id, user, "key=" + key, "value=" + value, "from=" + date);
    }
}
