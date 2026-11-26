package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Moves a DRAFT, OPEN or PENDING claim of the sheet to another person of the sheet (a steward only) and publishes the
 * sheet. The claim keeps its date and, unless a draft (which has none), takes the next number in the sequence it is
 * numbered in (the sheet's, or its period's when per-period numbering is on), its old number never used again. It
 * loses any figure a statement bound it to (live again until its new person's next statement) and is listed as its
 * new person's newest claim. A SETTLED or VOID claim cannot move.
 */
public class ApplyReassign {

    private static final Set<ClaimStatus> MOVABLE = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidReassign reassign, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        sheet.set(move(id, Ids.parse(claimId), reassign.personId(), false, user, audit, repository));
    }

    /**
     * Moves one claim of the sheet to a person by the rules above, writing CLAIM_REASSIGNED and the moved figures, and
     * answers the sheet after it. With {@code sameAllowed} a move to the claim's own person goes through as a move
     * that unbinds it from any statement and, like any move, gives a numbered claim the next number (a bulk move of
     * claims some of which are already that person's).
     */
    static Sheet move(String id, long cid, long toId, boolean sameAllowed, String user, SheetAudit audit,
            SheetRepository repository) throws ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        Long fromId = cid < 0 ? null : repository.claimPersonId(id, cid);
        if (fromId == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!repository.allowed(id, "reassign", by)) {
            throw new InvalidClaimStatusException("Your role may not move a claim to another person", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        if (!MOVABLE.contains(claim.status())) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be moved", true);
        }
        if (toId < 0 || !repository.personExists(id, toId)) {
            throw new InvalidClaimStatusException("No such person on this sheet to move the claim to", true);
        }
        boolean same = toId == fromId;
        if (same && !sameAllowed) {
            throw new InvalidClaimStatusException("The claim is already this person's", true);
        }
        if (repository.claimCorrects(id, cid) != null) {
            throw new InvalidClaimStatusException("A correction stays with the person of the claim it corrects", true);
        }
        repository.checkOpenPeriod(id, claim.dueBy());
        try {
            repository.checkNotRetired(id, toId, claim.date());
        } catch (InvalidClaimException e) {
            throw new InvalidClaimStatusException(e.getMessage(), true);
        }
        Sheet before = repository.find(id);
        if (!same && !repository.reassignClaim(id, cid, fromId, toId, MOVABLE)) {
            throw new InvalidClaimStatusException("The claim could not be moved", true);
        }
        if (same) {
            repository.unbindClaim(id, cid); // a move to its own person still loses any figure a statement bound
        }
        String number = claim.number();
        if (number != null) {
            number = repository.numberClaim(id, cid); // the next number in its sequence; the old one is never reused
        }
        String fromName = repository.personName(id, fromId);
        String toName = repository.personName(id, toId);
        audit.claimEvent(id, user, "CLAIM_REASSIGNED", toName, claim.amount(), claim.date(), number,
                " from=" + fromName + " to=" + toName);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }
}
