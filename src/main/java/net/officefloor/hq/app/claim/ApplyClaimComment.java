package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Comment a claim (in any status): kept with the user and the sheet's today, and COMMENT_ADDED ... text=<text> is written. */
public class ApplyClaimComment {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimCommentChange change,
            ClaimRepository claims, PersonRepository people, SheetRepository sheets,
            Audit audit, Out<Claim> claimOut) throws ClaimNotFoundException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        claims.comment(id, change.user(), today, change.text());
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("COMMENT_ADDED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim) + " text=" + change.text());
        claimOut.set(claim);
    }
}
