package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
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

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            SheetRepository sheets, Out<SettingsChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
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
        if (limit == null && floor == null && terms == null && latePct == null) {
            throw new InvalidSettingException("Change a setting first");
        }
        out.set(new SettingsChange(id, request.user().trim(), limit, floor, terms, latePct));
    }
}
