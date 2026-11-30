package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a save of the settings: a signed-in user, a loaded sheet, a clerk limit of 0.00 or more
 * (blank for none) and a floor of 0.00 or more (blank for the default 1.00) and terms
 * of 0 or more whole days (blank for the default 14).
 */
public class ValidateSettings {

    private static final Pattern MONEY = Pattern.compile("\\d{1,9}(\\.\\d{1,2})?");

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,9}");

    private static final Pattern DAYS = Pattern.compile("\\d{1,4}");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            SettingRepository repository, Out<ValidSettings> settings) throws InvalidSettingException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidSettingException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String limit = request == null || request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        String floor = request == null || request.floor() == null ? "" : request.floor().trim();
        String terms = request == null || request.terms() == null ? "" : request.terms().trim();
        List<String> keys = request == null || request.keys() == null ? List.of(SettingRepository.CLERK_LIMIT)
                : request.keys();
        boolean setLimit = keys.contains(SettingRepository.CLERK_LIMIT);
        boolean setFloor = keys.contains(SettingRepository.FLOOR);
        boolean setTerms = keys.contains(SettingRepository.TERMS);
        String late = request == null || request.latePct() == null ? "" : request.latePct().trim();
        boolean setLate = keys.contains(SettingRepository.LATE_PCT);
        String policy = request == null || request.policyDate() == null ? "" : request.policyDate().trim();
        boolean setPolicy = keys.contains(SettingRepository.POLICY_DATE);
        String numbering = request == null || request.periodNumberingFrom() == null ? ""
                : request.periodNumberingFrom().trim();
        boolean setNumbering = keys.contains(SettingRepository.PERIOD_NUMBERING_FROM);
        String cap = request == null || request.cap() == null ? "" : request.cap().trim();
        boolean setCap = keys.contains(SettingRepository.CAP);
        String proof = request == null || request.proofThreshold() == null ? "" : request.proofThreshold().trim();
        boolean setProof = keys.contains(SettingRepository.PROOF_THRESHOLD);
        String note = request == null || request.noteThreshold() == null ? "" : request.noteThreshold().trim();
        boolean setNote = keys.contains(SettingRepository.NOTE_THRESHOLD);
        String entry = request == null || request.entryDate() == null ? "" : request.entryDate().trim();
        boolean setEntry = keys.contains(SettingRepository.ENTRY_DATE);
        String grace = request == null || request.graceDays() == null ? "" : request.graceDays().trim();
        boolean setGrace = keys.contains(SettingRepository.GRACE_DAYS);
        String escalate = request == null || request.escalateAfter() == null ? "" : request.escalateAfter().trim();
        boolean setEscalate = keys.contains(SettingRepository.ESCALATE_AFTER);
        String reviewSla = request == null || request.reviewSla() == null ? "" : request.reviewSla().trim();
        boolean setReviewSla = keys.contains(SettingRepository.REVIEW_SLA);
        String pendingSla = request == null || request.pendingSla() == null ? "" : request.pendingSla().trim();
        boolean setPendingSla = keys.contains(SettingRepository.PENDING_SLA);
        String kindsText = request == null || request.proofKinds() == null ? "" : request.proofKinds().trim();
        boolean setKinds = keys.contains(SettingRepository.PROOF_KINDS);
        String defaultGrade = request == null || request.defaultGrade() == null ? "" : request.defaultGrade().trim();
        boolean setDefaultGrade = keys.contains(SettingRepository.DEFAULT_GRADE);
        String scoreMid = request == null || request.scoreMid() == null ? "" : request.scoreMid().trim();
        boolean setScoreMid = keys.contains(SettingRepository.SCORE_MID);
        String scoreHigh = request == null || request.scoreHigh() == null ? "" : request.scoreHigh().trim();
        boolean setScoreHigh = keys.contains(SettingRepository.SCORE_HIGH);
        String scoreLog = request == null || request.scoreLog() == null ? "" : request.scoreLog().trim();
        boolean setScoreLog = keys.contains(SettingRepository.SCORE_LOG);
        String maxOpen = request == null || request.maxOpen() == null ? "" : request.maxOpen().trim();
        boolean setMaxOpen = keys.contains(SettingRepository.MAX_OPEN);
        String pot = request == null || request.pot() == null ? "" : request.pot().trim();
        boolean setPot = keys.contains(SettingRepository.POT);
        String alert = request == null || request.alertThreshold() == null ? "" : request.alertThreshold().trim();
        boolean setAlert = keys.contains(SettingRepository.ALERT_THRESHOLD);
        String parent = request == null || request.parent() == null ? "" : request.parent().trim();
        boolean setParent = keys.contains(SettingRepository.PARENT);
        String fiscal = request == null || request.fiscalStartMonth() == null ? "" : request.fiscalStartMonth().trim();
        boolean setFiscal = keys.contains(SettingRepository.FISCAL_START_MONTH);
        String rounding = request == null || request.rounding() == null ? "" : request.rounding().trim();
        boolean setRounding = keys.contains(SettingRepository.ROUNDING);
        String review = request == null || request.reviewThreshold() == null ? "" : request.reviewThreshold().trim();
        boolean setReview = keys.contains(SettingRepository.REVIEW_THRESHOLD);
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSettingException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidSettingException("Load the sheet first.");
        }
        if (setLimit && !limit.isEmpty() && !MONEY.matcher(limit).matches()) {
            throw new InvalidSettingException("Enter a clerk limit of 0.00 or more, with at most two decimals.");
        }
        if (setFloor && !floor.isEmpty() && !MONEY.matcher(floor).matches()) {
            throw new InvalidSettingException("Enter a floor of 0.00 or more, with at most two decimals.");
        }
        if (setTerms && !terms.isEmpty() && !DAYS.matcher(terms).matches()) {
            throw new InvalidSettingException("Enter terms of 0 or more whole days.");
        }
        if (setLate && !late.isEmpty() && !MONEY.matcher(late).matches()) {
            throw new InvalidSettingException("Enter a late percent of 0.00 or more, with at most two decimals.");
        }
        if (setPolicy && !policy.isEmpty() && !isDate(policy)) {
            throw new InvalidSettingException("Enter a policy date as yyyy-mm-dd, or leave it blank for the sheet's today.");
        }
        if (setNumbering && !numbering.isEmpty() && !isDate(numbering)) {
            throw new InvalidSettingException("Enter a period numbering date as yyyy-mm-dd, or leave it blank for off.");
        }
        if (setCap && !cap.isEmpty() && !MONEY.matcher(cap).matches()) {
            throw new InvalidSettingException("Enter a cap of 0.00 or more, with at most two decimals, or leave it blank for none.");
        }
        if (setProof && !proof.isEmpty() && !MONEY.matcher(proof).matches()) {
            throw new InvalidSettingException("Enter a proof threshold of 0.00 or more, with at most two decimals, or leave it blank for none.");
        }
        if (setNote && !note.isEmpty() && !MONEY.matcher(note).matches()) {
            throw new InvalidSettingException("Enter a note threshold of 0.00 or more, with at most two decimals, or leave it blank for none.");
        }
        if (setReview && !review.isEmpty() && !MONEY.matcher(review).matches()) {
            throw new InvalidSettingException("Enter a review threshold of 0.00 or more, with at most two decimals, or leave it blank for none.");
        }
        if (setDefaultGrade && !defaultGrade.isEmpty() && !SettingRepository.GRADES.contains(defaultGrade)) {
            throw new InvalidSettingException("Choose a default grade of A, B or C, or leave it blank for A.");
        }
        if (setEntry && !entry.isEmpty() && !isDate(entry)) {
            throw new InvalidSettingException("Enter an entry date as yyyy-mm-dd, or leave it blank for off.");
        }
        if (setPot && !pot.isEmpty() && !MONEY.matcher(pot).matches()) {
            throw new InvalidSettingException("Enter a pot of 0.00 or more, with at most two decimals, or leave it blank for none.");
        }
        if (setAlert && !alert.isEmpty() && !MONEY.matcher(alert).matches()) {
            throw new InvalidSettingException("Enter an alert threshold of 0.00 or more, with at most two decimals, or leave it blank for off.");
        }
        if (setParent && !parent.isEmpty()) {
            if (parent.equals(id)) {
                throw new InvalidSettingException("A sheet cannot be its own parent.");
            }
            if (!repository.sheetExists(parent)) {
                throw new InvalidSettingException("Name a parent sheet that has been loaded.");
            }
            if (repository.ancestors(parent).contains(id)) {
                throw new InvalidSettingException("The parent sheet has this sheet as an ancestor.");
            }
        }
        if (setFiscal && !fiscal.isEmpty()
                && (!fiscal.matches("\\d{1,2}") || Integer.parseInt(fiscal) < 1 || Integer.parseInt(fiscal) > 12)) {
            throw new InvalidSettingException("Enter a fiscal start month of 1 to 12, or leave it blank for 1.");
        }
        if (setRounding && !rounding.isEmpty() && !SettingRepository.ROUNDING_MODES.contains(rounding)) {
            throw new InvalidSettingException("Enter a rounding mode of half-up or half-even, or leave it blank for none.");
        }
        if (setGrace && !grace.isEmpty() && !DAYS.matcher(grace).matches()) {
            throw new InvalidSettingException("Enter grace days of 0 or more whole days, or leave them blank for off.");
        }
        if (setReviewSla && !reviewSla.isEmpty() && !DAYS.matcher(reviewSla).matches()) {
            throw new InvalidSettingException("Enter a review SLA of 0 or more whole days, or leave it blank for none.");
        }
        if (setPendingSla && !pendingSla.isEmpty() && !DAYS.matcher(pendingSla).matches()) {
            throw new InvalidSettingException("Enter a pending SLA of 0 or more whole days, or leave it blank for none.");
        }
        if (setEscalate && !escalate.isEmpty() && !DAYS.matcher(escalate).matches()) {
            throw new InvalidSettingException("Enter an escalation gap of 0 or more whole days, or leave it blank for off.");
        }
        if (setScoreMid && !scoreMid.isEmpty() && !WHOLE.matcher(scoreMid).matches()) {
            throw new InvalidSettingException("Enter a mid score threshold as a whole number, or leave it blank for no bands.");
        }
        if (setScoreHigh && !scoreHigh.isEmpty() && !WHOLE.matcher(scoreHigh).matches()) {
            throw new InvalidSettingException("Enter a high score threshold as a whole number, or leave it blank for no bands.");
        }
        if (setMaxOpen && !maxOpen.isEmpty() && !DAYS.matcher(maxOpen).matches()) {
            throw new InvalidSettingException("Enter a maximum of open claims as a whole number, or leave it blank for none.");
        }
        if (setScoreLog && !scoreLog.isEmpty() && !"on".equals(scoreLog)) {
            throw new InvalidSettingException("Enter the score log as on, or leave it blank for off.");
        }
        java.util.List<String> kinds = new java.util.ArrayList<>();
        if (setKinds && !kindsText.isEmpty()) {
            for (String part : kindsText.split(",", -1)) {
                String kind = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (!SettingRepository.PROOF_KIND_NAMES.contains(kind)) {
                    throw new InvalidSettingException("Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank for none.");
                }
                if (!kinds.contains(kind)) kinds.add(kind);
            }
        }
        java.util.Map<String, String> froms = new java.util.HashMap<>();
        if (request.froms() != null) {
            for (String key : SettingRepository.DATED) {
                String from = request.froms().get(key) == null ? "" : request.froms().get(key).trim();
                if (from.isEmpty() || !keys.contains(key)) continue;
                if (!isDate(from)) {
                    throw new InvalidSettingException("Enter the from-date of " + key
                            + " as yyyy-mm-dd, or leave it blank for the sheet's today.");
                }
                froms.put(key, from);
            }
        }
        java.util.Map<String, String> gradeTerms = new java.util.LinkedHashMap<>();
        for (String g : SettingRepository.GRADES) {
            if (!keys.contains(SettingRepository.gradeTermsKey(g))) continue;
            String v = request.gradeTerms() == null || request.gradeTerms().get(g) == null ? ""
                    : request.gradeTerms().get(g).trim();
            if (!v.isEmpty() && !DAYS.matcher(v).matches()) {
                throw new InvalidSettingException("Enter terms for grade " + g + " of 0 or more whole days, or leave them blank for the sheet's terms.");
            }
            gradeTerms.put(g, v.isEmpty() ? "" : String.valueOf(Integer.parseInt(v)));
        }
        java.util.Map<String, String> gradeGrace = new java.util.LinkedHashMap<>();
        for (String g : SettingRepository.GRADES) {
            if (!keys.contains(SettingRepository.gradeGraceKey(g))) continue;
            String v = request.gradeGrace() == null || request.gradeGrace().get(g) == null ? ""
                    : request.gradeGrace().get(g).trim();
            if (!v.isEmpty() && !DAYS.matcher(v).matches()) {
                throw new InvalidSettingException("Enter grace days for grade " + g + " of 0 or more whole days, or leave them blank for none.");
            }
            gradeGrace.put(g, v.isEmpty() ? "" : String.valueOf(Integer.parseInt(v)));
        }
        java.util.Map<String, String> gradeProof = new java.util.LinkedHashMap<>();
        for (String g : SettingRepository.GRADES) {
            if (!keys.contains(SettingRepository.gradeProofKey(g))) continue;
            String v = request.gradeProof() == null || request.gradeProof().get(g) == null ? ""
                    : request.gradeProof().get(g).trim();
            if (!v.isEmpty() && !MONEY.matcher(v).matches()) {
                throw new InvalidSettingException("Enter a proof threshold for grade " + g
                        + " of 0.00 or more, with at most two decimals, or leave it blank for none.");
            }
            gradeProof.put(g, v.isEmpty() ? "" : new BigDecimal(v).setScale(2, RoundingMode.UNNECESSARY).toPlainString());
        }
        java.util.Map<String, String> gradeClerkLimit = new java.util.LinkedHashMap<>();
        for (String g : SettingRepository.GRADES) {
            if (!keys.contains(SettingRepository.gradeClerkLimitKey(g))) continue;
            String v = request.gradeClerkLimit() == null || request.gradeClerkLimit().get(g) == null ? ""
                    : request.gradeClerkLimit().get(g).trim();
            if (!v.isEmpty() && !MONEY.matcher(v).matches()) {
                throw new InvalidSettingException("Enter a clerk limit for grade " + g
                        + " of 0.00 or more, with at most two decimals, or leave it blank for none.");
            }
            gradeClerkLimit.put(g, v.isEmpty() ? "" : new BigDecimal(v).setScale(2, RoundingMode.UNNECESSARY).toPlainString());
        }
        java.util.Map<String, String> perms = new java.util.LinkedHashMap<>();
        for (String action : SettingRepository.PERM_ACTIONS) {
            String key = SettingRepository.permKey(action);
            if (!keys.contains(key)) continue;
            String v = request.perms() == null || request.perms().get(key) == null ? "" : request.perms().get(key).trim();
            java.util.List<String> roles = new java.util.ArrayList<>();
            if (!v.isEmpty()) {
                for (String part : v.split(",", -1)) {
                    String role = part.trim().toLowerCase();
                    if (!SettingRepository.CLERK.equals(role) && !SettingRepository.STEWARD.equals(role)) {
                        throw new InvalidSettingException("Enter the roles that may " + action
                                + " as a comma separated list of clerk and steward, or leave it blank for the standing rule.");
                    }
                    if (!roles.contains(role)) roles.add(role);
                }
            }
            perms.put(key, String.join(",", roles));
        }
        String lateValue = late.isEmpty() ? SettingRepository.DEFAULT_LATE_PCT
                : new BigDecimal(late).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        String limitValue = limit.isEmpty() ? null
                : new BigDecimal(limit).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        String floorValue = floor.isEmpty() ? SettingRepository.DEFAULT_FLOOR
                : new BigDecimal(floor).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        settings.set(new ValidSettings(by, id, setLimit, setLimit ? limitValue : null, setFloor,
                setFloor ? floorValue : null, setTerms,
                setTerms ? (terms.isEmpty() ? SettingRepository.DEFAULT_TERMS : String.valueOf(Integer.parseInt(terms))) : null,
                setLate, setLate ? lateValue : null, setPolicy, setPolicy ? policy : null,
                setNumbering, setNumbering ? numbering : null, gradeTerms, setCap,
                setCap && !cap.isEmpty() ? new BigDecimal(cap).setScale(2, RoundingMode.UNNECESSARY).toPlainString() : null,
                froms, setProof,
                setProof && !proof.isEmpty() ? new BigDecimal(proof).setScale(2, RoundingMode.UNNECESSARY).toPlainString() : null,
                perms, setGrace, setGrace ? (grace.isEmpty() ? "" : String.valueOf(Integer.parseInt(grace))) : null,
                setNote, setNote && !note.isEmpty() ? new BigDecimal(note).setScale(2, RoundingMode.UNNECESSARY).toPlainString() : null,
                setEntry, setEntry ? entry : null, gradeGrace, gradeProof, gradeClerkLimit,
                setPot, setPot ? (pot.isEmpty() ? "" : new BigDecimal(pot).setScale(2, RoundingMode.UNNECESSARY).toPlainString()) : null,
                setParent, setParent ? parent : null,
                setFiscal, setFiscal ? (fiscal.isEmpty() ? String.valueOf(SettingRepository.DEFAULT_FISCAL_START_MONTH)
                        : String.valueOf(Integer.parseInt(fiscal))) : null,
                setAlert, setAlert ? (alert.isEmpty() ? "" : new BigDecimal(alert).setScale(2, RoundingMode.UNNECESSARY).toPlainString()) : null,
                setRounding, setRounding ? rounding : null,
                setReview, setReview && !review.isEmpty() ? new BigDecimal(review).setScale(2, RoundingMode.UNNECESSARY).toPlainString() : null,
                setEscalate, setEscalate ? (escalate.isEmpty() ? "" : String.valueOf(Integer.parseInt(escalate))) : null,
                setReviewSla, setReviewSla ? (reviewSla.isEmpty() ? "" : String.valueOf(Integer.parseInt(reviewSla))) : null,
                setKinds, setKinds ? String.join(",", kinds) : null,
                setDefaultGrade, setDefaultGrade ? defaultGrade : null,
                setScoreMid, setScoreMid ? (scoreMid.isEmpty() ? "" : String.valueOf(Integer.parseInt(scoreMid))) : null,
                setScoreHigh, setScoreHigh ? (scoreHigh.isEmpty() ? "" : String.valueOf(Integer.parseInt(scoreHigh))) : null,
                setScoreLog, setScoreLog ? scoreLog : null,
                setMaxOpen, setMaxOpen ? (maxOpen.isEmpty() ? "" : String.valueOf(Integer.parseInt(maxOpen))) : null,
                setPendingSla, setPendingSla ? (pendingSla.isEmpty() ? "" : String.valueOf(Integer.parseInt(pendingSla))) : null));
    }

    private static boolean isDate(String value) {
        if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        try {
            java.time.LocalDate.parse(value);
            return true;
        } catch (java.time.format.DateTimeParseException e) {
            return false;
        }
    }
}
