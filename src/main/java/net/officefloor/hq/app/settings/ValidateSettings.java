package net.officefloor.hq.app.settings;

import org.springframework.web.bind.annotation.PathVariable;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSettings {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    private static final Pattern PERCENT = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    private static final Pattern TERMS = Pattern.compile("\\d{1,4}");

    private static final java.util.Set<String> GRADES = java.util.Set.of("A", "B", "C");

    /** The keys of the dated settings, which take a from-date. */
    private static final java.util.Set<String> DATED = java.util.Set.of("floor", "late-pct", "terms", "terms-A",
            "terms-B", "terms-C", "grace-A", "grace-B", "grace-C", "clerk-limit", "cap", "proof-threshold", "note-threshold",
            "proof-threshold-A", "proof-threshold-B", "proof-threshold-C", "rounding", "review-threshold",
            "clerk-limit-A", "clerk-limit-B", "clerk-limit-C");

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody @Valid SettingsRequest request, Out<ValidSettings> body)
            throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        boolean limitChanged = request.clerkLimit() != null;
        BigDecimal limit = null;
        if (limitChanged) {
            String text = request.clerkLimit().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The clerk limit must be 0.00 or more with up to two decimals, or blank for no limit.");
                }
                limit = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal floor = null;
        if (request.floor() != null) {
            String text = request.floor().trim();
            if (!AMOUNT.matcher(text).matches()) {
                throw new InvalidSettingException("The floor must be 0.00 or more with up to two decimals.");
            }
            floor = new BigDecimal(text).setScale(2);
        }
        Integer terms = null;
        if (request.terms() != null) {
            String text = request.terms().trim();
            if (!TERMS.matcher(text).matches()) {
                throw new InvalidSettingException("The terms must be a whole number of days from 0 to 9999.");
            }
            terms = Integer.valueOf(text);
        }
        BigDecimal latePct = null;
        if (request.latePct() != null) {
            String text = request.latePct().trim();
            if (!PERCENT.matcher(text).matches() || new BigDecimal(text).compareTo(new BigDecimal("100")) > 0) {
                throw new InvalidSettingException("The late percent must be from 0.00 to 100.00 with up to two decimals.");
            }
            latePct = new BigDecimal(text).setScale(2);
        }
        boolean policyChanged = request.policyDate() != null;
        java.time.LocalDate policy = null;
        if (policyChanged) {
            String text = request.policyDate().trim();
            if (!text.isEmpty()) {
                try {
                    policy = text.matches("\\d{4}-\\d{2}-\\d{2}") ? java.time.LocalDate.parse(text) : null;
                } catch (java.time.format.DateTimeParseException e) {
                    policy = null;
                }
                if (policy == null) {
                    throw new InvalidSettingException("The policy date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
                }
            }
        }
        boolean numberingChanged = request.periodNumberingFrom() != null;
        java.time.LocalDate numberingFrom = null;
        if (numberingChanged) {
            String text = request.periodNumberingFrom().trim();
            if (!text.isEmpty()) {
                numberingFrom = date(text);
                if (numberingFrom == null) {
                    throw new InvalidSettingException("Period numbering from must be a date (yyyy-mm-dd), or blank for off.");
                }
            }
        }
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeTerms = new java.util.TreeMap<>();
        if (request.gradeTerms() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeTerms().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!GRADES.contains(grade)) {
                    throw new InvalidSettingException("Terms can be set only for grade A, B or C.");
                }
                if (e.getValue() == null) {
                    continue;
                }
                String text = e.getValue().trim();
                if (text.isEmpty()) {
                    gradeTerms.put(grade, java.util.Optional.empty());
                } else if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The terms of grade " + grade
                            + " must be a whole number of days from 0 to 9999, or blank for the sheet's terms.");
                } else {
                    gradeTerms.put(grade, java.util.Optional.of(Integer.valueOf(text)));
                }
            }
        }
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeGrace = new java.util.TreeMap<>();
        if (request.gradeGrace() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeGrace().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!GRADES.contains(grade)) {
                    throw new InvalidSettingException("Grace days can be set only for grade A, B or C.");
                }
                if (e.getValue() == null) {
                    continue;
                }
                String text = e.getValue().trim();
                if (text.isEmpty()) {
                    gradeGrace.put(grade, java.util.Optional.empty());
                } else if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The grace days of grade " + grade
                            + " must be a whole number of days from 0 to 9999, or blank for none.");
                } else {
                    gradeGrace.put(grade, java.util.Optional.of(Integer.valueOf(text)));
                }
            }
        }
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeProofThreshold = new java.util.TreeMap<>();
        if (request.gradeProofThreshold() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeProofThreshold().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!GRADES.contains(grade)) {
                    throw new InvalidSettingException("A proof threshold can be set only for grade A, B or C.");
                }
                if (e.getValue() == null) {
                    continue;
                }
                String text = e.getValue().trim();
                if (text.isEmpty()) {
                    gradeProofThreshold.put(grade, java.util.Optional.empty());
                } else if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException("The proof threshold of grade " + grade
                            + " must be 0.00 or more with up to two decimals, or blank for none.");
                } else {
                    gradeProofThreshold.put(grade, java.util.Optional.of(new BigDecimal(text).setScale(2)));
                }
            }
        }
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeClerkLimit = new java.util.TreeMap<>();
        if (request.gradeClerkLimit() != null) {
            for (java.util.Map.Entry<String, String> e : request.gradeClerkLimit().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim();
                if (!GRADES.contains(grade)) {
                    throw new InvalidSettingException("A clerk limit can be set only for grade A, B or C.");
                }
                if (e.getValue() == null) {
                    continue;
                }
                String text = e.getValue().trim();
                if (text.isEmpty()) {
                    gradeClerkLimit.put(grade, java.util.Optional.empty());
                } else if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException("The clerk limit of grade " + grade
                            + " must be 0.00 or more with up to two decimals, or blank for none.");
                } else {
                    gradeClerkLimit.put(grade, java.util.Optional.of(new BigDecimal(text).setScale(2)));
                }
            }
        }
        boolean capChanged = request.cap() != null;
        BigDecimal cap = null;
        if (capChanged) {
            String text = request.cap().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The cap must be 0.00 or more with up to two decimals, or blank for no cap.");
                }
                cap = new BigDecimal(text).setScale(2);
            }
        }
        boolean thresholdChanged = request.proofThreshold() != null;
        BigDecimal threshold = null;
        if (thresholdChanged) {
            String text = request.proofThreshold().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The proof threshold must be 0.00 or more with up to two decimals, or blank for none.");
                }
                threshold = new BigDecimal(text).setScale(2);
            }
        }
        boolean noteThresholdChanged = request.noteThreshold() != null;
        BigDecimal noteThreshold = null;
        if (noteThresholdChanged) {
            String text = request.noteThreshold().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The note threshold must be 0.00 or more with up to two decimals, or blank for none.");
                }
                noteThreshold = new BigDecimal(text).setScale(2);
            }
        }
        boolean reviewThresholdChanged = request.reviewThreshold() != null;
        BigDecimal reviewThreshold = null;
        if (reviewThresholdChanged) {
            String text = request.reviewThreshold().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The review threshold must be 0.00 or more with up to two decimals, or blank for none.");
                }
                reviewThreshold = new BigDecimal(text).setScale(2);
            }
        }
        java.util.Map<String, java.time.LocalDate> from = new java.util.HashMap<>();
        if (request.from() != null) {
            for (java.util.Map.Entry<String, String> e : request.from().entrySet()) {
                String key = e.getKey() == null ? "" : e.getKey().trim();
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (text.isEmpty()) {
                    continue;
                }
                if (!DATED.contains(key)) {
                    throw new InvalidSettingException("Only a setting that carries a figure takes a from-date.");
                }
                java.time.LocalDate d = date(text);
                if (d == null) {
                    throw new InvalidSettingException("The from-date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
                }
                from.put(key, d);
            }
        }
        java.util.SortedMap<String, String> permissions = new java.util.TreeMap<>(
                java.util.Comparator.comparingInt(SettingsRepository.ACTIONS::indexOf));
        if (request.permissions() != null) {
            for (java.util.Map.Entry<String, String> e : request.permissions().entrySet()) {
                String action = e.getKey() == null ? "" : e.getKey().trim();
                if (!SettingsRepository.ACTIONS.contains(action)) {
                    throw new InvalidSettingException(
                            "Permissions can be set only for open, settle, void, reassign, close, reopen and today.");
                }
                if (e.getValue() == null) {
                    continue;
                }
                String text = e.getValue().trim();
                java.util.List<String> roles = new java.util.ArrayList<>();
                if (!text.isEmpty()) {
                    for (String part : text.split(",", -1)) {
                        String role = part.trim();
                        if (!SettingsRepository.CLERK.equals(role) && !SettingsRepository.STEWARD.equals(role)) {
                            throw new InvalidSettingException("The roles that may " + action
                                    + " must be clerk or steward, comma separated, or blank for the standing rule.");
                        }
                        if (!roles.contains(role)) {
                            roles.add(role);
                        }
                    }
                }
                permissions.put(action, String.join(",", roles));
            }
        }
        boolean graceChanged = request.graceDays() != null;
        Integer grace = null;
        if (graceChanged) {
            String text = request.graceDays().trim();
            if (!text.isEmpty()) {
                if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The grace days must be a whole number of days from 0 to 9999, or blank for off.");
                }
                grace = Integer.valueOf(text);
            }
        }
        boolean escalateChanged = request.escalateAfter() != null;
        Integer escalate = null;
        if (escalateChanged) {
            String text = request.escalateAfter().trim();
            if (!text.isEmpty()) {
                if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The escalation gap must be a whole number of days from 0 to 9999, or blank for off.");
                }
                escalate = Integer.valueOf(text);
            }
        }
        boolean slaChanged = request.reviewSla() != null;
        Integer sla = null;
        if (slaChanged) {
            String text = request.reviewSla().trim();
            if (!text.isEmpty()) {
                if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The review SLA must be a whole number of days from 0 to 9999, or blank for none.");
                }
                sla = Integer.valueOf(text);
            }
        }
        boolean maxOpenChanged = request.maxOpen() != null;
        Integer maxOpen = null;
        if (maxOpenChanged) {
            String text = request.maxOpen().trim();
            if (!text.isEmpty()) {
                if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The maximum of open claims must be a whole number from 0 to 9999, or blank for none.");
                }
                maxOpen = Integer.valueOf(text);
            }
        }
        boolean pendingSlaChanged = request.pendingSla() != null;
        Integer pendingSla = null;
        if (pendingSlaChanged) {
            String text = request.pendingSla().trim();
            if (!text.isEmpty()) {
                if (!TERMS.matcher(text).matches()) {
                    throw new InvalidSettingException("The pending SLA must be a whole number of days from 0 to 9999, or blank for none.");
                }
                pendingSla = Integer.valueOf(text);
            }
        }
        boolean scoreLogChanged = request.scoreLog() != null;
        boolean scoreLog = false;
        if (scoreLogChanged) {
            String text = request.scoreLog().trim();
            if (!text.isEmpty() && !"on".equals(text)) {
                throw new InvalidSettingException("The score log must be on, or blank for off.");
            }
            scoreLog = !text.isEmpty();
        }
        boolean scoreMidChanged = request.scoreMid() != null;
        Integer scoreMid = scoreMidChanged ? score(request.scoreMid(), "mid") : null;
        boolean scoreHighChanged = request.scoreHigh() != null;
        Integer scoreHigh = scoreHighChanged ? score(request.scoreHigh(), "high") : null;
        boolean proofKindsChanged = request.proofKinds() != null;
        String proofKinds = null;
        if (proofKindsChanged) {
            java.util.LinkedHashSet<String> kinds = new java.util.LinkedHashSet<>();
            for (String part : request.proofKinds().split(",", -1)) {
                String kind = part.trim();
                if (kind.isEmpty()) {
                    continue;
                }
                if (!SettingsRepository.PROOF_KIND_VALUES.contains(kind)) {
                    throw new InvalidSettingException("Each proof kind must be receipt or photo, comma separated, or blank for none.");
                }
                kinds.add(kind);
            }
            proofKinds = kinds.isEmpty() ? null : String.join(",", kinds);
        }
        boolean defaultGradeChanged = request.defaultGrade() != null;
        String defaultGrade = null;
        if (defaultGradeChanged) {
            String text = request.defaultGrade().trim();
            if (!text.isEmpty()) {
                if (!grades.isGrade(sheetId, text)) {
                    throw new InvalidSettingException("The default grade must be one of the sheet's grades, or blank for A.");
                }
                defaultGrade = text;
            }
        }
        boolean entryChanged = request.entryDate() != null;
        java.time.LocalDate entryDate = null;
        if (entryChanged) {
            String text = request.entryDate().trim();
            if (!text.isEmpty()) {
                entryDate = date(text);
                if (entryDate == null) {
                    throw new InvalidSettingException("The entry date must be a date (yyyy-mm-dd), or blank for off.");
                }
            }
        }
        boolean potChanged = request.pot() != null;
        BigDecimal pot = null;
        if (potChanged) {
            String text = request.pot().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The pot must be 0.00 or more with up to two decimals, or blank for none.");
                }
                pot = new BigDecimal(text).setScale(2);
            }
        }
        boolean alertChanged = request.alertThreshold() != null;
        BigDecimal alertThreshold = null;
        if (alertChanged) {
            String text = request.alertThreshold().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The alert threshold must be 0.00 or more with up to two decimals, or blank for off.");
                }
                alertThreshold = new BigDecimal(text).setScale(2);
            }
        }
        boolean parentChanged = request.parent() != null;
        String parent = null;
        if (parentChanged) {
            String text = request.parent().trim();
            if (!text.isEmpty()) {
                String self = sheetId.trim();
                if (text.equals(self)) {
                    throw new InvalidSettingException("A sheet cannot be its own parent.");
                }
                if (!viewerSettings.sheetExists(text)) {
                    throw new InvalidSettingException("The parent must be a sheet that has been loaded.");
                }
                if (viewerSettings.isSelfOrAncestor(self, text)) {
                    throw new InvalidSettingException("The parent cannot be a sheet that has this sheet as an ancestor.");
                }
                parent = text;
            }
        }
        Integer fiscalStartMonth = null;
        if (request.fiscalStartMonth() != null) {
            String text = request.fiscalStartMonth().trim();
            int month = text.matches("\\d{1,2}") ? Integer.parseInt(text) : 0;
            if (month < 1 || month > 12) {
                throw new InvalidSettingException("The fiscal start month must be a whole month from 1 to 12.");
            }
            fiscalStartMonth = month;
        }
        boolean roundingChanged = request.rounding() != null;
        String rounding = null;
        if (roundingChanged) {
            String text = request.rounding().trim();
            if (!text.isEmpty()) {
                if (net.officefloor.hq.app.statement.Dues.mode(text) == null) {
                    throw new InvalidSettingException("The rounding mode must be half-up or half-even, or blank for none.");
                }
                rounding = text;
            }
        }
        body.set(new ValidSettings(request.user().trim(), limitChanged, limit, floor, terms, latePct, policyChanged,
                policy, numberingChanged, numberingFrom, gradeTerms, capChanged, cap, thresholdChanged, threshold, noteThresholdChanged, noteThreshold, from,
                permissions, graceChanged, grace, entryChanged, entryDate, gradeGrace, gradeProofThreshold,
                potChanged, pot, alertChanged, alertThreshold, parentChanged, parent, fiscalStartMonth,
                roundingChanged, rounding, reviewThresholdChanged, reviewThreshold, escalateChanged, escalate,
                slaChanged, sla, proofKindsChanged, proofKinds, defaultGradeChanged, defaultGrade, gradeClerkLimit,
                scoreMidChanged, scoreMid, scoreHighChanged, scoreHigh, scoreLogChanged, scoreLog,
                maxOpenChanged, maxOpen, pendingSlaChanged, pendingSla));
    }

    /** A score threshold typed as a whole number; null when blank (unset). */
    private static Integer score(String typed, String which) throws InvalidSettingException {
        String text = typed.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (!text.matches("-?\\d{1,6}")) {
            throw new InvalidSettingException("The " + which + " score threshold must be a whole number, or blank for unset.");
        }
        return Integer.valueOf(text);
    }

    /** A date typed as yyyy-mm-dd; null when it is not one. */
    private static java.time.LocalDate date(String text) {
        try {
            return text.matches("\\d{4}-\\d{2}-\\d{2}") ? java.time.LocalDate.parse(text) : null;
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }
}
