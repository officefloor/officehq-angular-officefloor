package net.officefloor.hq.app.period;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/periods/rollover: a steward rolls fiscal year FY&lt;yyyy&gt; over. The
 * next fiscal year's twelve monthly periods are made exactly as the fiscal year generator does
 * (each written as PERIOD_ADDED); then each person's open figure at the end of the old year's last
 * period (the due of their claims that count, belonging to a period of the old year, OPEN or PENDING
 * at that period's end) is added to their opening balance for the new year's first period (OPENING_SET),
 * and ROLLOVER fy=&lt;old FY&gt; periods=&lt;made&gt; is written. Rolling over a year already rolled over
 * (and not undone) carries nothing again. A year with no periods, anyone but a
 * steward, or a bad year is refused. After ROLLOVER, every period of the old year still open is
 * soft-closed in start-date order, each as a soft close would (PERIOD_SOFT_CLOSED).
 */
public class RolloverYear {

    private static final Pattern YEAR = Pattern.compile("\\d{4}");

    public void rollover(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            SheetStore sheets, PeriodStore store, PersonStore people, Rollup rollup, Audit audit,
            SettingsStore settings, PeriodCloser closer, ObjectResponse<RolledOver> response) throws InvalidPeriodException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (sheets.today(sheet) == null) throw new InvalidPeriodException("Load the sheet first.");
        if (settings.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidPeriodException("Only a steward can roll a year over.");
        String year = request.year() == null ? "" : request.year().trim();
        if (!YEAR.matcher(year).matches() || Integer.parseInt(year) < 1 || Integer.parseInt(year) >= 9999)
            throw new InvalidPeriodException("Enter a fiscal year as yyyy.");

        YearMonth oldFirst = YearMonth.of(Integer.parseInt(year), settings.fiscalStartMonth(sheet));
        String oldFrom = oldFirst.atDay(1).toString();
        String oldTo = oldFirst.plusMonths(11).atEndOfMonth().toString();
        List<Period> oldPeriods = store.list(sheet).stream()
                .filter(p -> p.from().compareTo(oldFrom) >= 0 && p.from().compareTo(oldTo) <= 0)
                .toList();
        if (oldPeriods.isEmpty())
            throw new InvalidPeriodException("FY" + year + " has no periods to roll over.");
        String end = oldPeriods.stream().map(Period::to).max(String::compareTo).orElseThrow();
        Map<Long, Long> open = rollup.openCentsByPersonAt(sheet, oldPeriods, end);

        YearMonth first = oldFirst.plusYears(1);
        boolean carried = store.rolledOver(sheet, "FY" + year);
        List<Period> made = store.generateMonths(sheet, first, first.plusMonths(11), user);
        long rolloverId = store.startRollover(sheet, "FY" + year, user, sheets.today(sheet));
        store.markRolloverPeriods(sheet, rolloverId, made);
        for (Period p : made)
            audit.change("PERIOD_ADDED", sheet, user, "period=" + p.name(), "from=" + p.from(), "to=" + p.to());

        Period target = store.on(sheet, first.atDay(1));
        if (target != null && !carried) {
            for (Person p : people.list(sheet)) {
                long cents = open.getOrDefault(p.id(), 0L);
                if (cents <= 0) continue;
                store.addRolloverOpening(sheet, target.name(), p.id(), cents, user, rolloverId);
                audit.change("OPENING_SET", sheet, user, "name=" + p.name(), "period=" + target.name(),
                        "amount=" + money(cents));
            }
        }
        audit.change("ROLLOVER", sheet, user, "fy=FY" + year, "periods=" + made.size());
        List<Period> stillOpen = store.list(sheet).stream()
                .filter(p -> p.from().compareTo(oldFrom) >= 0 && p.from().compareTo(oldTo) <= 0)
                .filter(p -> !p.closed() && !p.soft())
                .sorted(java.util.Comparator.comparing(Period::from))
                .toList();
        for (Period p : stillOpen) closer.softClose(sheet, p, user);
        response.send(new RolledOver(made.size(), store.list(sheet)));
    }

    private static String money(long cents) {
        return String.format("%d.%02d", cents / 100, cents % 100);
    }
}
