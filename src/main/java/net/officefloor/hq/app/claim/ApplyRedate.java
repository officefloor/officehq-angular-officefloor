package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Re-date an OPEN or PENDING claim; only a steward may. A new date after its person's retirement, or a
 *  claim whose due-by falls in a closed period, is refused, changing nothing. The due-by stays as it
 *  was fixed and a statement's binding stays; so the claim's period (the one containing its due-by)
 *  and its number stay too. */
public class ApplyRedate {

    public void apply(@Val Redating redating, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, PeriodRepository periods, SheetRoleRepository roles, ClaimNumbering numbering,
            HttpServletRequest http, Out<RedatedFrom> fromOut) throws InvalidClaimException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidClaimException("Only a steward can re-date a claim.");
        }
        ClaimStatus status = claim.getStatus();
        if (status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be re-dated; this one is " + status + ".");
        }
        LocalDate old = claim.getDate();
        LocalDate date = redating.date();
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "re-dated", ClaimResponse.dueBy(claim, sheet));
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        if (person != null) {
            RetiredPeople.refuseIfAfterRetirement(person, date);
        }
        claim.setDate(date);
        repository.save(claim);
        fromOut.set(new RedatedFrom(old));
    }
}
