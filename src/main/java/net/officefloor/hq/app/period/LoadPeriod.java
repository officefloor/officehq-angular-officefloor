package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads the period by id within the sheet (locking the sheet so periods change one at a time); throws when absent. */
public class LoadPeriod {
    public void load(@PathVariable("sheetId") String sheetId, @PathVariable("periodId") String periodId,
            PeriodRepository repository, Out<Period> period) throws PeriodNotFoundException {
        String sheet = sheetId.trim();
        repository.lockSheet(sheet);
        Period found = null;
        try {
            found = repository.find(sheet, Long.parseLong(periodId.trim()));
        } catch (NumberFormatException e) {
            // not an id: not found
        }
        if (found == null) {
            throw new PeriodNotFoundException("No such period on this sheet.");
        }
        period.set(found);
    }
}
