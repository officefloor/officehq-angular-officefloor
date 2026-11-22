package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a grade's rate on a sheet that exists. */
public class ValidateRate {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateRequest request, SettingsRepository settings, SheetRepository sheets, Out<RateChange> out)
            throws InvalidRateException {
        out.set(RateRules.check(sheetId, grade, request, settings, sheets));
    }
}
