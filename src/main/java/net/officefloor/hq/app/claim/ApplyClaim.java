package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Gives the loaded claim the edited values and saves them; a blank date means the sheet's today. Only a
 * draft can be edited: to change an open claim, void it and add a new one.
 */
public class ApplyClaim {
    public void apply(@Val ValidClaim request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        response.set(edit(request, claim, repository));
    }

    /** The claim form's edit of the loaded claim: its rules, then the save; the edited claim. */
    static ClaimResponse edit(ValidClaim request, Claim claim, ClaimRepository repository) throws InvalidClaimException {
        if (claim.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException(refusal(claim.status()));
        }
        String lockedBy = repository.lockedBy(claim.sheetId(), claim.id());
        if (lockedBy != null && !lockedBy.equals(request.user())) {
            throw new InvalidClaimException(ApplyLock.lockedRefusal(lockedBy));
        }
        if (repository.hasLines(claim.sheetId(), claim.id()) && request.amount().compareTo(claim.amount()) != 0) {
            throw new InvalidClaimException("This claim has lines: its amount is their total, " + claim.amount().setScale(2).toPlainString()
                    + ". Add a line to change it.");
        }
        var date = request.date() != null ? request.date() : repository.today(claim.sheetId());
        RetiredPeople.refuse(repository, claim.sheetId(), claim.personId(), date);
        Corrections.refuse(repository, claim.sheetId(), claim.personId(), request.amount(), request.corrects(), claim.id());
        References.refuse(repository, claim.sheetId(), request.ref(), claim.id());
        Claim edited = new Claim(claim.id(), claim.sheetId(), claim.personId(), request.amount(), date,
                request.note(), claim.status(), claim.number(),
                claim.settledDue(), claim.openedBy(), claim.stated(), claim.statedDue(), request.corrects(),
                claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), claim.lateEntry(), request.ref(), request.tags(), claim.held());
        if (!repository.update(edited)) {
            // Opened, settled or voided by someone else since it was read.
            throw new InvalidClaimException(refusal(repository.find(claim.sheetId(), claim.id())
                    .map(Claim::status).orElse(ClaimStatus.VOID)));
        }
        repository.markEdited(claim.sheetId(), claim.id(), request.user());
        // The save closes the editor: its lock is released.
        repository.unlock(edited, request.user());
        return ClaimResponse.from(edited, repository);
    }

    static String refusal(ClaimStatus status) {
        return "Only a draft claim can be edited. This claim is " + status.name().toLowerCase()
                + "; to change it, void it and add a new one.";
    }
}
