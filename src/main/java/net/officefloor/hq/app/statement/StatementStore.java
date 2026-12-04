package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.stereotype.Service;

/**
 * Takes a person's statement: records their due-total now and binds each claim of theirs that counts
 * to the due it shows now, late charge included; every other claim of theirs is unbound (live again).
 */
@Service
public class StatementStore {

    static final String NO_PERSON = "No such person on this sheet.";

    /** A statement taken: the result to show, its due-total (null = n/a) and how many claims it bound. */
    public record Taken(StatementResult result, BigDecimal dueTotal, int claims) {
    }

    private final PersonStore people;
    private final ClaimStore claims;
    private final SheetStore sheets;
    private final SettingsStore settings;
    private final AsOfStore history;
    private final net.officefloor.hq.app.pool.PoolStore pools;
    private final org.springframework.beans.factory.ObjectProvider<net.officefloor.hq.app.rollup.Rollup> rollup;

    public StatementStore(PersonStore people, ClaimStore claims, SheetStore sheets, SettingsStore settings,
            AsOfStore history, net.officefloor.hq.app.pool.PoolStore pools,
            org.springframework.beans.factory.ObjectProvider<net.officefloor.hq.app.rollup.Rollup> rollup) {
        this.rollup = rollup;
        this.history = history;
        this.pools = pools;
        this.settings = settings;
        this.people = people;
        this.claims = claims;
        this.sheets = sheets;
    }

    public Taken take(String sheetId, long personId) throws InvalidSheetRequestException {
        Person person = people.lockForStatement(sheetId, personId);
        if (person == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        LocalDate today = sheets.today(sheetId);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean anyFigure = false;
        int counted = 0;
        LocalDate latest = today; // the date of their latest claim that counts: the cap in force on it applies
        boolean anyCounted = false;
        for (Claim c : claims.listOfPerson(sheetId, personId)) {
            if (ClaimStatus.counts(c, person, today.toString())) {
                LocalDate d = LocalDate.parse(c.date());
                if (!anyCounted || d.isAfter(latest)) {
                    latest = d;
                }
                anyCounted = true;
                // the statement binds the due as shown now, late charge included (a bound one stays as it is)
                BigDecimal shown = claims.shown(sheetId, c);
                if (shown != null) {
                    total = total.add(shown);
                    anyFigure = true;
                }
                claims.bind(sheetId, c.id(), true, shown);
                counted++;
            } else {
                claims.bind(sheetId, c.id(), false, null);
            }
        }
        // a share's part moves from the claim's own person to its holder, as in the live due-total
        BigDecimal part = rollup.getObject().sharePart(sheetId, personId);
        if (part.signum() != 0) {
            total = total.add(part);
            anyFigure = true;
        }
        // n/a when the grade in force today has no rate today and no counted claim has a figure
        BigDecimal dueTotal = anyFigure || claims.hasRate(sheetId, personId, today)
                ? SettingsStore.capped(total, settings.cap(sheetId, latest), cutTotal(sheetId, personId, today))
                : null; // at most the cap less their cut total
        Person now = people.recordStatement(sheetId, person, dueTotal, today);
        return new Taken(new StatementResult(now, claims.listOfPerson(sheetId, personId)), dueTotal, counted);
    }

    /** The person's cut total (two decimals) across the sheet's pools on the date: the cap covers it with their due-total. */
    private BigDecimal cutTotal(String sheetId, long personId, LocalDate on) {
        return net.officefloor.hq.app.pool.PoolCuts.personCuts(pools.list(sheetId), settings.pot(sheetId),
                people.list(sheetId), on.toString()).getOrDefault(personId, BigDecimal.ZERO.setScale(2));
    }

    private static final java.util.regex.Pattern LOG_LINE =
            java.util.regex.Pattern.compile("^(\\S+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=(\\S*)$");

    /**
     * Take a person's statement as of a date on or before the sheet's today: it binds the claims of theirs
     * that counted at the end of that date to their figures as they stood then (every change made while the
     * sheet's today was on or before that date counts, every later change does not; the date stands in for
     * the sheet's today in every figure), and leaves every other claim of theirs unstated. Refused, writing
     * nothing, for a date after the sheet's today or one before the person was on the sheet.
     */
    public Taken takeAsOf(String sheetId, long personId, LocalDate asOf) throws InvalidSheetRequestException {
        Person person = people.lockForStatement(sheetId, personId);
        if (person == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        LocalDate today = sheets.today(sheetId);
        if (asOf.isAfter(today)) {
            throw new InvalidSheetRequestException(
                    "A statement cannot be taken as of a date after the sheet's today (" + today + ").");
        }
        AsOfStore.PersonThen then = history.person(sheetId, personId, asOf);
        if (then == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        if (!then.existed(asOf)) {
            throw new InvalidSheetRequestException(person.name() + " was not on the sheet on " + asOf + ".");
        }
        LocalDate lastMade = history.lastStatementMadeOn(sheetId, personId);
        boolean bindingThen = lastMade != null && !lastMade.isAfter(asOf);
        SettingsStore.History floors = history.setting(sheetId, SettingsStore.FLOOR, asOf);
        SettingsStore.History latePcts = history.setting(sheetId, SettingsStore.LATE_PCT, asOf);
        java.util.function.Function<LocalDate, BigDecimal> latePct =
                d -> latePcts.decimalOn(d, SettingsStore.DEFAULT_LATE_PCT);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean anyFigure = false;
        int counted = 0;
        LocalDate latest = null; // the date of their latest claim that counts: the cap in force on it applies
        List<long[]> unbind = new java.util.ArrayList<>();
        List<Object[]> bind = new java.util.ArrayList<>();
        for (Claim c : claims.listOfPerson(sheetId, personId)) {
            String status = null;
            String settledDue = null;
            for (String line : c.log()) {
                java.util.regex.Matcher m = LOG_LINE.matcher(line);
                if (m.matches() && m.group(2).compareTo(asOf.toString()) <= 0) {
                    status = m.group(1);
                    settledDue = m.group(3);
                }
            }
            if (c.log().isEmpty()) {
                status = c.status();
                settledDue = c.due();
            }
            boolean bound = bindingThen && c.stated();
            boolean counts = status != null
                    && !(!bound && ClaimStatus.OPEN.equals(status) && c.deferredUntil() != null
                            && c.deferredUntil().compareTo(asOf.toString()) > 0)
                    && ClaimStatus.counts(status, then.heldOn(c.date(), asOf) && !bound);
            if (!counts) {
                unbind.add(new long[] { c.id() });
                continue;
            }
            LocalDate date = LocalDate.parse(c.date());
            if (latest == null || date.isAfter(latest)) {
                latest = date;
            }
            BigDecimal figure;
            BigDecimal shown;
            if (ClaimStatus.SETTLED.equals(status)) {
                figure = settledDue == null || "n/a".equals(settledDue) ? null : new BigDecimal(settledDue);
                shown = figure;
            } else if (bound) {
                // a bound due stays as it was shown, late charge included
                figure = c.statedDue() == null ? null : new BigDecimal(c.statedDue());
                shown = figure;
            } else {
                figure = claims.figureAt(sheetId, c,
                        history.rateOn(sheetId, history.gradeOn(sheetId, personId, date, asOf), date, asOf, c.addedSeq()));
                shown = claims.shownOn(sheetId, c, status, figure, asOf, latePct,
                        floors.decimalOn(date, SettingsStore.DEFAULT_FLOOR));
            }
            if (shown != null) {
                total = total.add(shown);
                anyFigure = true;
            }
            bind.add(new Object[] { c.id(), shown }); // bound as shown, late charge included
            counted++;
        }
        for (long[] u : unbind) {
            claims.bind(sheetId, u[0], false, null);
        }
        for (Object[] b : bind) {
            claims.bind(sheetId, (Long) b[0], true, (BigDecimal) b[1]);
        }
        boolean hasRate = history.rateOn(sheetId, history.gradeOn(sheetId, personId, asOf, asOf), asOf, asOf, Long.MAX_VALUE) != null;
        BigDecimal cap = history.setting(sheetId, SettingsStore.CAP, asOf).decimalOn(latest == null ? asOf : latest, null);
        BigDecimal dueTotal = anyFigure || hasRate ? SettingsStore.capped(total, cap, cutTotal(sheetId, personId, asOf)) : null;
        Person now = people.recordStatement(sheetId, person, dueTotal, asOf, today);
        return new Taken(new StatementResult(now, claims.listOfPerson(sheetId, personId)), dueTotal, counted);
    }

    /** A statement cancelled: the result to show and the cancelled statement's due-total (null = n/a). */
    public record Cancelled(StatementResult result, BigDecimal dueTotal) {
    }

    /**
     * Cancel the person's last statement: the claims it bound become live again (a figure bound by a
     * statement before it is not restored), and the person shows the statement before it (or none).
     * Refused, writing nothing, when the person has no statement.
     */
    public Cancelled cancel(String sheetId, long personId) throws InvalidSheetRequestException {
        Person person = people.lockForStatement(sheetId, personId);
        if (person == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        if (person.statementCount() <= 0) {
            throw new InvalidSheetRequestException(person.name() + " has no statement to cancel.");
        }
        BigDecimal dueTotal = person.statedTotal() == null ? null : new BigDecimal(person.statedTotal());
        claims.unbindPerson(sheetId, personId);
        Person now = people.cancelStatement(sheetId, person);
        return new Cancelled(new StatementResult(now, claims.listOfPerson(sheetId, personId)), dueTotal);
    }
}
