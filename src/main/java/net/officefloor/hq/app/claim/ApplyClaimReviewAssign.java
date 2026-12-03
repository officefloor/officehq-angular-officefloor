package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Assign a REVIEW claim to a user (a steward only, by role or delegation). A blank user, a claim in any other
 * status, or anyone else is refused and nothing is written. REVIEW_ASSIGNED is written naming the claim and
 * ending user=&lt;user&gt;.
 */
public class ApplyClaimReviewAssign {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimReviewAssign change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            SettingsRepository settings, Audit audit, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()))) {
            throw new InvalidClaimException("Only a steward can assign a claim's review.");
        }
        if (change.assignee().isEmpty()) {
            throw new InvalidClaimException("Enter the user to assign the review to.");
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"REVIEW".equals(current.status())) {
            throw new InvalidClaimException(
                    "Only a claim in REVIEW can be assigned for review; this one is " + current.status() + ".");
        }
        if (!claims.assignReview(id, cid, change.assignee())) {
            throw new InvalidClaimException("The claim's review cannot be assigned.");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        audit.change("REVIEW_ASSIGNED", id, change.user(), "person=" + name, "amount=" + changed.amount(),
                "date=" + changed.date(), "user=" + change.assignee());
        claim.set(changed);
    }
}
