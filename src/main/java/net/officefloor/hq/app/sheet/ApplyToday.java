package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.plugin.variable.Val;

/** Set the sheet's today. A change of today first keeps the sheet's state as it stood at the end of the
 *  today it leaves (for statements taken as of a date and the as-of view), then releases every claim editor's lock on the
 *  sheet. */
public class ApplyToday {

    public void apply(@Val LocalDate today, @Val Sheet sheet, SheetRepository repository, ClaimRepository claims,
            SheetHistories history) {
        if (!today.equals(sheet.getToday())) {
            history.hold(sheet);
            for (Claim claim : claims.findBySheetIdOrderByIdDesc(sheet.getId())) {
                if (claim.getLockedBy() != null) {
                    claim.setLockedBy(null);
                    claims.save(claim);
                }
            }
        }
        sheet.setToday(today);
        repository.save(sheet);
    }
}
