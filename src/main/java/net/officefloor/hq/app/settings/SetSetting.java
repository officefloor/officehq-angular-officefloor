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
 *  due can be; terms: a whole number of days, a new claim's due-by being its date plus them;
 *  terms-<grade>: a whole number of days for that grade (blank: the sheet's terms); late-pct: a percent
 *  with up to two decimals, the share of an overdue claim's figure added per full 30 days overdue;
 *  policy-date: yyyy-mm-dd, blank for the sheet's today, before which a claim's date rounds half up; cap: an amount with up to two decimals, blank for no cap, the most a person's due-total can be;
 *  period-numbering-from: yyyy-mm-dd, blank for off, from which opened claims are numbered within their period) and return the sheet's settings. A floor, late-pct, policy-date or cap change records the figures it moved. */
public class SetSetting {

    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final java.util.Set<String> GRADES = java.util.Set.of("A", "B", "C");
    private static final Pattern DAYS = Pattern.compile("\\d{1,4}");
    private static final Pattern MONEY = Pattern.compile("\\d{1,9}(\\.\\d{1,2})?");

    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SettingRequest request,
            SheetStore sheets, SettingsStore store, Rollup rollup, Audit audit, ObjectResponse<Settings> response)
            throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String key = request == null || request.key() == null ? "" : request.key().trim();
        String value = request == null || request.value() == null ? "" : request.value().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if ("floor".equals(key)) {
            if (!MONEY.matcher(value).matches())
                throw new InvalidSettingException("Enter a floor of 0.00 or more, with up to two decimals.");
            long cents = cents(value);
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setFloor(sheet, cents);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + SettingsStore.money(cents));
            rollup.audit(sheet, user, before);
        } else if ("late-pct".equals(key)) {
            if (!MONEY.matcher(value).matches())
                throw new InvalidSettingException("Enter a late percent of 0.00 or more, with up to two decimals.");
            long bp = cents(value);
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setLatePct(sheet, bp);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + SettingsStore.money(bp));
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
        } else if ("cap".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a cap of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            Rollup.Snapshot before = rollup.snapshot(sheet);
            store.setCap(sheet, cents);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key,
                    "value=" + (cents == null ? "" : SettingsStore.money(cents)));
            rollup.audit(sheet, user, before);
        } else if ("clerk-limit".equals(key)) {
            Long cents = null;
            if (!value.isEmpty()) {
                if (!MONEY.matcher(value).matches())
                    throw new InvalidSettingException("Enter a clerk limit of 0.00 or more, with up to two decimals, or leave it blank.");
                cents = cents(value);
            }
            store.setClerkLimit(sheet, cents);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key,
                    "value=" + (cents == null ? "" : SettingsStore.money(cents)));
        } else if ("terms".equals(key)) {
            if (!DAYS.matcher(value).matches())
                throw new InvalidSettingException("Enter terms as a whole number of days, 0 or more.");
            int days = Integer.parseInt(value);
            store.setTerms(sheet, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + days);
        } else if (key.startsWith("terms-") && GRADES.contains(key.substring("terms-".length()))) {
            String grade = key.substring("terms-".length());
            Integer days = null;
            if (!value.isEmpty()) {
                if (!DAYS.matcher(value).matches())
                    throw new InvalidSettingException("Enter terms for grade " + grade
                            + " as a whole number of days, 0 or more, or leave them blank.");
                days = Integer.parseInt(value);
            }
            store.setGradeTerms(sheet, grade, days);
            audit.change("SETTING_CHANGED", sheet, user, "key=" + key, "value=" + (days == null ? "" : days.toString()));
        } else {
            throw new InvalidSettingException("Unknown setting.");
        }
        response.send(store.get(sheet));
    }

    private static long cents(String value) {
        String[] parts = value.split("\\.");
        return Long.parseLong(parts[0]) * 100
                + (parts.length > 1 ? Long.parseLong((parts[1] + "0").substring(0, 2)) : 0);
    }
}
