package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Store the settings given: the sheet's clerk limit, floor, terms and/or late percent and/or
 *  policy date. */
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
        if (input.policyDateGiven()) {
            sheet.setPolicyDate(input.policyDate());
        }
        if (input.periodNumberingFromGiven()) {
            sheet.setPeriodNumberingFrom(input.periodNumberingFrom());
        }
        input.gradeTerms().forEach((grade, days) -> sheet.setGradeTerms(grade, days.orElse(null)));
        if (input.capGiven()) {
            sheet.setCap(input.cap());
        }
        repository.save(sheet);
    }
}
