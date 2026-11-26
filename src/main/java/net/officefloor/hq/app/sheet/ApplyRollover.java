package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Rolls a fiscal year over (a steward only; the old year must have periods): makes the next fiscal year's twelve
 * periods exactly as the fiscal year generator does, then adds each person's open figure at the end of the old year's
 * last period (the due of their counting claims belonging to a period of the old year, OPEN or PENDING at that
 * period's end) to their opening for the new year's first period (writing OPENING_SET), then writes ROLLOVER, then soft-closes
 * every still-open period of the old year in start-date order (writing PERIOD_SOFT_CLOSED for each). What
 * it made and added is kept as the sheet's last rollover, so it can be undone the same sheet-today.
 */
public class ApplyRollover {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRollover request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePeriodsResult> result) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPeriodException("Only a steward may roll the year over");
        }
        int start = repository.fiscalStartMonth(id);
        String oldFy = "FY" + request.year();
        List<SheetRepository.StoredPeriod> old = repository.periods(id).stream()
                .filter(p -> oldFy.equals(FiscalYear.nameOf(p.from(), start))).toList();
        if (old.isEmpty()) {
            throw new InvalidPeriodException("No periods in " + oldFy + " to roll over");
        }
        Set<String> oldNames = old.stream().map(SheetRepository.StoredPeriod::name).collect(Collectors.toSet());
        SheetRepository.StoredPeriod last = old.stream()
                .max((a, b) -> a.to().compareTo(b.to())).orElseThrow();

        // the open figures, worked out before the new periods are made
        Sheet before = repository.find(id);
        Map<Long, ClaimStatus> atEnd = repository.statusesOn(id, last.to());
        Map<Long, BigDecimal> open = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (Person person : before.people()) {
            BigDecimal sum = BigDecimal.ZERO.setScale(2);
            for (Claim c : person.claims()) {
                ClaimStatus status = atEnd.get(c.id());
                if (c.counting() && c.period() != null && oldNames.contains(c.period()) && status != null
                        && status.live() && !SheetRepository.NA.equals(c.due())) {
                    sum = sum.add(new BigDecimal(c.due()));
                }
            }
            open.put(person.id(), sum);
            names.put(person.id(), person.name());
        }

        int next = request.year() + 1;
        List<String> madeNames = new java.util.ArrayList<>();
        int made = ApplyGeneratePeriods.generate(id, FiscalYear.firstDay(next, start), FiscalYear.lastDay(next, start),
                user, audit, repository, madeNames);
        Map<String, Map<Long, BigDecimal>> added = new LinkedHashMap<>();
        String newFy = "FY" + next;
        SheetRepository.StoredPeriod first = repository.periods(id).stream()
                .filter(p -> newFy.equals(FiscalYear.nameOf(p.from(), start)))
                .min((a, b) -> a.from().compareTo(b.from())).orElse(null);
        if (first != null && madeNames.contains(first.name())) {
            for (Map.Entry<Long, BigDecimal> e : open.entrySet()) {
                if (e.getValue().signum() != 0) {
                    repository.addOpening(id, e.getKey(), first.name(), e.getValue());
                    added.computeIfAbsent(first.name(), k -> new LinkedHashMap<>()).put(e.getKey(), e.getValue());
                    audit.openingSet(id, user, names.get(e.getKey()), first.name(), e.getValue());
                }
            }
        }
        repository.saveLastRollover(id, by, repository.today(id), oldFy, madeNames, added);
        audit.rollover(id, user, oldFy, made);
        // then every still-open period of the old year is soft-closed, in start-date order, as a soft close would
        Sheet afterRoll = repository.find(id);
        List<Period> toClose = afterRoll.periods().stream().filter(p -> oldNames.contains(p.name()) && !p.closed())
                .sorted((a, b) -> a.from().compareTo(b.from())).toList();
        for (Period p : toClose) {
            Sheet current = repository.find(id);
            Period now = current.periods().stream().filter(q -> q.name().equals(p.name())).findFirst().orElseThrow();
            repository.closePeriod(id, now.name(), new BigDecimal(now.dueTotal()), current.people(), true);
            audit.periodSoftClosed(id, user, now.name(), now.dueTotal());
        }
        result.set(new GeneratePeriodsResult(repository.find(id), made));
    }
}
