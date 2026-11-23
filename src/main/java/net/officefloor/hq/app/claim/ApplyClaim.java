package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Change a draft claim's amount, date and note; a blank date takes the sheet's today. Only a DRAFT can be
 *  edited (to change an open claim, void it and add a new one). A claim whose due-by (as fixed at creation,
 *  which an edit leaves as it is) falls inside a closed period, a new date after its person's retirement date, or one another user's open editor locks, is
 *  refused. A saved edit releases the editor's lock on the claim and
 *  records its user as the claim's last editor (who then cannot settle or approve it). */
public class ApplyClaim {

    public void apply(@Val ClaimInput input, @Val Sheet sheet, @Val Claim claim, ClaimRepository repository,
            PeriodRepository periods, PersonRepository people, HttpServletRequest http) throws InvalidClaimException {
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a draft claim can be edited; void it and add a new one.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", ClaimResponse.dueBy(claim, sheet));
        if (claim.isLockedByOther(Audit.user(http))) {
            throw new InvalidClaimException("The claim is being edited by " + claim.getLockedBy() + ".");
        }
        if (claim.hasLines() && input.amount().compareTo(claim.getAmount()) != 0) {
            throw new InvalidClaimException("The claim's amount is the sum of its lines; it cannot be typed.");
        }
        var person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        if (person != null) {
            RetiredPeople.refuseIfAfterRetirement(person, input.dateOn(sheet));
        }
        Corrections.refuseIfNotCorrecting(repository, sheet.getId(), claim.getPersonId(), input);
        Corrections.refuseIfOverRemaining(repository, sheet.getId(), claim.getPersonId(), input, claim.getId());
        ClaimRefs.refuseIfUsed(repository, sheet.getId(), input.ref(), claim.getId());
        claim.setAmount(input.amount());
        claim.setCorrects(input.corrects());
        claim.setCorrectsDate(Corrections.correctedDate(repository, sheet.getId(), claim.getPersonId(), input));
        claim.setDate(input.dateOn(sheet));
        claim.setNote(input.note());
        claim.setRef(input.ref());
        claim.setTags(input.tags());
        sheet.useTags(input.tags());
        claim.setEditedBy(Audit.user(http));
        claim.setLockedBy(null);
        repository.save(claim);
    }
}
