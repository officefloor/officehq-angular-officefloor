package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Moves a DRAFT, OPEN or PENDING claim of the sheet to another person of the sheet (a steward only) and publishes the
 * sheet. The claim keeps its number and date, loses any figure a statement bound it to (live again until its new
 * person's next statement) and is listed as its new person's newest claim. A SETTLED or VOID claim cannot move.
 */
public class ApplyReassign {

    private static final Set<ClaimStatus> MOVABLE = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidReassign reassign, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        Long fromId = cid < 0 ? null : repository.claimPersonId(id, cid);
        if (fromId == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidClaimStatusException("Only a steward can move a claim to another person", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        if (!MOVABLE.contains(claim.status())) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be moved", true);
        }
        long toId = reassign.personId();
        if (toId < 0 || !repository.personExists(id, toId)) {
            throw new InvalidClaimStatusException("No such person on this sheet to move the claim to", true);
        }
        if (toId == fromId) {
            throw new InvalidClaimStatusException("The claim is already this person's", true);
        }
        if (repository.claimCorrects(id, cid) != null) {
            throw new InvalidClaimStatusException("A correction stays with the person of the claim it corrects", true);
        }
        repository.checkOpenPeriod(id, claim.date());
        try {
            repository.checkNotRetired(id, toId, claim.date());
        } catch (InvalidClaimException e) {
            throw new InvalidClaimStatusException(e.getMessage(), true);
        }
        Sheet before = repository.find(id);
        if (!repository.reassignClaim(id, cid, fromId, toId, MOVABLE)) {
            throw new InvalidClaimStatusException("The claim could not be moved", true);
        }
        String fromName = repository.personName(id, fromId);
        String toName = repository.personName(id, toId);
        audit.claimEvent(id, user, "CLAIM_REASSIGNED", toName, claim.amount(), claim.date(), claim.number(),
                " from=" + fromName + " to=" + toName);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
