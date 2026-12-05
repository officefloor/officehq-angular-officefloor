package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the claim to the person (a blank date is the sheet's entry date, else its today), due by its date plus the terms of the
 * person's grade in force on that date (the sheet's terms when the grade has none), fixed for good, with its reference and tags; the stored
 * claim goes to the next step.
 */
public class BuildClaim {
    public Claim build(@Val ValidClaim request, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            SettingsRepository settings, net.officefloor.hq.app.holiday.HolidayRepository holidays) {
        LocalDate date = request.dateOr(settings.newClaimDate(sheet));
        int terms = person.termsOn(settings, date);
        LocalDate dueBy = holidays.dueBy(sheet.id(), date, terms);
        Claim claim = repository.insertEntry(sheet.id(), person.id(), request.amountCents(), date, request.note(),
                request.corrects(), dueBy, terms);
        if (request.ref() != null) claim = repository.setRef(claim, request.ref());
        return request.tags() == null ? claim : repository.setTags(claim, request.tags());
    }
}
