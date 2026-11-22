package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Remind an OPEN or PENDING claim: its reminded date becomes the sheet's today and REMIND ... is written.
 * A claim in any other status, or one already reminded on the sheet's today, is refused, changing nothing.
 */
public class ApplyClaimRemind {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimRemindChange change,
            ClaimRepository claims, PersonRepository people, SheetRepository sheets,
            Audit audit, Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!before.status().isOpen()) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be reminded");
        }
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        if (today.equals(before.remindedOn()) || !claims.remind(sheetId, id, today)) {
            throw new InvalidClaimException("The claim was already reminded today (" + today + ")");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("REMIND", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim));
        claimOut.set(claim);
    }
}
