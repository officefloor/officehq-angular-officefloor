package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Moves a draft, open or pending claim to another person: it keeps its date, takes the next number in its sequence when it has one (its old number is never
 * given again; a draft gets none), loses any
 * figure a statement bound it to (live again until its new person's next statement), and is listed
 * as its new person's newest claim. A settled or voided claim cannot move.
 */
public class ApplyReassign {
    public void apply(@Val ValidReassign request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response, Out<Reassignment> reassignment) throws InvalidClaimException {
        if (claim.personId() == request.toPersonId()) {
            throw new InvalidClaimException("This claim is already with that person.");
        }
        move(request, claim, repository, response, reassignment);
    }

    /**
     * The move itself, by the status, retirement and correction rules, without the check that the claim
     * is with another person now (a bulk move counts a claim already with that person as moved).
     */
    static void move(ValidReassign request, Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response, Out<Reassignment> reassignment) throws InvalidClaimException {
        ClaimStatus status = claim.status();
        if (status != ClaimStatus.DRAFT && status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
            throw new InvalidClaimException("Only a draft, open or pending claim can move. This claim is "
                    + status.name().toLowerCase() + ".");
        }
        RetiredPeople.refuse(repository, request.sheetId(), request.toPersonId(), claim.date());
        if (claim.isCorrection()) {
            // A correction names a settled claim of its own person, so it stays with them.
            throw new InvalidClaimException("A correction cannot move to another person.");
        }
        String from = repository.personName(request.sheetId(), claim.personId());
        String to = repository.personName(request.sheetId(), request.toPersonId());
        Claim moved = repository.reassign(claim, request.toPersonId());
        if (moved == null) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(moved, repository));
        reassignment.set(new Reassignment(from, to));
    }
}
