package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.Dated;
import net.officefloor.hq.app.settings.DatedValue;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Take a statement of a person: now, or as of a date on or before the sheet's today. As of a date, the
 * person's claims that counted at the end of that date are bound to their figures as they stood then (the
 * sheet as kept at the end of the latest today on or before it, with that date standing in for the sheet's
 * today); every other claim of theirs is unbound. A date after the sheet's today, or one before the person
 * was on the sheet, is refused.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val StatementRequest request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            RateRepository rates, SettingsRepository settings, SheetHistory history, Audit audit, Rollup rollup,
            Out<StatementResponse> statement)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        LocalDate asOf = null;
        if (request.asOf() != null) {
            try {
                asOf = LocalDate.parse(request.asOf());
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The statement date must be a date (yyyy-mm-dd).");
            }
            if (asOf.isAfter(today)) {
                throw new InvalidPersonException("A statement cannot be taken as of a date after the sheet's today ("
                        + today + ").");
            }
        }
        // the person's row stays locked until the statement is written, so two statements of the same
        // person are taken one after the other
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse person = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        List<ClaimResponse> mine = claims.listOf(id, pid);

        String dueTotal;
        LocalDate date;
        // the figure each claim that counts is bound to, by claim id (null: n/a)
        Map<Long, BigDecimal> bound = new HashMap<>();
        if (asOf == null || asOf.equals(today)) {
            date = today;
            Dues dues = new Dues(rates.effective(id), settings.floors(id), settings.late(id, today), claims.numberDates(id));
            // a retired person's open, unbound claims are left out: they count in no live figure (a hold does not)
            List<ClaimResponse> live = mine.stream().filter(c -> Dues.live(c, person.liveHolds(today.toString())))
                    .toList();
            BigDecimal sum = dues.dueTotal(live, person.grades(), today.toString());
            // the parts of shared claims, as the person's due-total counts them: a holder's added, the owner's taken off
            BigDecimal part = Dues.shareParts(claims.list(id), people.list(id), dues, today.toString()).get(pid);
            if (part != null) {
                sum = (sum == null ? BigDecimal.ZERO.setScale(2) : sum).add(part);
            }
            BigDecimal total = Dues.capped(sum, settings.caps(id).apply(Dues.capDate(live, today.toString())));
            dueTotal = total == null ? "n/a" : total.toPlainString();
            for (ClaimResponse c : live) {
                bound.put(c.id(), dues.due(c, person.grades()));
            }
        } else {
            date = asOf;
            String end = asOf.toString();
            SheetHistory.State then = history.asOf(id, asOf).orElse(null);
            PersonResponse was = then == null ? null
                    : then.people().stream().filter(p -> p.id() == pid).findFirst().orElse(null);
            if (was == null) {
                throw new InvalidPersonException(person.name() + " was not on the sheet on " + end + ".");
            }
            Map<String, Dated> dated = new TreeMap<>();
            then.settings().forEach((key, values) -> {
                TreeMap<String, String> byFrom = new TreeMap<>();
                for (DatedValue v : values) {
                    byFrom.put(v.from(), v.value());
                }
                dated.put(key, new Dated(byFrom, SettingsRepository.startOf(key)));
            });
            java.util.function.Function<String, Dated> setting = key -> dated.getOrDefault(key,
                    new Dated(null, SettingsRepository.startOf(key)));
            java.util.function.Function<String, BigDecimal> floors = d -> money(setting.apply(SettingsRepository.FLOOR).on(d),
                    SettingsRepository.DEFAULT_FLOOR);
            java.util.function.Function<String, BigDecimal> latePcts = d -> money(
                    setting.apply(SettingsRepository.LATE_PCT).on(d), SettingsRepository.DEFAULT_LATE_PCT);
            String terms = setting.apply(SettingsRepository.TERMS).on(end);
            Dues.Late late = new Dues.Late(end,
                    terms == null || terms.isEmpty() ? SettingsRepository.DEFAULT_TERMS : Integer.parseInt(terms),
                    latePcts.apply(end), then.policyDate() == null ? end : then.policyDate(), latePcts,
                    (grade, d) -> {
                        String g = setting.apply(SettingsRepository.gradeGraceKey(grade)).on(d);
                        return g == null || g.isEmpty() ? 0 : Integer.parseInt(g);
                    },
                    d -> {
                        String r = setting.apply(SettingsRepository.ROUNDING).on(d);
                        return r == null || r.isEmpty() ? null : r;
                    });
            Dues dues = new Dues(then.rates(), floors, late, then.numberDates());
            List<ClaimResponse> live = new ArrayList<>();
            for (ClaimResponse c : then.claims()) {
                if (c.personId() == pid) {
                    ClaimResponse at = deferredOn(c, end);
                    if (Dues.live(at, was.liveHolds(end))) {
                        live.add(at);
                    }
                }
            }
            BigDecimal total = Dues.capped(dues.dueTotal(live, was.grades(), end),
                    money(setting.apply(SettingsRepository.CAP).on(Dues.capDate(live, end)), null));
            dueTotal = total == null ? "n/a" : total.toPlainString();
            for (ClaimResponse c : live) {
                bound.put(c.id(), dues.due(c, was.grades()));
            }
        }

        Rollup.Snapshot before = rollup.take(id);
        for (ClaimResponse c : mine) {
            boolean counts = bound.containsKey(c.id());
            claims.bind(id, c.id(), counts, counts ? bound.get(c.id()) : null);
        }
        people.recordStatement(id, pid, dueTotal, date);
        List<String> fields = new ArrayList<>(List.of("name=" + person.name(), "due-total=" + dueTotal,
                "claims=" + bound.size()));
        if (asOf != null) {
            fields.add("asof=" + asOf);
        }
        audit.change("STATEMENT", id, request.user(), fields.toArray(String[]::new));
        rollup.record(id, request.user(), before);
        statement.set(new StatementResponse(people.find(id, pid).orElseThrow(), claims.listOf(id, pid)));
    }

    /** A claim taken as it stood on a date: deferred when OPEN (or settled while bound), unbound, with its defer-until date after it. */
    private static ClaimResponse deferredOn(ClaimResponse c, String date) {
        boolean deferred = ("OPEN".equals(c.status()) || "SETTLED".equals(c.status())) && !c.stated() && c.deferUntil() != null && c.deferUntil().compareTo(date) > 0;
        return new ClaimResponse(c.id(), c.personId(), c.amount(), c.date(), c.note(), c.status(), c.number(),
                c.settledDue(), c.openedBy(), c.stated(), c.statedDue(), c.corrects(), c.listed(), c.dueBy(), c.log(),
                c.deferUntil(), deferred, c.proofs(), c.splitFrom(), c.lockedBy(), c.lateEntry(), c.reminded(), c.ref(), c.tags(), c.voidReason(), c.comments(), c.batch(), c.lines(), c.added(), c.waived(), c.photoProofs(), c.held(), c.shares(), c.reviewAssigned());
    }

    private static BigDecimal money(String text, BigDecimal otherwise) {
        return text == null || text.isEmpty() ? otherwise : new BigDecimal(text).setScale(2);
    }
}
