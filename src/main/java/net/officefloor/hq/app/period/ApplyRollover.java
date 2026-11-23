package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Once the new fiscal year's periods are made, add each person's open figure at the end of the old year's last period
 * (the due of their counting claims belonging to a period of the old year, OPEN or PENDING at that period's end) to
 * their opening for the new year's first period, one OPENING_SET each (only when the rollover made periods: a repeat
 * that makes none carries nothing again); then record the ROLLOVER and log it so it can be undone; then soft-close every
 * period of the old year still open, in start-date order, as a soft close would (PERIOD_SOFT_CLOSED).
 */
public class ApplyRollover {
    public void apply(@Val Rollover rollover, @Val PeriodGenerated generated, PeriodRepository periods,
            ClaimRepository claims, PersonRepository people, RateRepository rates, SettingsRepository settings,
            SheetRepository sheets, RolloverLogRepository log, PeriodCloser closer, Audit audit) {
        List<RolloverRecord.Opening> added = new java.util.ArrayList<>();
        String sheetId = rollover.sheetId();
        List<Period> all = periods.list(sheetId);
        List<Period> old = all.stream()
                .filter(p -> !p.from().isBefore(rollover.oldFrom()) && !p.to().isAfter(rollover.oldTo())).toList();
        Period first = all.stream()
                .filter(p -> !p.from().isBefore(rollover.newFrom()) && !p.to().isAfter(rollover.newTo()))
                .min(Comparator.comparing(Period::from).thenComparing(Period::name)).orElse(null);
        if (generated.made() > 0 && first != null && !old.isEmpty()) {
            LocalDate end = old.stream().map(Period::to).max(Comparator.naturalOrder()).orElseThrow();
            LocalDate today = sheets.find(sheetId).orElseThrow().today();
            var floor = settings.floor(sheetId);
            Dues.Late late = settings.late(sheetId, today);
            Map<Long, Person> personOf = new LinkedHashMap<>();
            Map<Long, BigDecimal> open = new LinkedHashMap<>();
            for (Person p : people.list(sheetId)) {
                personOf.put(p.id(), p);
                open.put(p.id(), BigDecimal.ZERO.setScale(2));
            }
            for (Claim c : claims.list(sheetId)) {
                Person person = personOf.get(c.personId());
                if (person == null || old.stream().noneMatch(p -> p.contains(c.periodDate()))) {
                    continue;
                }
                ClaimStatus status = Dues.statusAsOf(c, end);
                if (status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
                    continue;
                }
                if (!Dues.countsAsOf(c, end, person.leftOutLive(today))) {
                    continue;
                }
                BigDecimal due = Dues.due(c, rates.findOn(sheetId, person.gradeOn(c.date()), c.date(), c.id()).orElse(null),
                        floor, late);
                if (due != null) {
                    open.merge(person.id(), due, BigDecimal::add);
                }
            }
            for (Map.Entry<Long, BigDecimal> e : open.entrySet()) {
                if (e.getValue().signum() == 0) {
                    continue;
                }
                BigDecimal amount = e.getValue().setScale(2);
                periods.addOpening(sheetId, first.name(), e.getKey(), amount);
                added.add(new RolloverRecord.Opening(first.name(), e.getKey(), amount));
                audit.record("OPENING_SET sheet=" + sheetId + " by=" + rollover.user() + " name="
                        + personOf.get(e.getKey()).name() + " period=" + first.name() + " amount=" + amount.toPlainString());
            }
        }
        audit.record("ROLLOVER sheet=" + sheetId + " by=" + rollover.user() + " fy=FY" + rollover.year()
                + " periods=" + generated.made());
        log.record(sheetId, "FY" + rollover.year(), rollover.user(), sheets.find(sheetId).orElseThrow().today(),
                generated.periods().stream().map(PeriodResponse::name).toList(), added);
        // Every period of the old year still open is soft-closed, in start-date order, as a soft close would.
        List<Period> stillOpen = periods.list(sheetId).stream()
                .filter(p -> !p.from().isBefore(rollover.oldFrom()) && !p.to().isAfter(rollover.oldTo()))
                .filter(p -> !p.closed() && !p.soft())
                .sorted(Comparator.comparing(Period::from).thenComparing(Period::name)).toList();
        for (Period p : stillOpen) {
            try {
                closer.softClose(sheetId, rollover.user(), p.name());
            } catch (InvalidPeriodException refused) {
                // a soft close by hand would be refused too: it stays open
            }
        }
    }
}
