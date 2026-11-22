package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Close an open period, fixing its due-total as it stands now: the due figures of the claims that
 * count dated in it (a claim without a figure adds nothing). Refused when it is missing or already closed.
 */
public class ClosePeriod {
    public void close(@Val PeriodClose change, PeriodRepository periods, ClaimRepository claims,
            PersonRepository people, RateRepository rates, SettingsRepository settings, SheetRepository sheets, Audit audit, Out<Period> periodOut)
            throws InvalidPeriodException {
        periods.lockSheet(change.sheetId());
        Period period = periods.find(change.sheetId(), change.name())
                .orElseThrow(() -> new InvalidPeriodException("No period named " + change.name() + " is on the sheet"));
        if (period.closed()) {
            throw new InvalidPeriodException("The period " + period.name() + " is already closed");
        }
        Map<Long, Person> personOf = new HashMap<>();
        Map<Long, Boolean> heldOf = new HashMap<>();
        for (Person p : people.list(change.sheetId())) {
            personOf.put(p.id(), p);
            heldOf.put(p.id(), p.held());
        }
        BigDecimal floor = settings.floor(change.sheetId());
        Dues.Late late = settings.late(change.sheetId(), sheets.find(change.sheetId()).orElseThrow().today());
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim c : claims.list(change.sheetId())) {
            Person person = personOf.get(c.personId());
            if (person == null || !Dues.countsLive(c, heldOf.get(c.personId())) || !period.contains(c.date())) {
                continue;
            }
            BigDecimal due = Dues.due(c, rates.findOn(change.sheetId(), person.gradeOn(c.date()), c.date()).orElse(null), floor, late);
            if (due != null) {
                total = total.add(due);
            }
        }
        if (!periods.close(change.sheetId(), period.name(), total)) {
            throw new InvalidPeriodException("The period " + period.name() + " is already closed");
        }
        Period closed = periods.find(change.sheetId(), period.name()).orElseThrow();
        audit.record("PERIOD_CLOSED sheet=" + change.sheetId() + " by=" + change.user()
                + " period=" + closed.name() + " total=" + closed.closedTotal().toPlainString());
        periodOut.set(closed);
    }
}
