package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetResponse;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Check a rollover and work out what it carries, before anything is written: only a steward rolls a
 *  year over, and the old fiscal year must have periods. Each person's open figure is the due (as shown
 *  now, skipping n/a) of their claims that count belonging to a period of the old year, that were OPEN or
 *  PENDING by their status log at the end of the old year's last period. */
public class PlanRollover {

    public void plan(@Val RolloverYear old, @Val Sheet sheet, SheetRoleRepository roles, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            HttpServletRequest http, Out<RolloverOpenings> openingsOut) throws InvalidPeriodException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidPeriodException("Only a steward can roll the year over.");
        }
        List<Period> onSheet = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        List<Period> ofYear = onSheet.stream().filter(p -> old.name().equals(sheet.fiscalYearOf(p.getFrom())))
                .toList();
        if (ofYear.isEmpty()) {
            throw new InvalidPeriodException(old.name() + " has no periods to roll over.");
        }
        Period last = ofYear.stream().max(Comparator.comparing(Period::getTo)).orElseThrow();
        Set<String> names = ofYear.stream().map(Period::getName).collect(Collectors.toSet());
        SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), onSheet);
        List<RolloverOpenings.Opening> openings = new ArrayList<>();
        for (PersonResponse person : shown.people()) {
            BigDecimal open = BigDecimal.ZERO.setScale(2);
            for (ClaimResponse c : person.claims()) {
                if (!names.contains(c.period()) || "n/a".equals(c.due())
                        || !person.countsAsOf(c, last.getTo(), sheet.getToday())) {
                    continue;
                }
                ClaimStatus s = PersonResponse.statusAsOf(c, last.getTo());
                if (s != null && s.isOpen()) {
                    open = open.add(new BigDecimal(c.due()));
                }
            }
            if (open.signum() > 0) {
                openings.add(new RolloverOpenings.Opening(person.id(), person.name(), open.setScale(2)));
            }
        }
        openingsOut.set(new RolloverOpenings(openings));
    }
}
