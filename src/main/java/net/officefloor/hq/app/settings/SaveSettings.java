package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/settings: save each setting the request carries (a null one is left as it
 * is; a dated one is recorded from its from-date, blank: the sheet's today) — the clerk limit (blank: no limit), the floor, the terms and each grade's own terms — audit each and answer with the settings. Every
 * value is checked before anything is written, so a refusal writes nothing. A floor or late
 * percent change moves dues, so the roll-up lines follow its audit line.
 */
public class SaveSettings {
    private static final Pattern DAYS = Pattern.compile("\\d{1,4}");
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void save(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            SettingsStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, SheetStore sheets, ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        String rawLimit = request == null || request.clerkLimit() == null ? null : request.clerkLimit().trim();
        String rawFloor = request == null || request.floor() == null ? null : request.floor().trim();
        String rawTerms = request == null || request.terms() == null ? null : request.terms().trim();
        String rawLate = request == null || request.latePct() == null ? null : request.latePct().trim();
        String rawPolicy = request == null || request.policyDate() == null ? null : request.policyDate().trim();
        BigDecimal limit = null;
        if (rawLimit != null && !rawLimit.isEmpty()) {
            if (!AMOUNT.matcher(rawLimit).matches()) {
                throw new InvalidSheetRequestException("Enter a clerk limit with up to two decimals, or leave it blank.");
            }
            limit = new BigDecimal(rawLimit).setScale(2);
        }
        BigDecimal floor = null;
        if (rawFloor != null) {
            if (!AMOUNT.matcher(rawFloor).matches()) {
                throw new InvalidSheetRequestException("Enter a floor of 0.00 or more with up to two decimals.");
            }
            floor = new BigDecimal(rawFloor).setScale(2);
        }
        Integer terms = null;
        if (rawTerms != null) {
            if (!DAYS.matcher(rawTerms).matches()) {
                throw new InvalidSheetRequestException("Enter terms as a whole number of days (0 or more).");
            }
            terms = Integer.parseInt(rawTerms);
        }
        java.util.Map<String, Integer> gradeTerms = new java.util.LinkedHashMap<>();
        String[] rawGradeTerms = request == null ? new String[3]
                : new String[] { request.termsA(), request.termsB(), request.termsC() };
        for (int g = 0; g < SettingsStore.GRADES.size(); g++) {
            String raw = rawGradeTerms[g] == null ? null : rawGradeTerms[g].trim();
            if (raw == null) {
                continue;
            }
            String grade = SettingsStore.GRADES.get(g);
            if (!DAYS.matcher(raw).matches()) {
                throw new InvalidSheetRequestException(
                        "Enter grade " + grade + " terms as a whole number of days (0 or more).");
            }
            gradeTerms.put(grade, Integer.parseInt(raw));
        }
        BigDecimal latePct = null;
        if (rawLate != null) {
            if (!AMOUNT.matcher(rawLate).matches()) {
                throw new InvalidSheetRequestException("Enter a late percent of 0.00 or more with up to two decimals.");
            }
            latePct = new BigDecimal(rawLate).setScale(2);
        }
        String rawNumbering = request == null || request.periodNumberingFrom() == null ? null
                : request.periodNumberingFrom().trim();
        java.time.LocalDate policy = null;
        if (rawPolicy != null && !rawPolicy.isEmpty()) {
            try {
                policy = java.time.LocalDate.parse(rawPolicy, java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd")
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a policy date as yyyy-mm-dd, or leave it blank.");
            }
        }
        String rawCap = request == null || request.cap() == null ? null : request.cap().trim();
        BigDecimal cap = null;
        if (rawCap != null && !rawCap.isEmpty()) {
            if (!AMOUNT.matcher(rawCap).matches()) {
                throw new InvalidSheetRequestException("Enter a cap with up to two decimals, or leave it blank.");
            }
            cap = new BigDecimal(rawCap).setScale(2);
        }
        String rawThreshold = request == null || request.proofThreshold() == null ? null
                : request.proofThreshold().trim();
        BigDecimal threshold = null;
        if (rawThreshold != null && !rawThreshold.isEmpty()) {
            if (!AMOUNT.matcher(rawThreshold).matches()) {
                throw new InvalidSheetRequestException("Enter a proof threshold with up to two decimals, or leave it blank.");
            }
            threshold = new BigDecimal(rawThreshold).setScale(2);
        }
        String rawNoteThreshold = request == null || request.noteThreshold() == null ? null
                : request.noteThreshold().trim();
        BigDecimal noteThreshold = null;
        if (rawNoteThreshold != null && !rawNoteThreshold.isEmpty()) {
            if (!AMOUNT.matcher(rawNoteThreshold).matches()) {
                throw new InvalidSheetRequestException("Enter a note threshold with up to two decimals, or leave it blank.");
            }
            noteThreshold = new BigDecimal(rawNoteThreshold).setScale(2);
        }
        String rawReviewThreshold = request == null || request.reviewThreshold() == null ? null
                : request.reviewThreshold().trim();
        BigDecimal reviewThreshold = null;
        if (rawReviewThreshold != null && !rawReviewThreshold.isEmpty()) {
            if (!AMOUNT.matcher(rawReviewThreshold).matches()) {
                throw new InvalidSheetRequestException("Enter a review threshold with up to two decimals, or leave it blank.");
            }
            reviewThreshold = new BigDecimal(rawReviewThreshold).setScale(2);
        }
        java.time.LocalDate numberingFrom = null;
        if (rawNumbering != null && !rawNumbering.isEmpty()) {
            try {
                numberingFrom = java.time.LocalDate.parse(rawNumbering, java.time.format.DateTimeFormatter
                        .ofPattern("uuuu-MM-dd").withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a period numbering from-date as yyyy-mm-dd, or leave it blank.");
            }
        }
        // each dated setting's from-date: blank (or left out) is the sheet's today, and then no from= is audited
        java.time.LocalDate limitFrom = from(request == null ? null : request.clerkLimitFrom(), "clerk limit");
        java.time.LocalDate floorFrom = from(request == null ? null : request.floorFrom(), "floor");
        java.time.LocalDate termsFrom = from(request == null ? null : request.termsFrom(), "terms");
        java.time.LocalDate lateFrom = from(request == null ? null : request.latePctFrom(), "late percent");
        java.time.LocalDate capFrom = from(request == null ? null : request.capFrom(), "cap");
        java.time.LocalDate thresholdFrom = from(request == null ? null : request.proofThresholdFrom(), "proof threshold");
        java.time.LocalDate noteThresholdFrom = from(request == null ? null : request.noteThresholdFrom(), "note threshold");
        java.time.LocalDate reviewThresholdFrom = from(request == null ? null : request.reviewThresholdFrom(), "review threshold");
        java.util.Map<String, java.time.LocalDate> gradeFrom = new java.util.HashMap<>();
        String[] rawGradeFrom = request == null ? new String[3]
                : new String[] { request.termsAFrom(), request.termsBFrom(), request.termsCFrom() };
        for (int g = 0; g < SettingsStore.GRADES.size(); g++) {
            String grade = SettingsStore.GRADES.get(g);
            gradeFrom.put(grade, from(rawGradeFrom[g], "grade " + grade + " terms"));
        }
        String rawGrace = request == null || request.graceDays() == null ? null : request.graceDays().trim();
        Integer grace = null;
        if (rawGrace != null && !rawGrace.isEmpty()) {
            if (!DAYS.matcher(rawGrace).matches()) {
                throw new InvalidSheetRequestException("Enter grace days as a whole number of days (0 or more), or leave it blank.");
            }
            grace = Integer.parseInt(rawGrace);
        }
        // each grade's grace days (dated): blank means none
        java.util.Map<String, String> gradeGrace = new java.util.LinkedHashMap<>();
        java.util.Map<String, java.time.LocalDate> graceFrom = new java.util.HashMap<>();
        String[] rawGradeGrace = request == null ? new String[3]
                : new String[] { request.graceA(), request.graceB(), request.graceC() };
        String[] rawGraceFrom = request == null ? new String[3]
                : new String[] { request.graceAFrom(), request.graceBFrom(), request.graceCFrom() };
        for (int g = 0; g < SettingsStore.GRADES.size(); g++) {
            String raw = rawGradeGrace[g] == null ? null : rawGradeGrace[g].trim();
            if (raw == null) {
                continue;
            }
            String grade = SettingsStore.GRADES.get(g);
            if (!raw.isEmpty() && !DAYS.matcher(raw).matches()) {
                throw new InvalidSheetRequestException(
                        "Enter grade " + grade + " grace days as a whole number of days (0 or more), or leave it blank.");
            }
            gradeGrace.put(grade, raw.isEmpty() ? "" : String.valueOf(Integer.parseInt(raw)));
            graceFrom.put(grade, from(rawGraceFrom[g], "grade " + grade + " grace"));
        }
        // each grade's own proof threshold (dated): blank means none (the sheet's applies)
        java.util.Map<String, String> gradeThreshold = new java.util.LinkedHashMap<>();
        java.util.Map<String, java.time.LocalDate> gradeThresholdFrom = new java.util.HashMap<>();
        String[] rawGradeThreshold = request == null ? new String[3]
                : new String[] { request.proofThresholdA(), request.proofThresholdB(), request.proofThresholdC() };
        String[] rawGradeThresholdFrom = request == null ? new String[3]
                : new String[] { request.proofThresholdAFrom(), request.proofThresholdBFrom(), request.proofThresholdCFrom() };
        for (int g = 0; g < SettingsStore.GRADES.size(); g++) {
            String raw = rawGradeThreshold[g] == null ? null : rawGradeThreshold[g].trim();
            if (raw == null) {
                continue;
            }
            String grade = SettingsStore.GRADES.get(g);
            if (!raw.isEmpty() && !AMOUNT.matcher(raw).matches()) {
                throw new InvalidSheetRequestException(
                        "Enter a grade " + grade + " proof threshold with up to two decimals, or leave it blank.");
            }
            gradeThreshold.put(grade, raw.isEmpty() ? "" : new BigDecimal(raw).setScale(2).toPlainString());
            gradeThresholdFrom.put(grade, from(rawGradeThresholdFrom[g], "grade " + grade + " proof threshold"));
        }
        // each grade's own clerk limit (dated): blank means none (the sheet's applies)
        java.util.Map<String, String> gradeLimit = new java.util.LinkedHashMap<>();
        java.util.Map<String, java.time.LocalDate> gradeLimitFrom = new java.util.HashMap<>();
        String[] rawGradeLimit = request == null ? new String[3]
                : new String[] { request.clerkLimitA(), request.clerkLimitB(), request.clerkLimitC() };
        String[] rawGradeLimitFrom = request == null ? new String[3]
                : new String[] { request.clerkLimitAFrom(), request.clerkLimitBFrom(), request.clerkLimitCFrom() };
        for (int g = 0; g < SettingsStore.GRADES.size(); g++) {
            String raw = rawGradeLimit[g] == null ? null : rawGradeLimit[g].trim();
            if (raw == null) {
                continue;
            }
            String grade = SettingsStore.GRADES.get(g);
            if (!raw.isEmpty() && !AMOUNT.matcher(raw).matches()) {
                throw new InvalidSheetRequestException(
                        "Enter a grade " + grade + " clerk limit with up to two decimals, or leave it blank.");
            }
            gradeLimit.put(grade, raw.isEmpty() ? "" : new BigDecimal(raw).setScale(2).toPlainString());
            gradeLimitFrom.put(grade, from(rawGradeLimitFrom[g], "grade " + grade + " clerk limit"));
        }
        String rawEntry = request == null || request.entryDate() == null ? null : request.entryDate().trim();
        java.time.LocalDate entryDate = null;
        if (rawEntry != null && !rawEntry.isEmpty()) {
            try {
                entryDate = java.time.LocalDate.parse(rawEntry, java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd")
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter an entry date as yyyy-mm-dd, or leave it blank.");
            }
        }
        String rawPot = request == null || request.pot() == null ? null : request.pot().trim();
        BigDecimal pot = null;
        if (rawPot != null && !rawPot.isEmpty()) {
            if (!AMOUNT.matcher(rawPot).matches()) {
                throw new InvalidSheetRequestException("Enter a pot with up to two decimals, or leave it blank.");
            }
            pot = new BigDecimal(rawPot).setScale(2);
        }
        String rawAlert = request == null || request.alertThreshold() == null ? null
                : request.alertThreshold().trim();
        BigDecimal alertThreshold = null;
        if (rawAlert != null && !rawAlert.isEmpty()) {
            if (!AMOUNT.matcher(rawAlert).matches()) {
                throw new InvalidSheetRequestException("Enter an alert threshold with up to two decimals, or leave it blank.");
            }
            alertThreshold = new BigDecimal(rawAlert).setScale(2);
        }
        // the rounding mode (dated): half-up or half-even; blank means none (the policy date decides)
        String rawRounding = request == null || request.rounding() == null ? null : request.rounding().trim();
        if (rawRounding != null && !rawRounding.isEmpty() && !SettingsStore.ROUNDING_MODES.contains(rawRounding)) {
            throw new InvalidSheetRequestException("Enter a rounding mode of half-up or half-even, or leave it blank.");
        }
        java.time.LocalDate roundingFrom = from(request == null ? null : request.roundingFrom(), "rounding");
        // each permission entry: a comma separated list of roles (clerk, steward); blank keeps the standing rule
        java.util.Map<String, String> perms = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> rawPerms = request == null || request.permissions() == null ? java.util.Map.of()
                : request.permissions();
        for (String key : rawPerms.keySet()) {
            if (!SettingsStore.PERM_ACTIONS.contains(key)) {
                throw new InvalidSheetRequestException("Choose a permission of open, settle, void, reassign, close, reopen or today.");
            }
        }
        for (String action : SettingsStore.PERM_ACTIONS) {
            String raw = rawPerms.get(action);
            if (raw == null) {
                continue;
            }
            java.util.List<String> roles = new java.util.ArrayList<>();
            for (String part : raw.split(",", -1)) {
                String role = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (raw.trim().isEmpty()) {
                    break;
                }
                if (!SettingsStore.CLERK.equals(role) && !SettingsStore.STEWARD.equals(role)) {
                    throw new InvalidSheetRequestException("Enter who may " + action
                            + " as a comma separated list of clerk and steward, or leave it blank.");
                }
                if (!roles.contains(role)) {
                    roles.add(role);
                }
            }
            perms.put(action, String.join(",", roles));
        }
        // the parent: blank clears it; else a sheet that exists, not this sheet nor one that has it as an ancestor
        String rawParent = request == null || request.parent() == null ? null : request.parent().trim();
        if (rawParent != null && !rawParent.isEmpty()) {
            if (rawParent.equals(sheet)) {
                throw new InvalidSheetRequestException("A sheet cannot be its own parent.");
            }
            if (!sheets.exists(rawParent)) {
                throw new InvalidSheetRequestException("Choose a parent sheet that exists (has been loaded).");
            }
            if (SettingsStore.lineage(store.jdbc(), rawParent, Integer.MAX_VALUE).contains(sheet)) {
                throw new InvalidSheetRequestException("Choose a parent sheet that does not have this sheet as an ancestor.");
            }
        }
        // the fiscal year start month: a whole number 1 to 12 (not dated)
        String rawFiscal = request == null || request.fiscalStartMonth() == null ? null
                : request.fiscalStartMonth().trim();
        Integer fiscalStart = null;
        if (rawFiscal != null) {
            if (!rawFiscal.matches("\\d{1,2}") || Integer.parseInt(rawFiscal) < 1 || Integer.parseInt(rawFiscal) > 12) {
                throw new InvalidSheetRequestException("Enter a fiscal year start month from 1 to 12.");
            }
            fiscalStart = Integer.parseInt(rawFiscal);
        }
        // the escalation gap: whole days between reminders at which a reminder escalates (blank: off; not dated)
        String rawEscalate = request == null || request.escalateAfter() == null ? null : request.escalateAfter().trim();
        Integer escalateAfter = null;
        if (rawEscalate != null && !rawEscalate.isEmpty()) {
            if (!DAYS.matcher(rawEscalate).matches()) {
                throw new InvalidSheetRequestException("Enter an escalation gap as a whole number of days (0 or more), or leave it blank.");
            }
            escalateAfter = Integer.parseInt(rawEscalate);
        }
        // the review SLA: whole days a claim may stay in REVIEW past its review day (blank: none; not dated)
        String rawReviewSla = request == null || request.reviewSla() == null ? null : request.reviewSla().trim();
        Integer reviewSla = null;
        if (rawReviewSla != null && !rawReviewSla.isEmpty()) {
            if (!DAYS.matcher(rawReviewSla).matches()) {
                throw new InvalidSheetRequestException("Enter a review SLA as a whole number of days (0 or more), or leave it blank.");
            }
            reviewSla = Integer.parseInt(rawReviewSla);
        }
        // the pending SLA: whole days a claim may stay PENDING past its pending day (blank: none; not dated)
        String rawPendingSla = request == null || request.pendingSla() == null ? null : request.pendingSla().trim();
        Integer pendingSla = null;
        if (rawPendingSla != null && !rawPendingSla.isEmpty()) {
            if (!DAYS.matcher(rawPendingSla).matches()) {
                throw new InvalidSheetRequestException("Enter a pending SLA as a whole number of days (0 or more), or leave it blank.");
            }
            pendingSla = Integer.parseInt(rawPendingSla);
        }
        // the score thresholds: whole numbers, possibly negative (blank: none; not dated)
        String rawScoreMid = request == null || request.scoreMid() == null ? null : request.scoreMid().trim();
        Integer scoreMid = wholeNumber(rawScoreMid, "mid");
        String rawScoreHigh = request == null || request.scoreHigh() == null ? null : request.scoreHigh().trim();
        Integer scoreHigh = wholeNumber(rawScoreHigh, "high");
        // the maximum of open claims per person: a whole number (blank: none; not dated)
        String rawMaxOpen = request == null || request.maxOpen() == null ? null : request.maxOpen().trim();
        Integer maxOpen = null;
        if (rawMaxOpen != null && !rawMaxOpen.isEmpty()) {
            if (!rawMaxOpen.matches("\\d{1,9}")) {
                throw new InvalidSheetRequestException("Enter the maximum of open claims as a whole number (0 or more), or leave it blank.");
            }
            maxOpen = Integer.parseInt(rawMaxOpen);
        }
        // the score log switch: on or blank (not dated)
        String rawScoreLog = request == null || request.scoreLog() == null ? null : request.scoreLog().trim();
        if (rawScoreLog != null && !rawScoreLog.isEmpty() && !"on".equals(rawScoreLog)) {
            throw new InvalidSheetRequestException("Enter the score log as on, or leave it blank.");
        }
        // the proof kinds: a comma separated list of receipt and photo (blank: none; not dated)
        String rawProofKinds = request == null || request.proofKinds() == null ? null : request.proofKinds().trim();
        java.util.List<String> proofKinds = new java.util.ArrayList<>();
        if (rawProofKinds != null && !rawProofKinds.isEmpty()) {
            for (String part : rawProofKinds.split(",", -1)) {
                String kind = part.trim();
                if (!SettingsStore.PROOF_KIND_VALUES.contains(kind)) {
                    throw new InvalidSheetRequestException("Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank.");
                }
                if (!proofKinds.contains(kind)) {
                    proofKinds.add(kind);
                }
            }
        }
        // the default grade: one of the grades (blank: A; not dated)
        String rawDefaultGrade = request == null || request.defaultGrade() == null ? null
                : request.defaultGrade().trim().toUpperCase(java.util.Locale.ROOT);
        if (rawDefaultGrade != null && !rawDefaultGrade.isEmpty() && !SettingsStore.GRADES.contains(rawDefaultGrade)) {
            throw new InvalidSheetRequestException("Choose a default grade of A, B or C, or leave it blank.");
        }
        java.time.LocalDate today = sheets.today(sheet);
        if (rawLimit != null) {
            store.setDated(sheet, SettingsStore.CLERK_LIMIT, or(limitFrom, today),
                    limit == null ? null : limit.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.CLERK_LIMIT
                    + " value=" + (limit == null ? "" : limit.toPlainString()) + fromText(limitFrom));
        }
        // a grade's clerk limit only decides whether a clerk's settle waits for a steward: it moves no figure
        for (java.util.Map.Entry<String, String> e : gradeLimit.entrySet()) {
            java.time.LocalDate given = gradeLimitFrom.get(e.getKey());
            store.setDated(sheet, SettingsStore.clerkLimitKey(e.getKey()), or(given, today),
                    e.getValue().isEmpty() ? null : e.getValue());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key="
                    + SettingsStore.clerkLimitKey(e.getKey()) + " value=" + e.getValue() + fromText(given));
        }
        if (floor != null) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, SettingsStore.FLOOR, or(floorFrom, today), floor.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.FLOOR + " value="
                    + floor.toPlainString() + fromText(floorFrom));
            rollup.report(sheet, by, before);
        }
        // a claim's due-by is fixed when it is created, so changing terms moves no due: no roll-up lines follow
        if (terms != null) {
            store.setDated(sheet, SettingsStore.TERMS, or(termsFrom, today), String.valueOf(terms));
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.TERMS + " value="
                    + terms + fromText(termsFrom));
        }
        for (java.util.Map.Entry<String, Integer> e : gradeTerms.entrySet()) {
            java.time.LocalDate given = gradeFrom.get(e.getKey());
            store.setDated(sheet, SettingsStore.termsKey(e.getKey()), or(given, today), String.valueOf(e.getValue()));
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.termsKey(e.getKey())
                    + " value=" + e.getValue() + fromText(given));
        }
        if (latePct != null) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, SettingsStore.LATE_PCT, or(lateFrom, today), latePct.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.LATE_PCT
                    + " value=" + latePct.toPlainString() + fromText(lateFrom));
            rollup.report(sheet, by, before);
        }
        if (rawPolicy != null) {
            // the policy date decides how live figures round, so the roll-up lines follow its audit line
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setPolicyDate(sheet, policy);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.POLICY_DATE
                    + " value=" + (policy == null ? "" : policy.toString()));
            rollup.report(sheet, by, before);
        }
        if (rawRounding != null) {
            // the rounding mode decides how live figures round, so the roll-up lines follow its audit line
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, SettingsStore.ROUNDING, or(roundingFrom, today),
                    rawRounding.isEmpty() ? null : rawRounding);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.ROUNDING
                    + " value=" + rawRounding + fromText(roundingFrom));
            rollup.report(sheet, by, before);
        }
        if (rawNumbering != null) {
            // numbering touches no figure, so no roll-up lines follow
            store.setPeriodNumberingFrom(sheet, numberingFrom);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.PERIOD_NUMBERING_FROM
                    + " value=" + (numberingFrom == null ? "" : numberingFrom.toString()));
        }
        if (rawCap != null) {
            // the cap holds down due-totals, so the roll-up lines follow its audit line
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setDated(sheet, SettingsStore.CAP, or(capFrom, today), cap == null ? null : cap.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.CAP + " value="
                    + (cap == null ? "" : cap.toPlainString()) + fromText(capFrom));
            rollup.report(sheet, by, before);
        }
        if (rawThreshold != null) {
            // the threshold only decides whether a settle needs a proof: it moves no figure, so no roll-up lines follow
            store.setDated(sheet, SettingsStore.PROOF_THRESHOLD, or(thresholdFrom, today),
                    threshold == null ? null : threshold.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.PROOF_THRESHOLD
                    + " value=" + (threshold == null ? "" : threshold.toPlainString()) + fromText(thresholdFrom));
        }
        // a grade's proof threshold only decides whether a settle needs a proof: it moves no figure, so no roll-up lines follow
        for (java.util.Map.Entry<String, String> e : gradeThreshold.entrySet()) {
            java.time.LocalDate given = gradeThresholdFrom.get(e.getKey());
            store.setDated(sheet, SettingsStore.proofThresholdKey(e.getKey()), or(given, today),
                    e.getValue().isEmpty() ? null : e.getValue());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key="
                    + SettingsStore.proofThresholdKey(e.getKey()) + " value=" + e.getValue() + fromText(given));
        }
        if (rawNoteThreshold != null) {
            // the note threshold only decides whether an open needs a note: it moves no figure, so no roll-up lines follow
            store.setDated(sheet, SettingsStore.NOTE_THRESHOLD, or(noteThresholdFrom, today),
                    noteThreshold == null ? null : noteThreshold.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.NOTE_THRESHOLD
                    + " value=" + (noteThreshold == null ? "" : noteThreshold.toPlainString()) + fromText(noteThresholdFrom));
        }
        if (rawReviewThreshold != null) {
            // the review threshold only decides where an open ends (REVIEW or OPEN): it moves no figure, so no roll-up lines follow
            store.setDated(sheet, SettingsStore.REVIEW_THRESHOLD, or(reviewThresholdFrom, today),
                    reviewThreshold == null ? null : reviewThreshold.toPlainString());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.REVIEW_THRESHOLD
                    + " value=" + (reviewThreshold == null ? "" : reviewThreshold.toPlainString()) + fromText(reviewThresholdFrom));
        }
        // a grade's grace moves when its claims are overdue and their late charges, so the roll-up lines follow
        for (java.util.Map.Entry<String, String> e : gradeGrace.entrySet()) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            java.time.LocalDate given = graceFrom.get(e.getKey());
            store.setDated(sheet, SettingsStore.graceKey(e.getKey()), or(given, today),
                    e.getValue().isEmpty() ? null : e.getValue());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.graceKey(e.getKey())
                    + " value=" + e.getValue() + fromText(given));
            rollup.report(sheet, by, before);
        }
        // a permission decides only who may act: it moves no figure, so no roll-up lines follow
        for (java.util.Map.Entry<String, String> e : perms.entrySet()) {
            store.setPermission(sheet, e.getKey(), e.getValue());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.permKey(e.getKey())
                    + " value=" + e.getValue());
        }
        // grace days only decide when a today change closes periods: they move no figure, so no roll-up lines follow
        if (rawGrace != null) {
            store.setGraceDays(sheet, grace);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.GRACE_DAYS
                    + " value=" + (grace == null ? "" : String.valueOf(grace)));
        }
        // the entry date only decides the default date of a new claim: it moves no figure, so no roll-up lines follow
        if (rawEntry != null) {
            store.setEntryDate(sheet, entryDate);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.ENTRY_DATE
                    + " value=" + (entryDate == null ? "" : entryDate.toString()));
        }
        // the pot decides each balanced pool's cuts, and the cap covers a due-total plus the cut total, so the
        // roll-up lines follow its audit line
        if (rawPot != null) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setPot(sheet, pot);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.POT
                    + " value=" + (pot == null ? "" : pot.toPlainString()));
            rollup.report(sheet, by, before);
        }
        // the alert threshold only decides when later changes write ALERT lines: it moves no figure, so no roll-up lines follow
        if (rawAlert != null) {
            store.setAlertThreshold(sheet, alertThreshold);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.ALERT_THRESHOLD
                    + " value=" + (alertThreshold == null ? "" : alertThreshold.toPlainString()));
        }
        // the parent's rates fill in where this sheet has none, so the roll-up lines follow its audit line
        if (rawParent != null) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setParent(sheet, rawParent);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.PARENT
                    + " value=" + rawParent);
            rollup.report(sheet, by, before);
        }
        // the fiscal start month only names fiscal years: it moves no figure, so no roll-up lines follow
        if (fiscalStart != null) {
            store.setFiscalStartMonth(sheet, fiscalStart);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.FISCAL_START_MONTH
                    + " value=" + fiscalStart);
        }
        // the escalation gap only decides when a reminder writes an ESCALATE line: it moves no figure, so no roll-up lines follow
        if (rawEscalate != null) {
            store.setEscalateAfter(sheet, escalateAfter);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.ESCALATE_AFTER
                    + " value=" + (escalateAfter == null ? "" : String.valueOf(escalateAfter)));
        }
        // the review SLA only decides which REVIEW claims show as review-late: it moves no figure
        if (rawReviewSla != null) {
            store.setReviewSla(sheet, reviewSla);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.REVIEW_SLA
                    + " value=" + (reviewSla == null ? "" : String.valueOf(reviewSla)));
        }
        // the pending SLA only decides which PENDING claims show as pending-late: it moves no figure
        if (rawPendingSla != null) {
            store.setWholeSetting(sheet, SettingsStore.PENDING_SLA, pendingSla);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.PENDING_SLA
                    + " value=" + (pendingSla == null ? "" : String.valueOf(pendingSla)));
        }
        // the score thresholds only decide the band each person shows: they move no figure
        if (rawScoreMid != null) {
            store.setWholeSetting(sheet, SettingsStore.SCORE_MID, scoreMid);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.SCORE_MID
                    + " value=" + (scoreMid == null ? "" : String.valueOf(scoreMid)));
        }
        if (rawScoreHigh != null) {
            store.setWholeSetting(sheet, SettingsStore.SCORE_HIGH, scoreHigh);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.SCORE_HIGH
                    + " value=" + (scoreHigh == null ? "" : String.valueOf(scoreHigh)));
        }
        // the score log only decides what a change of the sheet's today writes: it moves no figure
        if (rawScoreLog != null) {
            store.setScoreLog(sheet, !rawScoreLog.isEmpty());
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.SCORE_LOG
                    + " value=" + rawScoreLog);
        }
        // the maximum of open claims only decides which later openings are refused: it moves no figure
        if (rawMaxOpen != null) {
            store.setWholeSetting(sheet, SettingsStore.MAX_OPEN, maxOpen);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.MAX_OPEN
                    + " value=" + (maxOpen == null ? "" : String.valueOf(maxOpen)));
        }
        // the proof kinds only decide which proofs a settle needs: they move no figure, so no roll-up lines follow
        if (rawProofKinds != null) {
            store.setProofKinds(sheet, proofKinds);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.PROOF_KINDS
                    + " value=" + String.join(",", proofKinds));
        }
        // the default grade only decides the grade of people added later: it changes no one, so no roll-up lines follow
        if (rawDefaultGrade != null) {
            store.setDefaultGrade(sheet, rawDefaultGrade);
            audit.record("SETTING_CHANGED sheet=" + sheet + " by=" + by + " key=" + SettingsStore.DEFAULT_GRADE
                    + " value=" + rawDefaultGrade);
        }
        response.send(store.load(sheet));
    }

    /** A score threshold as given (a whole number, possibly negative); null when blank or left out. */
    private static Integer wholeNumber(String raw, String which) throws InvalidSheetRequestException {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        if (!raw.matches("-?\\d{1,9}")) {
            throw new InvalidSheetRequestException("Enter the " + which + " score threshold as a whole number, or leave it blank.");
        }
        return Integer.parseInt(raw);
    }

    /** A from-date as given (yyyy-mm-dd); null when blank or left out. */
    private static java.time.LocalDate from(String raw, String what) throws InvalidSheetRequestException {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            return null;
        }
        try {
            return java.time.LocalDate.parse(v, java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd")
                    .withResolverStyle(java.time.format.ResolverStyle.STRICT));
        } catch (java.time.format.DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter the " + what + " from-date as yyyy-mm-dd, or leave it blank.");
        }
    }

    private static java.time.LocalDate or(java.time.LocalDate given, java.time.LocalDate today) {
        return given != null ? given : today;
    }

    /** The audit field of a from-date that was given; nothing when it was left blank. */
    private static String fromText(java.time.LocalDate given) {
        return given == null ? "" : " from=" + given;
    }
}
