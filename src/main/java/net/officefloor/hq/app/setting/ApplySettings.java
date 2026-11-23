package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Store the settings given: the sheet's clerk limit, floor, terms and/or late percent. */
public class ApplySettings {

    public void apply(@Val SettingsInput input, @Val Sheet sheet, SheetRepository repository) {
        if (input.clerkLimitGiven()) {
            sheet.setClerkLimit(input.clerkLimit());
        }
        if (input.floor() != null) {
            sheet.setFloor(input.floor());
        }
        if (input.terms() != null) {
            sheet.setTerms(input.terms());
        }
        if (input.latePct() != null) {
            sheet.setLatePct(input.latePct());
        }
        repository.save(sheet);
    }
}
