package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/rollover: roll a fiscal year over. Refused when the old year has no periods.
 * Each person's open figure at the end of the old year's last period (the dues of their counted claims that
 * belong, by due-by, to a period of the old year and were OPEN or PENDING at that period's end) is worked out;
 * the next fiscal year's twelve monthly periods are generated as the fiscal year generator does; each non-zero
 * open figure is added to the person's opening figure for the new year's first period (audited OPENING_SET);
 * then ROLLOVER fy=FY&lt;old&gt; periods=&lt;made&gt; is audited. Rolling over again the fiscal year the sheet's last
 * rollover rolled over (not undone) sets no openings a second time. The rollover is remembered as the sheet's
 * last, so its steward can undo it on the same sheet-today (see UndoRollover). Lastly every period of the old
 * year still open is soft-closed, in start-date order, as a soft close would (audited PERIOD_SOFT_CLOSED).
 */
public class RolloverYear {
    public void rollover(@PathVariable("sheetId") String sheetId, @Val RolloverFields fields, PeriodStore store,
            ClaimStore claims, PersonStore people, PeriodCloser closer,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<RolloverResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        store.lockSheet(sheet);
        String oldFrom = fields.old().from().toString();
        String oldTo = fields.old().to().toString();
        List<Period> oldPeriods = new ArrayList<>();
        for (Period p : store.list(sheet)) {
            if (p.from().compareTo(oldTo) <= 0 && p.to().compareTo(oldFrom) >= 0) {
                oldPeriods.add(p);
            }
        }
        if (oldPeriods.isEmpty()) {
            throw new InvalidSheetRequestException("FY" + fields.year() + " has no periods to roll over.");
        }
        Period last = oldPeriods.get(0);
        for (Period p : oldPeriods) {
            if (p.to().compareTo(last.to()) > 0) {
                last = p;
            }
        }
        String end = last.to();

        // each person's open figure at the end of the old year's last period
        Map<Long, Person> onSheet = new LinkedHashMap<>();
        for (Person p : people.list(sheet)) {
            onSheet.put(p.id(), p);
        }
        Map<Long, BigDecimal> open = new HashMap<>();
        String today = claims.today(sheet).toString();
        for (Claim c : claims.list(sheet)) {
            Person person = onSheet.get(c.personId());
            if (person == null || !belongs(c, oldPeriods)) {
                continue;
            }
            if (!ClaimStatus.open(ClaimStatus.statusAt(c, end)) || !ClaimStatus.countsAtEnd(c, person, today, end)) {
                continue;
            }
            BigDecimal figure = claims.shown(sheet, c);
            if (figure != null) {
                open.merge(c.personId(), figure, BigDecimal::add);
            }
        }

        // the next fiscal year's periods, as the fiscal year generator makes them
        List<Period> made = new ArrayList<>();
        YearMonth lastMonth = YearMonth.from(fields.next().to());
        for (YearMonth m = YearMonth.from(fields.next().from()); !m.isAfter(lastMonth); m = m.plusMonths(1)) {
            PeriodFields month = new PeriodFields(m.toString(), m.atDay(1), m.atEndOfMonth());
            if (store.clashes(sheet, month) != null) {
                continue;
            }
            Period added = store.insert(sheet, month);
            audit.record("PERIOD_ADDED sheet=" + sheet + " by=" + by + " period=" + added.name()
                    + " from=" + added.from() + " to=" + added.to());
            made.add(added);
        }

        // the new year's first period takes the open figures as openings
        String newFrom = fields.next().from().toString();
        String newTo = fields.next().to().toString();
        Period first = null;
        for (Period p : store.list(sheet)) {
            if (p.from().compareTo(newTo) <= 0 && p.to().compareTo(newFrom) >= 0
                    && (first == null || p.from().compareTo(first.from()) < 0)) {
                first = p;
            }
        }
        // a fiscal year already rolled over (and not undone) carries no openings a second time
        PeriodStore.LastRollover previous = store.lastRollover(sheet);
        boolean again = previous != null && previous.fy() == fields.year();
        List<PeriodStore.RolloverOpening> added = new ArrayList<>();
        if (first != null && !again) {
            for (Person person : onSheet.values()) {
                BigDecimal amount = open.get(person.id());
                if (amount == null || amount.signum() == 0) {
                    continue;
                }
                amount = amount.setScale(2);
                boolean created = store.addOpening(sheet, first.name(), person.id(), amount);
                added.add(new PeriodStore.RolloverOpening(first.name(), person.id(), amount, created));
                audit.record("OPENING_SET sheet=" + sheet + " by=" + by + " name=" + person.name() + " period="
                        + first.name() + " amount=" + amount.toPlainString());
            }
        }
        store.rememberRollover(sheet, new PeriodStore.LastRollover(by, claims.today(sheet), fields.year(),
                made.stream().map(Period::name).toList(), added));
        audit.record("ROLLOVER sheet=" + sheet + " by=" + by + " fy=FY" + fields.year() + " periods=" + made.size());

        // every period of the old year still open is soft-closed, in start-date order, as a soft close would
        List<Period> stillOpen = new ArrayList<>();
        for (Period p : oldPeriods) {
            if (!p.closed()) {
                stillOpen.add(p);
            }
        }
        stillOpen.sort(java.util.Comparator.comparing(Period::from));
        for (Period p : stillOpen) {
            Period closed = closer.close(sheet, store.lockForClose(sheet, p.name(), true), true);
            audit.record("PERIOD_SOFT_CLOSED sheet=" + sheet + " by=" + by + " period=" + closed.name()
                    + " total=" + closed.closedTotal());
        }
        response.send(new RolloverResult(made.size(), made));
    }

    /** Whether the claim belongs (by its due-by) to one of the given periods. */
    private static boolean belongs(Claim c, List<Period> periods) {
        for (Period p : periods) {
            if (p.from().compareTo(c.dueBy()) <= 0 && p.to().compareTo(c.dueBy()) >= 0) {
                return true;
            }
        }
        return false;
    }
}
