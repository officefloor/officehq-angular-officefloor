package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Take a person's statement: record their due-total now (on the sheet's today), bind each of their
 * claims that counts to its due as shown now (late charge and floor included: while bound it no longer
 * follows the sheet's today; a claim already bound keeps its bound due), and unbind the rest. The
 * recorded due-total includes the late charges. A refused statement writes nothing.
 * <p>
 * Taken as of a date on or before the sheet's today, the figures are those of the sheet as it stood at
 * the end of that date (every change made while the sheet's today was on or before it, none made later,
 * the date standing in for the sheet's today): the claims that counted then are bound to their figures
 * then, every other claim of the person is unbound, and the date is the statement's date. Refused for a
 * date after the sheet's today, or one before the person was on the sheet.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, SettingRepository settings, RateRepository rates, ChangeHistory history,
            Audit audit, Rollup rollup, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String asofText = request == null || request.asof() == null ? "" : request.asof().trim();
        LocalDate asOf = null;
        if (!asofText.isEmpty()) {
            try {
                asOf = LocalDate.parse(asofText);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the statement date as yyyy-mm-dd.");
            }
            if (asOf.isAfter(today))
                throw new InvalidSheetException("A statement cannot be taken as of a date after the sheet's today ("
                        + today + ").");
        }

        Stated stated;
        if (asOf == null) {
            stated = state(id, pid, today, people, claims, settings, rollup);
        } else {
            LocalDate on = asOf;
            stated = history.asOf(id, on, jdbc -> {
                SheetRepository s = new SheetRepository(jdbc);
                PersonRepository p = new PersonRepository(jdbc);
                ClaimRepository c = new ClaimRepository(jdbc);
                SettingRepository st = new SettingRepository(jdbc);
                return state(id, pid, on, p, c, st, new Rollup(s, p, c, new RateRepository(jdbc), st,
                        new net.officefloor.hq.app.pool.PoolRepository(jdbc), audit));
            });
            if (stated == null)
                throw new InvalidSheetException(person.name() + " was not on the sheet on " + asOf + ".");
        }

        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        for (ClaimResponse c : claims.ofPerson(id, pid)) {
            if (stated.bound().containsKey(c.id())) claims.setStated(id, c.id(), true, stated.bound().get(c.id()));
            else claims.setStated(id, c.id(), false, null);
        }
        BigDecimal dueTotal = stated.dueTotal();
        people.recordStatement(id, pid, dueTotal, asOf == null ? today : asOf);
        audit.record("STATEMENT sheet=" + id + " by=" + by + " name=" + person.name()
                + " due-total=" + (dueTotal == null ? "n/a" : dueTotal.toPlainString()) + " claims=" + stated.counted()
                + (asOf == null ? "" : " asof=" + asOf));
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }

    /** What a statement binds: each counting claim's figure by id (null when n/a), the due-total and how many. */
    private record Stated(Map<Long, BigDecimal> bound, BigDecimal dueTotal, int counted) {
    }

    /**
     * The person's statement on {@code today} from the given store (live, or the sheet as of a date);
     * null when the person is not in it.
     */
    private static Stated state(String id, long pid, LocalDate today, PersonRepository people, ClaimRepository claims,
            SettingRepository settings, Rollup rollup) {
        PersonResponse person = people.find(id, pid);
        if (person == null) return null;
        SettingRepository.Dated floor = settings.floors(id);
        Rollup.Late late = rollup.late(id);
        // The due-total as the screen shows it: the figures of the claims that count; n/a when the
        // grade in force today has no rate and no counting claim has a figure (a grade dated earlier
        // may have given one).
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean anyFigure = false;
        int counted = 0;
        String latest = null;
        Map<Long, BigDecimal> bound = new HashMap<>();
        for (ClaimResponse c : claims.ofPerson(id, pid)) {
            // Counts as in the totals: SETTLED, or OPEN (or PENDING) unless its person is retired and it is unbound.
            if (!Rollup.counts(c, person, today)) continue;
            counted++;
            if (latest == null || c.date().compareTo(latest) > 0) latest = c.date();
            BigDecimal due = dueShown(c, claims, id, pid, rollup.rounding(id, c), floor, late);
            // The claim binds its due as shown (floor, then late charge), and the total adds it up.
            if (due != null) {
                // the person keeps the claim's due less the parts of its share holders
                LocalDate on = LocalDate.parse(c.date());
                total = total.add(Rollup.ownPart(c, due, h -> claims.rateOf(id, h, on, c.id()), rollup.rounding(id, c)));
                anyFigure = true;
            }
            bound.put(c.id(), due);
        }
        // a share the person holds of another's claim adds their part of its due, as the screen shows it
        for (ClaimResponse c : claims.list(id)) {
            if (c.personId() == pid) continue;
            String share = Rollup.shareOf(c, pid);
            if (share == null) continue;
            PersonResponse owner = people.find(id, c.personId());
            if (owner == null || !Rollup.counts(c, owner, today)) continue;
            BigDecimal part;
            if (c.settledDue() != null) {
                // a settled claim keeps its parts as frozen
                part = Rollup.part(new BigDecimal(c.settledDue()), share);
            } else {
                BigDecimal pct = claims.rateOf(id, pid, LocalDate.parse(c.date()), c.id());
                if (pct == null) continue;
                part = Rollup.holderPart(c.amount(), share, pct, rollup.rounding(id, c));
            }
            total = total.add(part);
            anyFigure = true;
        }
        BigDecimal dueTotal = claims.rateOf(id, pid, today) == null && !anyFigure ? null
                : Rollup.capped(total, Rollup.capOf(settings.caps(id), latest, today), rollup.cutTotal(id, pid, today));
        return new Stated(bound, dueTotal, counted);
    }

    /**
     * A claim's due as shown now: settled, else bound by the last statement (as it was bound), else live
     * at its date's rate held to at least the floor, plus its late charge on that floored figure; null when n/a.
     */
    private static BigDecimal dueShown(ClaimResponse c, ClaimRepository claims, String sheetId, long personId,
            java.math.RoundingMode mode, SettingRepository.Dated floor, Rollup.Late late) {
        if (c.settledDue() != null) return new BigDecimal(c.settledDue());
        if (Rollup.bound(c)) return Rollup.boundDue(c);
        BigDecimal figure = Rollup.liveDue(c.amount(),
                claims.rateOf(sheetId, personId, LocalDate.parse(c.date()), c.id()), mode);
        return Rollup.dueOn(c, figure, Rollup.floorOf(c, floor), late, mode);
    }
}
