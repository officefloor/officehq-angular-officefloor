package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Move a DRAFT, OPEN or PENDING claim to another person on the sheet. Only a steward moves a claim;
 *  a SETTLED or VOID claim cannot move, nor a correction (it corrects a claim of its own person), nor
 *  a claim dated in a closed period or after its new person's retirement. The claim keeps its number
 *  and date, loses any figure a statement bound it to (live again until its new person's next
 *  statement) and is listed as its new person's newest claim. */
public class ApplyReassign {

    public void apply(@Val ReassignTarget target, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, SheetRoleRepository roles, PeriodRepository periods, HttpServletRequest http,
            Out<Reassignment> reassignmentOut) throws InvalidClaimException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new InvalidClaimException("Only a steward can move a claim to another person.");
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
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "moved", claim.getDate());
        RetiredPeople.refuseIfAfterRetirement(to, claim.getDate());
        String from = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        claim.setPersonId(to.getId());
        claim.unbind();
        repository.save(claim);
        repository.relist(claim.getId());
        reassignmentOut.set(new Reassignment(from, to.getName()));
    }
}
