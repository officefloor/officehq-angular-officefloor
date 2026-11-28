package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward rolls fiscal year FY&lt;yyyy&gt; over: generates the next fiscal year's twelve monthly periods
 * exactly as the fiscal year generator does, then adds each person's open figure at the end of the old
 * year's last period (the due of their claims that count, whose due-by falls in a period of the old year,
 * OPEN or PENDING at that period's end) to their opening balance for the new year's first period, writing
 * OPENING_SET for each, then ROLLOVER fy=&lt;old FY&gt; periods=&lt;made&gt;. A year's open figures are carried
 * once: rolling it over again (until that rollover is undone) only generates missing periods. After ROLLOVER,
 * every period of the old year still open is soft-closed in start-date order, writing PERIOD_SOFT_CLOSED for each. A year not of four digits, a year
 * with no periods, or anyone but a steward is refused and writes nothing.
 */
public class Rollover {
    public void rollover(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            SheetRepository sheets, PeriodRepository periods, PersonRepository people, Rollup rollup, Audit audit,
            SettingRepository settings, RolloverLog log, ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String raw = request == null || request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) throw new InvalidSheetException("Enter the fiscal year as yyyy.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can roll the year over.");
        periods.lockSheet(id);
        int year = Integer.parseInt(raw);
        int startMonth = settings.fiscalStartMonth(id);

        List<LocalDate[]> old = new ArrayList<>();
        LocalDate lastEnd = null;
        for (PeriodResponse p : periods.list(id)) {
            LocalDate from = LocalDate.parse(p.from());
            if (ClaimRepository.fiscalYearOf(from, startMonth) != year) continue;
            LocalDate to = LocalDate.parse(p.to());
            old.add(new LocalDate[] { from, to });
            if (lastEnd == null || to.isAfter(lastEnd)) lastEnd = to;
        }
        if (old.isEmpty()) throw new InvalidSheetException("FY" + year + " has no periods.");

        // Each person's open figure at the end of the old year's last period, before anything is written.
        Map<Long, BigDecimal> open = rollup.carriedByPerson(id, lastEnd.plusDays(1), lastEnd, old);

        YearMonth first = YearMonth.of(year + 1, startMonth);
        List<PeriodResponse> made = GeneratePeriods.makeMonths(id, by, first, first.plusMonths(11), periods, audit);

        List<RolloverLog.Opening> added = new ArrayList<>();
        PeriodResponse opening = null;
        for (PeriodResponse p : periods.list(id))
            if (ClaimRepository.fiscalYearOf(LocalDate.parse(p.from()), startMonth) == year + 1) {
                opening = p;
                break;
            }
        // A year's open figures are carried once: rolling the same year over again carries nothing more.
        boolean carry = opening != null && !log.carried(id, year);
        if (carry) {
            for (PersonResponse person : people.list(id)) {
                BigDecimal amount = open.get(person.id());
                if (amount == null || amount.signum() == 0) continue;
                periods.addOpening(id, opening.name(), person.id(), amount);
                added.add(new RolloverLog.Opening(opening.name(), person.id(), amount));
                audit.record("OPENING_SET sheet=" + id + " by=" + by + " name=" + person.name() + " period="
                        + opening.name() + " amount=" + amount.setScale(2).toPlainString());
            }
        }
        // Kept as the sheet's last rollover, so its maker can undo it on this sheet-today.
        log.record(id, year, by, sheets.today(id), carry, made.stream().map(PeriodResponse::name).toList(), added);
        audit.record("ROLLOVER sheet=" + id + " by=" + by + " fy=FY" + year + " periods=" + made.size());
        // Then every period of the old year still open is soft-closed, in start-date order, as a soft close would.
        for (PeriodResponse p : periods.list(id)) {
            if (ClaimRepository.fiscalYearOf(LocalDate.parse(p.from()), startMonth) != year) continue;
            if (p.closed() || p.soft()) continue;
            PeriodCloser.softCloseNow(id, by, p, periods, rollup, audit);
        }
        // The whole period list, so the screen shows the new openings too.
        response.send(new GeneratePeriodsResponse(made.size(), periods.list(id)));
    }
}
