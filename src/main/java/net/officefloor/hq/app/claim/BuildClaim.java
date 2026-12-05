package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the claim to the person (a blank date is the sheet's today), due by its date plus the terms of the
 * person's grade in force on that date (the sheet's terms when the grade has none), fixed for good; the stored
 * claim goes to the next step.
 */
public class BuildClaim {
    public Claim build(@Val ValidClaim request, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            SettingsRepository settings) {
        LocalDate date = request.dateOr(sheet.todayDate());
        LocalDate dueBy = date.plusDays(settings.termsFor(sheet.id(), person.gradeOn(date), date));
        return repository.insert(sheet.id(), person.id(), request.amountCents(), date, request.note(),
                request.corrects(), dueBy);
    }
}
