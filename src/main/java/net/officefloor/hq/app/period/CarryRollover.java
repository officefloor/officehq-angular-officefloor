package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonHold;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Carries each person's open figure at the end of the old year's last period into the new year's first period:
 * the due of the person's claims that count, belonging to a period of the old year, still OPEN or PENDING at
 * the end of the old year's last period (by the status log). A non-zero figure is added to the person's
 * opening balance for the new year's first period (OPENING_SET) when this rollover made that period (so a
 * repeated rollover carries nothing twice); then ROLLOVER is recorded; then every period of the old year
 * still open is soft-closed, in start-date order, as a soft close would (PERIOD_SOFT_CLOSED).
 */
public class CarryRollover {
    public void carry(@Val ValidRollover request, @Val GeneratedPeriods made, PeriodRepository repository,
            ClaimRepository claims, PersonRepository people, RolloverRepository rollovers,
            net.officefloor.hq.app.pool.PoolRepository pools, Audit audit) throws InvalidPeriodException {
        String id = request.sheetId();
        List<RolloverRecord.Opening> set = new java.util.ArrayList<>();
        List<Period> all = repository.list(id);
        Period first = all.stream()
                .filter(p -> !p.from().isBefore(request.newFrom()) && !p.from().isAfter(request.newTo()))
                .min(java.util.Comparator.comparing(Period::from).thenComparing(Period::to)).orElse(null);
        if (first != null && made.periods().stream().anyMatch(p -> p.id() == first.id())) {
            Period last = request.oldPeriods().get(request.oldPeriods().size() - 1);
            java.util.Set<Long> oldIds = new java.util.HashSet<>();
            for (Period p : request.oldPeriods()) oldIds.add(p.id());
            var today = claims.today(id);
            Map<Long, List<PersonHold>> holds = new LinkedHashMap<>();
            Map<Long, Person> byId = new LinkedHashMap<>();
            Map<Long, BigDecimal> open = new LinkedHashMap<>();
            for (Person person : people.list(id)) {
                holds.put(person.id(), person.liveHolds(today));
                byId.put(person.id(), person);
                open.put(person.id(), BigDecimal.ZERO.setScale(2));
            }
            var asOf = claims.statusesAsOf(id, last.to());
            for (Claim claim : claims.list(id)) {
                if (!open.containsKey(claim.personId())) continue;
                Period own = null;
                for (Period p : all) {
                    if (!claim.dueBy().isBefore(p.from()) && !claim.dueBy().isAfter(p.to())) {
                        own = p;
                        break;
                    }
                }
                if (own == null || !oldIds.contains(own.id())) continue;
                var status = asOf.containsKey(claim.id()) ? asOf.get(claim.id()) : claim.status();
                if (status == null || !status.isOpen()
                        || !claim.countsAsOf(status, holds.getOrDefault(claim.personId(), List.of()), today)) {
                    continue;
                }
                BigDecimal figure = claims.due(claim);
                if (figure != null) open.merge(claim.personId(), figure, BigDecimal::add);
            }
            for (var e : open.entrySet()) {
                BigDecimal amount = e.getValue().setScale(2);
                if (amount.signum() == 0) continue;
                repository.addOpening(first.id(), e.getKey(), amount);
                set.add(new RolloverRecord.Opening(first.id(), e.getKey(), amount));
                audit.record("OPENING_SET sheet=" + id + " by=" + request.user() + " name="
                        + byId.get(e.getKey()).name() + " period=" + first.name() + " amount=" + amount.toPlainString());
            }
        }
        rollovers.record(id, request.fy(), request.user(), made.periods().stream().map(Period::id).toList(), set);
        audit.record("ROLLOVER sheet=" + id + " by=" + request.user() + " fy=" + request.fy() + " periods="
                + made.periods().size());
        java.util.Set<Long> oldIds = new java.util.HashSet<>();
        for (Period p : request.oldPeriods()) oldIds.add(p.id());
        List<Period> stillOpen = repository.list(id).stream()
                .filter(p -> oldIds.contains(p.id()) && !p.closed())
                .sorted(java.util.Comparator.comparing(Period::from).thenComparing(Period::to)).toList();
        for (Period p : stillOpen) {
            Period closed = PeriodCloser.closeNow(p, request.user(), repository, claims, people, pools, true);
            audit.record(PeriodCloser.line(closed, request.user()));
        }
    }
}
