package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Re-date an OPEN or PENDING claim; only a steward may. A new date after its person's retirement, a
 *  claim dated in a closed period or a new date inside one is refused, changing nothing. The due-by
 *  stays as it was fixed and a statement's binding stays; the claim's period follows the new date.
 *  While period numbering is on and the period changes, the claim takes the next number of its new
 *  period's sequence (its old number is never used again). */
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
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "re-dated", old);
        Period closed = Period.closedOn(periods.findBySheetIdOrderByFromAsc(sheet.getId()), date);
        if (closed != null) {
            throw new InvalidClaimException("A claim cannot be re-dated into the closed period " + closed.getName() + ".");
        }
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        if (person != null) {
            RetiredPeople.refuseIfAfterRetirement(person, date);
        }
        if (sheet.periodNumberingOn()) {
            List<Period> all = periods.findBySheetIdOrderByFromAsc(sheet.getId());
            Period before = all.stream().filter(p -> p.contains(old)).findFirst().orElse(null);
            Period after = all.stream().filter(p -> p.contains(date)).findFirst().orElse(null);
            if (!Objects.equals(before == null ? null : before.getId(), after == null ? null : after.getId())) {
                claim.setNumber(numbering.next(sheet, date));
            }
        }
        claim.setDate(date);
        repository.save(claim);
        fromOut.set(new RedatedFrom(old));
    }
}
