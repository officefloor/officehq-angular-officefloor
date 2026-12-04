package net.officefloor.hq.app.period;

import java.util.Locale;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the period to the sheet; refuses (writing nothing) a name already used by a period on the sheet
 * (ignoring case) or dates that share a day with another period. The stored period goes on.
 */
public class SavePeriod {
    public Period save(@Val ValidPeriod request, @Val Sheet sheet, PeriodRepository repository)
            throws InvalidPeriodException {
        repository.lockSheet(sheet.id());
        for (Period p : repository.list(sheet.id())) {
            if (p.name().toLowerCase(Locale.ROOT).equals(request.name().toLowerCase(Locale.ROOT))) {
                throw new InvalidPeriodException("A period named " + request.name() + " is already on the sheet.");
            }
            if (p.overlaps(request.from(), request.to())) {
                throw new InvalidPeriodException("The period overlaps period " + p.name() + " ("
                        + p.from() + " to " + p.to() + ").");
            }
        }
        return repository.add(sheet.id(), request);
    }
}
