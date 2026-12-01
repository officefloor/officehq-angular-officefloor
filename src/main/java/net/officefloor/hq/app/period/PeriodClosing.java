package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Dues;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** The fixing of a period's due-total on close, shared by a close by hand and an automatic close. */
public final class PeriodClosing {
    private PeriodClosing() {
    }

    /**
     * Fix an open period's due-total now and record it closed, writing PERIOD_CLOSED (with auto=yes at
     * its end when the period closed itself after its grace days); the closed period is returned.
     */
    public static PeriodResponse fix(String id, PeriodResponse current, String user, boolean auto, SheetRepository sheets,
            PeriodRepository periods, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, Audit audit) {
        return fix(id, current, user, auto, false, sheets, periods, people, claims, rates, settings, audit);
    }

    /**
     * Fix a period's due-total now and record it closed — or, when soft, soft-closed, writing
     * PERIOD_SOFT_CLOSED instead; the period is returned.
     */
    public static PeriodResponse fix(String id, PeriodResponse current, String user, boolean auto, boolean soft,
            SheetRepository sheets, PeriodRepository periods, PersonRepository people, ClaimRepository claims,
            RateRepository rates, SettingsRepository settings, Audit audit) {
        Map<Long, List<GradeFrom>> grades = new HashMap<>();
        Map<Long, List<net.officefloor.hq.app.person.HoldFrom>> held = new HashMap<>();
        for (PersonResponse p : people.list(id)) {
            grades.put(p.id(), p.grades());
            held.put(p.id(), p.liveHolds(sheets.today(id).map(Object::toString).orElse(null)));
        }
        Dues dues = new Dues(rates.effective(id), settings.floors(id), settings.late(id, sheets.today(id).orElse(null)), claims.numberDates(id));
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        Map<Long, BigDecimal> personTotals = new LinkedHashMap<>();
        for (Long personId : grades.keySet()) {
            personTotals.put(personId, BigDecimal.ZERO.setScale(2));
        }
        for (ClaimResponse c : claims.list(id)) {
            List<GradeFrom> grade = grades.get(c.personId());
            if (grade == null || !Dues.liveAt(c, held.get(c.personId()), current.to()) || c.dueBy().compareTo(current.from()) < 0
                    || c.dueBy().compareTo(current.to()) > 0) {
                continue;
            }
            BigDecimal d = dues.due(c, grade);
            if (d != null) {
                total = total.add(d);
                personTotals.merge(c.personId(), d, BigDecimal::add);
            }
        }
        // each person's carried figure: the due of their claims whose due-by falls in a period ending before this
        // one starts, that count by the live rules and are still open (OPEN or PENDING) at the end of its last day
        List<PeriodResponse> all = periods.list(id);
        Map<Long, BigDecimal> personCarried = new LinkedHashMap<>();
        for (Long personId : grades.keySet()) {
            personCarried.put(personId, BigDecimal.ZERO.setScale(2));
        }
        for (ClaimResponse c : claims.list(id)) {
            List<GradeFrom> grade = grades.get(c.personId());
            if (grade == null) {
                continue;
            }
            PeriodResponse home = all.stream()
                    .filter(q -> q.from().compareTo(c.dueBy()) <= 0 && c.dueBy().compareTo(q.to()) <= 0).findFirst()
                    .orElse(null);
            if (home == null || home.to().compareTo(current.from()) >= 0) {
                continue;
            }
            String status = Dues.statusAt(c, current.to());
            if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
                continue;
            }
            if (!Dues.liveAt(c, held.get(c.personId()), current.to())) {
                continue;
            }
            BigDecimal d = dues.due(c, grade);
            if (d != null) {
                personCarried.merge(c.personId(), d, BigDecimal::add);
            }
        }
        // each person's opening balance for the period adds to their carried figure
        for (Map.Entry<Long, BigDecimal> o : periods.openings(id, current.name()).entrySet()) {
            if (personCarried.containsKey(o.getKey())) {
                personCarried.merge(o.getKey(), o.getValue(), BigDecimal::add);
            }
        }
        periods.close(id, current.name(), total, personTotals, personCarried, soft);
        if (soft) {
            audit.change("PERIOD_SOFT_CLOSED", id, user, "period=" + current.name(), "total=" + total.toPlainString());
        } else if (auto) {
            audit.change("PERIOD_CLOSED", id, user, "period=" + current.name(), "total=" + total.toPlainString(),
                    "auto=yes");
        } else {
            audit.change("PERIOD_CLOSED", id, user, "period=" + current.name(), "total=" + total.toPlainString());
        }
        return new PeriodResponse(current.name(), current.from(), current.to(), !soft, total.toPlainString(),
                personTotals.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                        e -> e.getValue().setScale(2).toPlainString(), (a, b) -> a, LinkedHashMap::new)), soft, current.cap(),
                personCarried.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                        e -> e.getValue().setScale(2).toPlainString(), (a, b) -> a, LinkedHashMap::new)),
                periods.openings(id, current.name()).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                        e -> e.getValue().setScale(2).toPlainString(), (a, b) -> a, LinkedHashMap::new)));
    }
}
