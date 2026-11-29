package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated claim to the person; a claim with no date is dated the sheet's entry date (its today when none is set). */
public class AddClaim {
    public void add(@PathVariable("personId") String personId, @Val ValidClaim request,
            ClaimRepository repository, net.officefloor.hq.app.period.PeriodRepository periods,
            Out<Claim> claim) throws InvalidClaimException {
        long person = ClaimIds.parse(personId, "That person is not on this sheet.");
        if (!repository.personOnSheet(request.sheetId(), person)) {
            throw new InvalidClaimException("That person is not on this sheet.");
        }
        var date = request.date() != null ? request.date() : repository.entryDate(request.sheetId());
        ClosedPeriods.refuse(periods, request.sheetId(), repository.dueByOf(request.sheetId(), person, date));
        RetiredPeople.refuse(repository, request.sheetId(), person, date);
        Corrections.refuse(repository, request.sheetId(), person, request.amount(), request.corrects());
        References.refuse(repository, request.sheetId(), request.ref(), null);
        Claim added = repository.insert(request.sheetId(), person, request.amount(), date, request.note(),
                request.user(), request.corrects(), request.ref(), request.tags());
        repository.log(added, request.user());
        claim.set(added);
    }
}
