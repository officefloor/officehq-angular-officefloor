package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Val;

/** Set the sheet's today. A change of today releases every claim editor's lock on the sheet. */
public class ApplyToday {

    public void apply(@Val LocalDate today, @Val Sheet sheet, SheetRepository repository, ClaimRepository claims) {
        if (!today.equals(sheet.getToday())) {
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
