package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Move a DRAFT, OPEN or PENDING claim to another person on the sheet. Only the roles the permission matrix allows (by default stewards) move a claim;
 *  a SETTLED or VOID claim cannot move, nor a correction (it corrects a claim of its own person), nor
 *  a claim whose due-by falls in a closed period or after its new person's retirement. The claim keeps its date,
 *  takes the next number in its sequence (a draft gets none), loses any figure a statement bound it to (live again until its new person's next
 *  statement) and is listed as its new person's newest claim. */
public class ApplyReassign {

    public void apply(@Val ReassignTarget target, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, SheetRoleRepository roles, PeriodRepository periods, ClaimNumbering numbering, HttpServletRequest http,
            Out<Reassignment> reassignmentOut) throws InvalidClaimException {
        String user = Audit.user(http);
        String role = roles.roleOf(sheet.getId(), user);
        if (!sheet.allows("reassign", role)) {
            throw new InvalidClaimException("A " + role + " may not move a claim to another person on this sheet.");
        }
        ClaimStatus status = claim.getStatus();
        if (status != ClaimStatus.DRAFT && status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
            throw new InvalidClaimException("A " + status + " claim cannot be moved.");
        }
        if (claim.isCorrection()) {
            throw new InvalidClaimException("A correction cannot be moved to another person.");
        }
        Person to = people.findByIdAndSheetId(target.personId(), sheet.getId())
                .orElseThrow(() -> new InvalidClaimException("No such person on this sheet."));
        if (to.getId().equals(claim.getPersonId())) {
            throw new InvalidClaimException("The claim is already " + to.getName() + "'s.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "moved", ClaimResponse.dueBy(claim, sheet));
        RetiredPeople.refuseIfAfterRetirement(to, claim.getDate());
        String from = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        claim.setPersonId(to.getId());
        claim.unbind();
        renumber(claim, sheet, numbering);
        repository.save(claim);
        repository.relist(claim.getId());
        reassignmentOut.set(new Reassignment(from, to.getName()));
    }

    /** A moved claim that has a number takes the next number in the sequence it would be numbered in
     *  (its old number is never used again); a draft, having no number, gets none. */
    static void renumber(Claim claim, Sheet sheet, ClaimNumbering numbering) {
        if (claim.getNumber() != null) {
            claim.setNumber(numbering.next(sheet, ClaimResponse.dueBy(claim, sheet)));
        }
    }
}
