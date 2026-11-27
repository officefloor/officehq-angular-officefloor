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
 * Terms can be set per grade (A, B or C; whole days, 0 or more; blank = none, the grade uses the sheet's terms).
 */
public class ApplySettings {
    private static final String AMOUNT = "\\d{1,12}(\\.\\d{1,2})?";

    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String limitText = request == null || request.clerkLimit() == null ? null : request.clerkLimit().trim();
        String floorText = request == null || request.floor() == null ? null : request.floor().trim();
        String termsText = request == null || request.terms() == null ? null : request.terms().trim();
        String lateText = request == null || request.latePct() == null ? null : request.latePct().trim();
        String policyText = request == null || request.policyDate() == null ? null : request.policyDate().trim();
        String numberingText = request == null || request.periodNumberingFrom() == null ? null
                : request.periodNumberingFrom().trim();
        String capText = request == null || request.cap() == null ? null : request.cap().trim();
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
                if (!grade.matches("[ABC]")) {
                    throw new InvalidSheetException("The grade must be A, B or C.");
                }
                String text = e.getValue() == null ? "" : e.getValue().trim();
                if (!text.isEmpty() && !text.matches("\\d{1,4}")) {
                    throw new InvalidSheetException(
                            "The terms for grade " + grade + " must be a whole number of days, 0 or more, or blank.");
                }
                gradeTerms.put(grade, text.isEmpty() ? null : Integer.parseInt(text));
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
        store.ensure(id);
        if (limitText != null) {
            store.setClerkLimit(id, limit);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=clerk-limit",
                    "value=" + (limit == null ? "" : limit.toPlainString())));
        }
        if (floor != null) {
            Rollup before = Rollup.of(id, store);
            store.setFloor(id, floor);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=floor", "value=" + floor.toPlainString()));
            Rollup.record(before, id, user, store, audit);
        }
        if (terms != null) {
            store.setTerms(id, terms);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=terms", "value=" + terms));
        }
        for (java.util.Map.Entry<String, Integer> e : gradeTerms.entrySet()) {
            store.setGradeTerms(id, e.getKey(), e.getValue());
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=terms-" + e.getKey(),
                    "value=" + (e.getValue() == null ? "" : e.getValue())));
        }
        if (latePct != null) {
            Rollup before = Rollup.of(id, store);
            store.setLatePct(id, latePct);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=late-pct",
                    "value=" + latePct.toPlainString()));
            Rollup.record(before, id, user, store, audit);
        }
        if (policyText != null) {
            Rollup before = Rollup.of(id, store);
            store.setPolicyDate(id, policy);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=policy-date",
                    "value=" + (policy == null ? "" : policy.toString())));
            Rollup.record(before, id, user, store, audit);
        }
        if (numberingText != null) {
            store.setPeriodNumberingFrom(id, numbering);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=period-numbering-from",
                    "value=" + (numbering == null ? "" : numbering.toString())));
        }
        if (capText != null) {
            Rollup before = Rollup.of(id, store);
            store.setCap(id, cap);
            audit.record(AuditLines.line("SETTING_CHANGED", id, user, "key=cap",
                    "value=" + (cap == null ? "" : cap.toPlainString())));
            Rollup.record(before, id, user, store, audit);
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
