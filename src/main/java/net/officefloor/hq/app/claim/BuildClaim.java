package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a new claim to the person; a blank date takes the sheet's today. A claim whose due-by (the terms-th business day after its date, with the terms it gets) falls inside a closed
 *  period, or after the person's retirement date, is refused. */
public class BuildClaim {

    public void build(@Val ClaimInput input, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            PeriodRepository periods,
            net.officefloor.hq.app.rate.RateRepository rates, jakarta.servlet.http.HttpServletRequest http) throws InvalidClaimException {
        LocalDate dueBy = ClosedPeriods.dueByFor(person, sheet, input.dateOn(sheet));
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "added", dueBy);
        RetiredPeople.refuseIfAfterRetirement(person, input.dateOn(sheet));
        Corrections.refuseIfNotCorrecting(repository, sheet.getId(), person.getId(), input);
        Corrections.refuseIfOverRemaining(repository, sheet.getId(), person.getId(), input, null);
        ClaimRefs.refuseIfUsed(repository, sheet.getId(), input.ref(), null);
        Claim claim = new Claim(sheet.getId(), person.getId(), input.amount(), input.dateOn(sheet), input.note(),
                input.corrects());
        claim.setRef(input.ref());
        claim.setTags(input.tags());
        sheet.useTags(input.tags());
        claim.setDueBy(dueBy);
        claim.setDueTerms(ClosedPeriods.termsFor(person, sheet, input.dateOn(sheet)));
        claim.setLateEntry(ClosedPeriods.isLateEntry(periods, sheet.getId(), dueBy));
        claim.setCorrectsDate(Corrections.correctedDate(repository, sheet.getId(), person.getId(), input));
        ClaimLog.record(claim, sheet, person, rates, net.officefloor.hq.app.Audit.user(http));
        repository.save(claim);
    }
}
