package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward re-dates an OPEN or PENDING claim. Its due-by stays as it was fixed and a figure bound by a statement
 * stays bound; its period follows the new date. While per-period numbering is on and the period changes, a
 * numbered claim takes the next number of its new period's sequence (its old number is never used again).
 * Refused, changing nothing, for a user who is not a steward, a claim in another status, a new date after the
 * person's retirement or inside a closed period (the claim's current date in a closed period is refused before).
 * The claim as it now is goes on.
 */
public class RedateClaim {
    public Claim apply(@Val ValidRedate body, @Val Claim claim, ClaimRepository repository, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, SheetRepository sheets, HttpServletRequest request)
            throws InvalidClaimStatusException, ClaimAfterRetirementException, ClaimInClosedPeriodException {
        String sheetId = claim.sheetId();
        if (!"steward".equals(settings.role(sheetId, AuditLine.user(request)))) {
            throw new InvalidClaimStatusException("Only a steward can re-date a claim.");
        }
        if (!claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only an OPEN or PENDING claim can be re-dated; this one is "
                    + claim.status() + ".");
        }
        LocalDate next = body.date();
        RetirementGuard.check(people.find(sheetId, claim.personId()), next);
        ClosedPeriodGuard.check(sheetId, next, periods);
        if (!repository.redate(claim, next)) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; it was not re-dated.");
        }
        Claim redated = claim.withDate(next);
        LocalDate from = settings.periodNumberingFrom(sheetId);
        if (claim.number() == null || from == null || sheets.today(sheetId).isBefore(from)) {
            return redated;
        }
        List<Period> all = periods.list(sheetId);
        Period was = containing(all, claim.date());
        Period now = containing(all, next);
        if (Objects.equals(was == null ? null : was.id(), now == null ? null : now.id())) {
            return redated;
        }
        String number = now == null
                ? repository.assignNextNumberIn(sheetId, claim.id(), "X", "X")
                : repository.assignNextNumberIn(sheetId, claim.id(), "P" + now.id(), now.name());
        return redated.withNumber(number);
    }

    private static Period containing(List<Period> periods, LocalDate date) {
        return periods.stream().filter(p -> p.contains(date)).findFirst().orElse(null);
    }
}
