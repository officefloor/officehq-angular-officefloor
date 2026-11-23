package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add the period to the sheet, refusing a name already used or dates overlapping another period. */
public class ApplyPeriod {

    public void apply(@Val PeriodInput input, @Val Sheet sheet, PeriodRepository repository)
            throws InvalidPeriodException {
        repository.lockSheet(sheet.getId());
        List<Period> periods = repository.findBySheetIdOrderByFromAsc(sheet.getId());
        for (Period p : periods) {
            if (p.getName().equals(input.name())) {
                throw new InvalidPeriodException("The sheet already has a period named " + input.name() + ".");
            }
        }
        for (Period p : periods) {
            if (p.overlaps(input.from(), input.to())) {
                throw new InvalidPeriodException("The dates overlap period " + p.getName() + ".");
            }
        }
        repository.save(new Period(sheet.getId(), input.name(), input.from(), input.to(), input.cap()));
    }
}
