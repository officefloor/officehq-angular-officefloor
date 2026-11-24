package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the settings and check them before anything is loaded or written. */
public class ValidateSettings {

    private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private static final Pattern DAYS = Pattern.compile("\\d{1,5}");

    private static final Pattern PCT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");

    private static final Pattern MONEY = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void validate(@RequestBody SettingsRequest request, Out<SettingsInput> body) throws InvalidSettingException {
        String rawLimit = request == null ? null : request.clerkLimit();
        String rawFloor = request == null ? null : request.floor();
        String rawTerms = request == null ? null : request.terms();
        String rawLate = request == null ? null : request.latePct();
        String rawPolicy = request == null ? null : request.policyDate();
        String rawNumbering = request == null ? null : request.periodNumberingFrom();
        String rawCap = request == null ? null : request.cap();
        String rawProof = request == null ? null : request.proofThreshold();
        String rawGrace = request == null ? null : request.graceDays();
        String rawNote = request == null ? null : request.noteThreshold();
        String rawEntry = request == null ? null : request.entryDate();
        String rawPot = request == null ? null : request.pot();
        String rawParent = request == null ? null : request.parent();
        String rawFiscal = request == null ? null : request.fiscalStartMonth();
        String rawAlert = request == null ? null : request.alertThreshold();
        String rawRounding = request == null ? null : request.rounding();
        String rawReview = request == null ? null : request.reviewThreshold();
        String rawEscalate = request == null ? null : request.escalateAfter();
        String rawSla = request == null ? null : request.reviewSla();
        String rawKinds = request == null ? null : request.proofKinds();
        String rawDefaultGrade = request == null ? null : request.defaultGrade();
        String rawScoreMid = request == null ? null : request.scoreMid();
        String rawScoreHigh = request == null ? null : request.scoreHigh();
        String rawScoreLog = request == null ? null : request.scoreLog();
        String rawMaxOpen = request == null ? null : request.maxOpen();
        String rawPendingSla = request == null ? null : request.pendingSla();
        java.util.Map<String, String> rawGradeTerms = new java.util.TreeMap<>();
        if (request != null) {
            if (request.termsA() != null) rawGradeTerms.put("A", request.termsA());
            if (request.termsB() != null) rawGradeTerms.put("B", request.termsB());
            if (request.termsC() != null) rawGradeTerms.put("C", request.termsC());
        }
        java.util.Map<String, String> rawGradeGrace = new java.util.TreeMap<>();
        if (request != null) {
            if (request.graceA() != null) rawGradeGrace.put("A", request.graceA());
            if (request.graceB() != null) rawGradeGrace.put("B", request.graceB());
            if (request.graceC() != null) rawGradeGrace.put("C", request.graceC());
        }
        java.util.Map<String, String> rawGradeProof = new java.util.TreeMap<>();
        if (request != null) {
            if (request.proofThresholdA() != null) rawGradeProof.put("A", request.proofThresholdA());
            if (request.proofThresholdB() != null) rawGradeProof.put("B", request.proofThresholdB());
            if (request.proofThresholdC() != null) rawGradeProof.put("C", request.proofThresholdC());
        }
        java.util.Map<String, String> rawGradeLimit = new java.util.TreeMap<>();
        if (request != null) {
            if (request.clerkLimitA() != null) rawGradeLimit.put("A", request.clerkLimitA());
            if (request.clerkLimitB() != null) rawGradeLimit.put("B", request.clerkLimitB());
            if (request.clerkLimitC() != null) rawGradeLimit.put("C", request.clerkLimitC());
        }
        java.util.Map<String, String> rawPerms = request == null ? java.util.Map.of() : request.perms();
        boolean limitGiven = rawLimit != null
                || (rawFloor == null && rawTerms == null && rawLate == null && rawPolicy == null && rawNumbering == null
                        && rawGradeTerms.isEmpty() && rawCap == null && rawProof == null && rawPerms.isEmpty()
                        && rawGrace == null && rawNote == null && rawEntry == null && rawGradeGrace.isEmpty()
                        && rawGradeProof.isEmpty() && rawPot == null && rawParent == null && rawFiscal == null
                        && rawAlert == null && rawRounding == null && rawReview == null && rawEscalate == null
                        && rawSla == null && rawKinds == null && rawDefaultGrade == null
                        && rawScoreMid == null && rawScoreHigh == null && rawScoreLog == null && rawMaxOpen == null && rawPendingSla == null
                        && rawGradeLimit.isEmpty());
        BigDecimal limit = null;
        if (limitGiven) {
            String text = rawLimit == null ? "" : rawLimit.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The clerk limit must be a number of 0.00 or more, with up to two decimals, or blank.");
                }
                limit = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal floor = null;
        if (rawFloor != null) {
            String text = rawFloor.trim();
            if (text.isEmpty()) {
                floor = Sheet.DEFAULT_FLOOR;
            } else if (MONEY.matcher(text).matches()) {
                floor = new BigDecimal(text).setScale(2);
            } else {
                throw new InvalidSettingException(
                        "The floor must be a number of 0.00 or more, with up to two decimals (blank: 1.00).");
            }
        }
        Integer terms = null;
        if (rawTerms != null) {
            String text = rawTerms.trim();
            if (text.isEmpty()) {
                terms = Sheet.DEFAULT_TERMS;
            } else if (DAYS.matcher(text).matches()) {
                terms = Integer.valueOf(text);
            } else {
                throw new InvalidSettingException(
                        "The terms must be a whole number of days, 0 or more (blank: 14).");
            }
        }
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeTerms = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, String> e : rawGradeTerms.entrySet()) {
            String text = e.getValue().trim();
            if (text.isEmpty()) {
                gradeTerms.put(e.getKey(), java.util.Optional.empty());
            } else if (DAYS.matcher(text).matches()) {
                gradeTerms.put(e.getKey(), java.util.Optional.of(Integer.valueOf(text)));
            } else {
                throw new InvalidSettingException("The terms for grade " + e.getKey()
                        + " must be a whole number of days, 0 or more (blank: the sheet's terms).");
            }
        }
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeGrace = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, String> e : rawGradeGrace.entrySet()) {
            String text = e.getValue().trim();
            if (text.isEmpty()) {
                gradeGrace.put(e.getKey(), java.util.Optional.empty());
            } else if (DAYS.matcher(text).matches()) {
                gradeGrace.put(e.getKey(), java.util.Optional.of(Integer.valueOf(text)));
            } else {
                throw new InvalidSettingException("The grace days for grade " + e.getKey()
                        + " must be a whole number of days, 0 or more, or blank for none.");
            }
        }
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeProof = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, String> e : rawGradeProof.entrySet()) {
            String text = e.getValue().trim();
            if (text.isEmpty()) {
                gradeProof.put(e.getKey(), java.util.Optional.empty());
            } else if (MONEY.matcher(text).matches()) {
                gradeProof.put(e.getKey(), java.util.Optional.of(new BigDecimal(text).setScale(2)));
            } else {
                throw new InvalidSettingException("The proof threshold for grade " + e.getKey()
                        + " must be a number of 0.00 or more, with up to two decimals, or blank for none.");
            }
        }
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeLimit = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, String> e : rawGradeLimit.entrySet()) {
            String text = e.getValue().trim();
            if (text.isEmpty()) {
                gradeLimit.put(e.getKey(), java.util.Optional.empty());
            } else if (MONEY.matcher(text).matches()) {
                gradeLimit.put(e.getKey(), java.util.Optional.of(new BigDecimal(text).setScale(2)));
            } else {
                throw new InvalidSettingException("The clerk limit for grade " + e.getKey()
                        + " must be a number of 0.00 or more, with up to two decimals, or blank for none.");
            }
        }
        BigDecimal latePct = null;
        if (rawLate != null) {
            String text = rawLate.trim();
            if (text.isEmpty()) {
                latePct = Sheet.DEFAULT_LATE_PCT;
            } else if (PCT.matcher(text).matches()) {
                latePct = new BigDecimal(text).setScale(2);
            } else {
                throw new InvalidSettingException(
                        "The late percent must be a number of 0.00 or more, with up to two decimals (blank: 0.00).");
            }
        }
        java.time.LocalDate policyDate = null;
        if (rawPolicy != null && !rawPolicy.trim().isEmpty()) {
            String text = rawPolicy.trim();
            try {
                if (!DATE.matcher(text).matches()) {
                    throw new java.time.format.DateTimeParseException(text, text, 0);
                }
                policyDate = java.time.LocalDate.parse(text);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSettingException("The policy date must be a date (yyyy-MM-dd), or blank for the sheet's today.");
            }
        }
        java.time.LocalDate numberingFrom = null;
        if (rawNumbering != null && !rawNumbering.trim().isEmpty()) {
            String text = rawNumbering.trim();
            try {
                if (!DATE.matcher(text).matches()) {
                    throw new java.time.format.DateTimeParseException(text, text, 0);
                }
                numberingFrom = java.time.LocalDate.parse(text);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSettingException("Period numbering from must be a date (yyyy-MM-dd), or blank for off.");
            }
        }
        java.time.LocalDate entryDate = null;
        if (rawEntry != null && !rawEntry.trim().isEmpty()) {
            String text = rawEntry.trim();
            try {
                if (!DATE.matcher(text).matches()) {
                    throw new java.time.format.DateTimeParseException(text, text, 0);
                }
                entryDate = java.time.LocalDate.parse(text);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSettingException("The entry date must be a date (yyyy-MM-dd), or blank for off.");
            }
        }
        BigDecimal cap = null;
        if (rawCap != null) {
            String text = rawCap.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The cap must be a number of 0.00 or more, with up to two decimals, or blank.");
                }
                cap = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal proofThreshold = null;
        if (rawProof != null) {
            String text = rawProof.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The proof threshold must be a number of 0.00 or more, with up to two decimals, or blank.");
                }
                proofThreshold = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal noteThreshold = null;
        if (rawNote != null) {
            String text = rawNote.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The note threshold must be a number of 0.00 or more, with up to two decimals, or blank.");
                }
                noteThreshold = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal pot = null;
        if (rawPot != null) {
            String text = rawPot.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The pot must be a number of 0.00 or more, with up to two decimals, or blank for none.");
                }
                pot = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal alertThreshold = null;
        if (rawAlert != null) {
            String text = rawAlert.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The alert threshold must be a number of 0.00 or more, with up to two decimals, or blank for off.");
                }
                alertThreshold = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal reviewThreshold = null;
        if (rawReview != null) {
            String text = rawReview.trim();
            if (!text.isEmpty()) {
                if (!MONEY.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The review threshold must be a number of 0.00 or more, with up to two decimals, or blank for none.");
                }
                reviewThreshold = new BigDecimal(text).setScale(2);
            }
        }
        String rounding = null;
        if (rawRounding != null) {
            String text = rawRounding.trim();
            if (!text.isEmpty()) {
                if (!Sheet.HALF_UP.equals(text) && !Sheet.HALF_EVEN.equals(text)) {
                    throw new InvalidSettingException(
                            "The rounding mode must be half-up or half-even, or blank for none.");
                }
                rounding = text;
            }
        }
        Integer fiscalStartMonth = null;
        if (rawFiscal != null) {
            String text = rawFiscal.trim();
            if (!text.matches("[0-9]{1,2}") || Integer.parseInt(text) < 1 || Integer.parseInt(text) > 12) {
                throw new InvalidSettingException("The fiscal year start month must be a whole month, 1 to 12.");
            }
            fiscalStartMonth = Integer.valueOf(text);
        }
        Integer graceDays = null;
        if (rawGrace != null) {
            String text = rawGrace.trim();
            if (!text.isEmpty()) {
                if (!DAYS.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The grace days must be a whole number of days, 0 or more, or blank for off.");
                }
                graceDays = Integer.valueOf(text);
            }
        }
        Integer escalateAfter = null;
        if (rawEscalate != null) {
            String text = rawEscalate.trim();
            if (!text.isEmpty()) {
                if (!DAYS.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The escalation gap must be a whole number of days, 0 or more, or blank for off.");
                }
                escalateAfter = Integer.valueOf(text);
            }
        }
        Integer reviewSla = null;
        if (rawSla != null) {
            String text = rawSla.trim();
            if (!text.isEmpty()) {
                if (!DAYS.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The review SLA must be a whole number of days, 0 or more, or blank for none.");
                }
                reviewSla = Integer.valueOf(text);
            }
        }
        Integer pendingSla = null;
        if (rawPendingSla != null) {
            String text = rawPendingSla.trim();
            if (!text.isEmpty()) {
                if (!DAYS.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The pending SLA must be a whole number of days, 0 or more, or blank for none.");
                }
                pendingSla = Integer.valueOf(text);
            }
        }
        Integer maxOpen = null;
        if (rawMaxOpen != null) {
            String text = rawMaxOpen.trim();
            if (!text.isEmpty()) {
                if (!DAYS.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The maximum of open claims must be a whole number, 0 or more, or blank for none.");
                }
                maxOpen = Integer.valueOf(text);
            }
        }
        Integer scoreMid = scoreThreshold(rawScoreMid, "mid");
        Integer scoreHigh = scoreThreshold(rawScoreHigh, "high");
        boolean scoreLog = false;
        if (rawScoreLog != null && !rawScoreLog.trim().isEmpty()) {
            if (!"on".equals(rawScoreLog.trim().toLowerCase(java.util.Locale.ROOT))) {
                throw new InvalidSettingException("The score log must be on, or blank for off.");
            }
            scoreLog = true;
        }
        String proofKinds = null;
        if (rawKinds != null && !rawKinds.trim().isEmpty()) {
            java.util.List<String> kinds = new java.util.ArrayList<>();
            for (String part : rawKinds.split(",", -1)) {
                String kind = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (!net.officefloor.hq.app.claim.ProofKind.isKind(kind)) {
                    throw new InvalidSettingException(
                            "The proof kinds must be receipt or photo, comma separated, or blank for none.");
                }
                if (!kinds.contains(kind)) {
                    kinds.add(kind);
                }
            }
            proofKinds = String.join(",", kinds);
        }
        String defaultGrade = null;
        if (rawDefaultGrade != null && !rawDefaultGrade.trim().isEmpty()) {
            defaultGrade = rawDefaultGrade.trim();
            if (!Sheet.isGradeCode(defaultGrade)) {
                throw new InvalidSettingException("The default grade must be one of the sheet's grades, or blank for A.");
            }
        }
        java.util.Map<String, String> perms = new java.util.LinkedHashMap<>();
        for (String action : Sheet.PERM_ACTIONS) {
            String raw = rawPerms.get(action);
            if (raw == null) {
                continue;
            }
            java.util.List<String> roles = new java.util.ArrayList<>();
            if (!raw.trim().isEmpty()) {
                for (String part : raw.split(",", -1)) {
                    String role = part.trim().toLowerCase(java.util.Locale.ROOT);
                    if (!SheetRole.CLERK.equals(role) && !SheetRole.STEWARD.equals(role)) {
                        throw new InvalidSettingException("The roles that may " + action
                                + " must be clerk or steward, comma separated, or blank for the standing rule.");
                    }
                    if (!roles.contains(role)) {
                        roles.add(role);
                    }
                }
            }
            perms.put(action, String.join(",", roles));
        }
        java.util.Map<String, java.time.LocalDate> from = new java.util.HashMap<>();
        if (request != null) {
            if (limitGiven) fromDate(from, Sheet.CLERK_LIMIT, request.clerkLimitFrom());
            if (floor != null) fromDate(from, Sheet.FLOOR, request.floorFrom());
            if (terms != null) fromDate(from, Sheet.TERMS, request.termsFrom());
            if (latePct != null) fromDate(from, Sheet.LATE_PCT, request.latePctFrom());
            if (gradeTerms.containsKey("A")) fromDate(from, Sheet.gradeTermsKey("A"), request.termsAFrom());
            if (gradeTerms.containsKey("B")) fromDate(from, Sheet.gradeTermsKey("B"), request.termsBFrom());
            if (gradeTerms.containsKey("C")) fromDate(from, Sheet.gradeTermsKey("C"), request.termsCFrom());
            if (rawCap != null) fromDate(from, Sheet.CAP, request.capFrom());
            if (rawProof != null) fromDate(from, Sheet.PROOF_THRESHOLD, request.proofThresholdFrom());
            if (rawNote != null) fromDate(from, Sheet.NOTE_THRESHOLD, request.noteThresholdFrom());
            if (gradeGrace.containsKey("A")) fromDate(from, Sheet.gradeGraceKey("A"), request.graceAFrom());
            if (gradeGrace.containsKey("B")) fromDate(from, Sheet.gradeGraceKey("B"), request.graceBFrom());
            if (gradeGrace.containsKey("C")) fromDate(from, Sheet.gradeGraceKey("C"), request.graceCFrom());
            if (gradeProof.containsKey("A")) fromDate(from, Sheet.gradeProofKey("A"), request.proofThresholdAFrom());
            if (gradeProof.containsKey("B")) fromDate(from, Sheet.gradeProofKey("B"), request.proofThresholdBFrom());
            if (gradeProof.containsKey("C")) fromDate(from, Sheet.gradeProofKey("C"), request.proofThresholdCFrom());
            if (gradeLimit.containsKey("A")) fromDate(from, Sheet.gradeClerkLimitKey("A"), request.clerkLimitAFrom());
            if (gradeLimit.containsKey("B")) fromDate(from, Sheet.gradeClerkLimitKey("B"), request.clerkLimitBFrom());
            if (gradeLimit.containsKey("C")) fromDate(from, Sheet.gradeClerkLimitKey("C"), request.clerkLimitCFrom());
            if (rawRounding != null) fromDate(from, Sheet.ROUNDING, request.roundingFrom());
            if (rawReview != null) fromDate(from, Sheet.REVIEW_THRESHOLD, request.reviewThresholdFrom());
        }
        body.set(new SettingsInput(limitGiven, limit, floor, terms, latePct, rawPolicy != null, policyDate,
                rawNumbering != null, numberingFrom, gradeTerms,
                rawCap != null, cap, from, rawProof != null, proofThreshold, perms,
                rawGrace != null, graceDays, rawNote != null, noteThreshold,
                rawEntry != null, entryDate, gradeGrace, gradeProof, rawPot != null, pot,
                rawParent != null, rawParent == null || rawParent.trim().isEmpty() ? null : rawParent.trim(), fiscalStartMonth,
                rawAlert != null, alertThreshold, rawRounding != null, rounding,
                rawReview != null, reviewThreshold, rawEscalate != null, escalateAfter,
                rawSla != null, reviewSla, rawKinds != null, proofKinds,
                rawDefaultGrade != null, defaultGrade, gradeLimit,
                rawScoreMid != null, scoreMid, rawScoreHigh != null, scoreHigh,
                rawScoreLog != null, scoreLog, rawMaxOpen != null, maxOpen,
                rawPendingSla != null, pendingSla));
    }

    /** A score threshold: a whole number (may be negative), or null when blank or not given. */
    private static Integer scoreThreshold(String raw, String which) throws InvalidSettingException {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String text = raw.trim();
        if (!text.matches("-?\\d{1,9}")) {
            throw new InvalidSettingException(
                    "The " + which + " score threshold must be a whole number, or blank for none.");
        }
        return Integer.valueOf(text);
    }

    /** Put {@code key}'s from-date into {@code from} when one is given (blank: none, the sheet's today). */
    private static void fromDate(java.util.Map<String, java.time.LocalDate> from, String key, String raw)
            throws InvalidSettingException {
        if (raw == null || raw.trim().isEmpty()) {
            return;
        }
        String text = raw.trim();
        try {
            if (!DATE.matcher(text).matches()) {
                throw new java.time.format.DateTimeParseException(text, text, 0);
            }
            from.put(key, java.time.LocalDate.parse(text));
        } catch (java.time.format.DateTimeParseException e) {
            throw new InvalidSettingException("The from-date of the " + key
                    + " must be a date (yyyy-MM-dd), or blank for the sheet's today.");
        }
    }
}
