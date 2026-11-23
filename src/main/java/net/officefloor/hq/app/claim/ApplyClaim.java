package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Change a draft claim's amount, date, note, reference and tags; a blank date takes the sheet's today. Refused while another
 *  user's editor locks the claim; a save releases the saver's lock. */
public class ApplyClaim {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimChange change,
            SheetRepository sheets, ClaimRepository claims, PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup,
            Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        LocalDate date = change.date() != null ? change.date()
                : sheets.find(change.sheetId()).orElseThrow().today();
        Claim claim = ClaimEdit.edit(id, change, date, claims, people, periods, audit, rollup);
        claimOut.set(claim);
    }
}
