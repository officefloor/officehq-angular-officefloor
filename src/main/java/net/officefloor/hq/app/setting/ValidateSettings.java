package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a change of the settings of a sheet that exists. */
public class ValidateSettings {
    /** 0.00 or more with at most two decimals (at most 12 whole digits, like an amount). */
    private static final Pattern LIMIT = Pattern.compile("^(\\d{1,12}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    /** Whole days: digits only. */
    private static final Pattern TERMS = Pattern.compile("^\\d{1,4}$");

    /** A whole number, possibly negative. */
    private static final Pattern WHOLE = Pattern.compile("^-?\\d{1,9}$");

    /** A date: yyyy-mm-dd. */
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<SettingsChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String limit = request.clerkLimit() == null ? null : request.clerkLimit().trim();
        if (limit != null && !limit.isEmpty()) {
            if (!LIMIT.matcher(limit).matches()) {
                throw new InvalidSettingException("The clerk limit must be a number, 0.00 or more, with at most two decimals");
            }
            limit = new BigDecimal(limit).setScale(2).toPlainString();
        }
        String floor = request.floor() == null ? null : request.floor().trim();
        if (floor != null) {
            if (!LIMIT.matcher(floor).matches()) {
                throw new InvalidSettingException("The floor must be a number, 0.00 or more, with at most two decimals");
            }
            floor = new BigDecimal(floor).setScale(2).toPlainString();
        }
        String terms = request.terms() == null ? null : request.terms().trim();
        if (terms != null) {
            if (!TERMS.matcher(terms).matches()) {
                throw new InvalidSettingException("The terms must be a whole number of days, 0 to 3650");
            }
            int days = Integer.parseInt(terms);
            if (days > 3650) {
                throw new InvalidSettingException("The terms must be a whole number of days, 0 to 3650");
            }
            terms = Integer.toString(days);
        }
        String latePct = request.latePct() == null ? null : request.latePct().trim();
        if (latePct != null) {
            if (!LIMIT.matcher(latePct).matches()) {
                throw new InvalidSettingException("The late percent must be a number, 0.00 or more, with at most two decimals");
            }
            latePct = new BigDecimal(latePct).setScale(2).toPlainString();
        }
        String policyDate = request.policyDate() == null ? null : request.policyDate().trim();
        if (policyDate != null && !policyDate.isEmpty()) {
            if (!DATE.matcher(policyDate).matches()) {
                throw new InvalidSettingException("The policy date must be a date (yyyy-mm-dd), or blank for the sheet's today");
            }
            try {
                policyDate = LocalDate.parse(policyDate).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidSettingException("The policy date must be a date (yyyy-mm-dd), or blank for the sheet's today");
            }
        }
        String numberingFrom = request.periodNumberingFrom() == null ? null : request.periodNumberingFrom().trim();
        if (numberingFrom != null && !numberingFrom.isEmpty()) {
            if (!DATE.matcher(numberingFrom).matches()) {
                throw new InvalidSettingException("The period numbering from-date must be a date (yyyy-mm-dd), or blank for off");
            }
            try {
                numberingFrom = LocalDate.parse(numberingFrom).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidSettingException("The period numbering from-date must be a date (yyyy-mm-dd), or blank for off");
            }
        }
        String entryDate = request.entryDate() == null ? null : request.entryDate().trim();
        if (entryDate != null && !entryDate.isEmpty()) {
            if (!DATE.matcher(entryDate).matches()) {
                throw new InvalidSettingException("The entry date must be a date (yyyy-mm-dd), or blank for off");
            }
            try {
                entryDate = LocalDate.parse(entryDate).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidSettingException("The entry date must be a date (yyyy-mm-dd), or blank for off");
            }
        }
        String cap = request.cap() == null ? null : request.cap().trim();
        if (cap != null && !cap.isEmpty()) {
            if (!LIMIT.matcher(cap).matches()) {
                throw new InvalidSettingException("The cap must be a number, 0.00 or more, with at most two decimals, or blank for no cap");
            }
            cap = new BigDecimal(cap).setScale(2).toPlainString();
        }
        String proofThreshold = request.proofThreshold() == null ? null : request.proofThreshold().trim();
        if (proofThreshold != null && !proofThreshold.isEmpty()) {
            if (!LIMIT.matcher(proofThreshold).matches()) {
                throw new InvalidSettingException("The proof threshold must be a number, 0.00 or more, with at most two decimals, or blank for none");
            }
            proofThreshold = new BigDecimal(proofThreshold).setScale(2).toPlainString();
        }
        String noteThreshold = request.noteThreshold() == null ? null : request.noteThreshold().trim();
        if (noteThreshold != null && !noteThreshold.isEmpty()) {
            if (!LIMIT.matcher(noteThreshold).matches()) {
                throw new InvalidSettingException("The note threshold must be a number, 0.00 or more, with at most two decimals, or blank for none");
            }
            noteThreshold = new BigDecimal(noteThreshold).setScale(2).toPlainString();
        }
        String reviewThreshold = request.reviewThreshold() == null ? null : request.reviewThreshold().trim();
        if (reviewThreshold != null && !reviewThreshold.isEmpty()) {
            if (!LIMIT.matcher(reviewThreshold).matches()) {
                throw new InvalidSettingException("The review threshold must be a number, 0.00 or more, with at most two decimals, or blank for none");
            }
            reviewThreshold = new BigDecimal(reviewThreshold).setScale(2).toPlainString();
        }
        String rounding = request.rounding() == null ? null : request.rounding().trim();
        if (rounding != null && !rounding.isEmpty() && !SettingsRepository.ROUNDING_MODES.contains(rounding)) {
            throw new InvalidSettingException("The rounding mode must be half-up or half-even, or blank for none");
        }
        String graceDays = request.graceDays() == null ? null : request.graceDays().trim();
        if (graceDays != null && !graceDays.isEmpty()) {
            if (!TERMS.matcher(graceDays).matches() || Integer.parseInt(graceDays) > 3650) {
                throw new InvalidSettingException("The grace days must be a whole number of days, 0 to 3650, or blank for off");
            }
            graceDays = Integer.toString(Integer.parseInt(graceDays));
        }
        String escalateAfter = request.escalateAfter() == null ? null : request.escalateAfter().trim();
        if (escalateAfter != null && !escalateAfter.isEmpty()) {
            if (!TERMS.matcher(escalateAfter).matches() || Integer.parseInt(escalateAfter) > 3650) {
                throw new InvalidSettingException("Escalate after must be a whole number of days, 0 to 3650, or blank for off");
            }
            escalateAfter = Integer.toString(Integer.parseInt(escalateAfter));
        }
        String reviewSla = request.reviewSla() == null ? null : request.reviewSla().trim();
        if (reviewSla != null && !reviewSla.isEmpty()) {
            if (!TERMS.matcher(reviewSla).matches() || Integer.parseInt(reviewSla) > 3650) {
                throw new InvalidSettingException("The review SLA must be a whole number of days, 0 to 3650, or blank for none");
            }
            reviewSla = Integer.toString(Integer.parseInt(reviewSla));
        }
        String pendingSla = request.pendingSla() == null ? null : request.pendingSla().trim();
        if (pendingSla != null && !pendingSla.isEmpty()) {
            if (!TERMS.matcher(pendingSla).matches() || Integer.parseInt(pendingSla) > 3650) {
                throw new InvalidSettingException("The pending SLA must be a whole number of days, 0 to 3650, or blank for none");
            }
            pendingSla = Integer.toString(Integer.parseInt(pendingSla));
        }
        String maxOpen = request.maxOpen() == null ? null : request.maxOpen().trim();
        if (maxOpen != null && !maxOpen.isEmpty()) {
            if (!TERMS.matcher(maxOpen).matches()) {
                throw new InvalidSettingException("The maximum open claims must be a whole number, 0 to 9999, or blank for none");
            }
            maxOpen = Integer.toString(Integer.parseInt(maxOpen));
        }
        String scoreMid = score(request.scoreMid(), "mid");
        String scoreHigh = score(request.scoreHigh(), "high");
        String scoreLog = request.scoreLog() == null ? null : request.scoreLog().trim().toLowerCase(java.util.Locale.ROOT);
        if (scoreLog != null && !scoreLog.isEmpty() && !scoreLog.equals("on")) {
            throw new InvalidSettingException("The score log must be on, or blank for off");
        }
        String proofKinds = request.proofKinds() == null ? null : request.proofKinds().trim();
        if (proofKinds != null && !proofKinds.isEmpty()) {
            java.util.LinkedHashSet<String> kinds = new java.util.LinkedHashSet<>();
            for (String part : proofKinds.split(",", -1)) {
                String k = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (k.isEmpty()) continue;
                if (!SettingsRepository.PROOF_KIND_LIST.contains(k)) {
                    throw new InvalidSettingException("The proof kinds must be receipt or photo, comma separated, or blank for none");
                }
                kinds.add(k);
            }
            proofKinds = String.join(",", kinds);
        }
        String defaultGrade = request.defaultGrade() == null ? null : request.defaultGrade().trim().toUpperCase(java.util.Locale.ROOT);
        if (defaultGrade != null && !defaultGrade.isEmpty() && !settings.isGrade(id, defaultGrade)) {
            throw new InvalidSettingException("The default grade must be one of " + String.join(", ", settings.grades(id)) + ", or blank for A");
        }
        String pot = request.pot() == null ? null : request.pot().trim();
        if (pot != null && !pot.isEmpty()) {
            if (!LIMIT.matcher(pot).matches()) {
                throw new InvalidSettingException("The pot must be a number, 0.00 or more, with at most two decimals, or blank for none");
            }
            pot = new BigDecimal(pot).setScale(2).toPlainString();
        }
        String alertThreshold = request.alertThreshold() == null ? null : request.alertThreshold().trim();
        if (alertThreshold != null && !alertThreshold.isEmpty()) {
            if (!LIMIT.matcher(alertThreshold).matches()) {
                throw new InvalidSettingException("The alert threshold must be a number, 0.00 or more, with at most two decimals, or blank for off");
            }
            alertThreshold = new BigDecimal(alertThreshold).setScale(2).toPlainString();
        }
        String fiscalStartMonth = request.fiscalStartMonth() == null ? null : request.fiscalStartMonth().trim();
        if (fiscalStartMonth != null) {
            if (!fiscalStartMonth.matches("^\\d{1,2}$") || Integer.parseInt(fiscalStartMonth) < 1 || Integer.parseInt(fiscalStartMonth) > 12) {
                throw new InvalidSettingException("The fiscal year start month must be a whole number from 1 to 12");
            }
            fiscalStartMonth = Integer.toString(Integer.parseInt(fiscalStartMonth));
        }
        String parent = request.parent() == null ? null : request.parent().trim();
        if (parent != null && !parent.isEmpty()) {
            if (parent.equals(id)) {
                throw new InvalidSettingException("A sheet cannot be its own parent");
            }
            if (sheets.find(parent).isEmpty()) {
                throw new InvalidSettingException("The parent must be a sheet that has been loaded");
            }
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String up = parent; up != null && !up.isEmpty() && seen.add(up);
                    up = settings.parent(up)) {
                if (up.equals(id)) {
                    throw new InvalidSettingException("The parent cannot be a sheet that has this sheet as an ancestor");
                }
            }
        }
        Map<String, String> gradeTerms = new LinkedHashMap<>();
        if (request.gradeTerms() != null) {
            for (Map.Entry<String, String> e : request.gradeTerms().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim().toUpperCase();
                if (!SettingsRepository.GRADES.contains(grade)) {
                    throw new InvalidSettingException("Terms can be set only for grade A, B or C");
                }
                if (e.getValue() == null) continue;
                String days = e.getValue().trim();
                if (!days.isEmpty()) {
                    if (!TERMS.matcher(days).matches() || Integer.parseInt(days) > 3650) {
                        throw new InvalidSettingException("The terms of grade " + grade
                                + " must be a whole number of days, 0 to 3650, or blank for the sheet's terms");
                    }
                    days = Integer.toString(Integer.parseInt(days));
                }
                gradeTerms.put(grade, days);
            }
        }
        Map<String, String> gradeGrace = new LinkedHashMap<>();
        if (request.gradeGrace() != null) {
            for (Map.Entry<String, String> e : request.gradeGrace().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim().toUpperCase();
                if (!SettingsRepository.GRADES.contains(grade)) {
                    throw new InvalidSettingException("Grace days can be set only for grade A, B or C");
                }
                if (e.getValue() == null) continue;
                String days = e.getValue().trim();
                if (!days.isEmpty()) {
                    if (!TERMS.matcher(days).matches() || Integer.parseInt(days) > 3650) {
                        throw new InvalidSettingException("The grace days of grade " + grade
                                + " must be a whole number of days, 0 to 3650, or blank for none");
                    }
                    days = Integer.toString(Integer.parseInt(days));
                }
                gradeGrace.put(grade, days);
            }
        }
        Map<String, String> gradeProof = new LinkedHashMap<>();
        if (request.gradeProof() != null) {
            for (Map.Entry<String, String> e : request.gradeProof().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim().toUpperCase();
                if (!SettingsRepository.GRADES.contains(grade)) {
                    throw new InvalidSettingException("A proof threshold can be set only for grade A, B or C");
                }
                if (e.getValue() == null) continue;
                String amount = e.getValue().trim();
                if (!amount.isEmpty()) {
                    if (!LIMIT.matcher(amount).matches()) {
                        throw new InvalidSettingException("The proof threshold of grade " + grade
                                + " must be a number, 0.00 or more, with at most two decimals, or blank for none");
                    }
                    amount = new BigDecimal(amount).setScale(2).toPlainString();
                }
                gradeProof.put(grade, amount);
            }
        }
        Map<String, String> gradeClerk = new LinkedHashMap<>();
        if (request.gradeClerk() != null) {
            for (Map.Entry<String, String> e : request.gradeClerk().entrySet()) {
                String grade = e.getKey() == null ? "" : e.getKey().trim().toUpperCase();
                if (!SettingsRepository.GRADES.contains(grade)) {
                    throw new InvalidSettingException("A clerk limit can be set only for grade A, B or C");
                }
                if (e.getValue() == null) continue;
                String amount = e.getValue().trim();
                if (!amount.isEmpty()) {
                    if (!LIMIT.matcher(amount).matches()) {
                        throw new InvalidSettingException("The clerk limit of grade " + grade
                                + " must be a number, 0.00 or more, with at most two decimals, or blank for none");
                    }
                    amount = new BigDecimal(amount).setScale(2).toPlainString();
                }
                gradeClerk.put(grade, amount);
            }
        }
        Map<String, String> perms = new LinkedHashMap<>();
        if (request.perms() != null) {
            for (Map.Entry<String, String> e : request.perms().entrySet()) {
                String action = e.getKey() == null ? "" : e.getKey().trim().toLowerCase(java.util.Locale.ROOT);
                if (!SettingsRepository.PERM_ACTIONS.contains(action)) {
                    throw new InvalidSettingException("Permissions can be set only for open, settle, void, reassign, close and reopen");
                }
                if (e.getValue() == null) continue;
                java.util.LinkedHashSet<String> roles = new java.util.LinkedHashSet<>();
                for (String part : e.getValue().split(",", -1)) {
                    String r = part.trim();
                    if (r.isEmpty()) continue;
                    Role role = Role.parse(r).orElseThrow(() -> new InvalidSettingException(
                            "The roles permitted to " + action + " must be clerk or steward, comma separated, or blank for the standing rule"));
                    roles.add(role.label());
                }
                perms.put(action, String.join(",", roles));
            }
        }
        Map<String, LocalDate> from = new LinkedHashMap<>();
        if (request.from() != null) {
            for (Map.Entry<String, String> e : request.from().entrySet()) {
                String key = e.getKey() == null ? "" : e.getKey().trim();
                String raw = e.getValue() == null ? "" : e.getValue().trim();
                if (raw.isEmpty()) continue;
                if (!SettingsRepository.isDated(key)) {
                    throw new InvalidSettingException("Only a setting that carries a figure takes a from-date");
                }
                if (!DATE.matcher(raw).matches()) {
                    throw new InvalidSettingException("The from-date must be a date (yyyy-mm-dd), or blank for the sheet's today");
                }
                try {
                    from.put(key, LocalDate.parse(raw));
                } catch (DateTimeParseException ex) {
                    throw new InvalidSettingException("The from-date must be a date (yyyy-mm-dd), or blank for the sheet's today");
                }
            }
        }
        if (limit == null && floor == null && terms == null && latePct == null && policyDate == null && numberingFrom == null
                && gradeTerms.isEmpty() && gradeGrace.isEmpty() && gradeProof.isEmpty() && gradeClerk.isEmpty() && cap == null && proofThreshold == null && perms.isEmpty()
                && graceDays == null && noteThreshold == null && entryDate == null && pot == null && parent == null && fiscalStartMonth == null
                && alertThreshold == null && rounding == null && reviewThreshold == null && escalateAfter == null && reviewSla == null && proofKinds == null && defaultGrade == null
                && scoreMid == null && scoreHigh == null && scoreLog == null && maxOpen == null && pendingSla == null) {
            throw new InvalidSettingException("Change a setting first");
        }
        out.set(new SettingsChange(id, request.user().trim(), limit, floor, terms, latePct, policyDate, numberingFrom, gradeTerms, cap, from, proofThreshold, perms, graceDays, noteThreshold, entryDate, gradeGrace, gradeProof, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold, escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerk, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla));
    }

    /** A score threshold: null when not changed, "" for none, else a whole number. */
    private static String score(String raw, String which) throws InvalidSettingException {
        String value = raw == null ? null : raw.trim();
        if (value != null && !value.isEmpty()) {
            if (!WHOLE.matcher(value).matches()) {
                throw new InvalidSettingException("The " + which + " score threshold must be a whole number, or blank for none");
            }
            value = Integer.toString(Integer.parseInt(value));
        }
        return value;
    }
}
