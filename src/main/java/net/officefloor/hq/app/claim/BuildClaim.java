package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a new claim to the person; a blank date takes the sheet's today. A date inside a closed
 *  period, or after the person's retirement date, is refused. */
public class BuildClaim {

    public void build(@Val ClaimInput input, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            PeriodRepository periods,
            net.officefloor.hq.app.rate.RateRepository rates, jakarta.servlet.http.HttpServletRequest http) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "added", input.dateOn(sheet));
        RetiredPeople.refuseIfAfterRetirement(person, input.dateOn(sheet));
        Corrections.refuseIfNotCorrecting(repository, sheet.getId(), person.getId(), input);
        Claim claim = new Claim(sheet.getId(), person.getId(), input.amount(), input.dateOn(sheet), input.note(),
                input.corrects());
        LocalDate date = input.dateOn(sheet);
        claim.setDueBy(date.plusDays(person.termsOn(sheet, date)));
        claim.setLateEntry(ClosedPeriods.isLateEntry(periods, sheet.getId(), date));
        claim.setCorrectsDate(Corrections.correctedDate(repository, sheet.getId(), person.getId(), input));
        ClaimLog.record(claim, sheet, person, rates, net.officefloor.hq.app.Audit.user(http));
        repository.save(claim);
    }
}
