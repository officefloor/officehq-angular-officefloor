package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Move the claim to its next status when the stored status allows it; otherwise refuse and change nothing. */
public class ApplyClaimStatus {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimStatusChange change,
            ClaimRepository claims, PersonRepository people, Audit audit, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        Claim before = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClaimStatus.Action action = change.action();
        if (!action.from().contains(before.status())
                || !claims.updateStatus(change.sheetId(), id, action.from(), action.to())) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be "
                    + action.name().toLowerCase(Locale.ROOT) + (action == ClaimStatus.Action.SETTLE ? "d" : "ed"));
        }
        Claim claim = claims.find(change.sheetId(), id).orElseThrow();
        audit.record(ClaimAudit.line(action.event(), change.user(),
                people.find(change.sheetId(), claim.personId()).orElseThrow(), claim));
        claimOut.set(claim);
    }
}
