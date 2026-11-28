package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Take a person's statement: record their due-total now (on the sheet's today), bind each of their
 * claims that counts to its figure now (its late charge is not bound: it keeps following the sheet's
 * today), and unbind the rest. The recorded due-total includes the late charges. A refused statement writes nothing.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, SettingRepository settings, Audit audit, Rollup rollup, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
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

        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        net.officefloor.hq.app.setting.SettingRepository.Dated floor = settings.floors(id);
        Rollup.Late late = rollup.late(id);
        // The due-total as the screen shows it: the figures of the claims that count; n/a when the
        // grade in force today has no rate and no counting claim has a figure (a grade dated earlier
        // may have given one).
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean anyFigure = false;
        int counted = 0;
        for (ClaimResponse c : claims.ofPerson(id, pid)) {
            // Counts as in the totals: SETTLED, or OPEN (or PENDING) unless held on its date and unbound.
            boolean counts = Rollup.counts(c, person, today);
            if (!counts) {
                claims.setStated(id, c.id(), false, null);
                continue;
            }
            counted++;
            java.math.RoundingMode mode = rollup.rounding(id, c);
            BigDecimal figure = figure(c, claims, id, pid, floor, mode);
            // The total includes each overdue claim's late charge; the claim binds only its figure.
            if (figure != null) total = total.add(figure).add(Rollup.lateCharge(c, figure, late, mode));
            if (figure != null) anyFigure = true;
            claims.setStated(id, c.id(), true, figure);
        }
        BigDecimal dueTotal = claims.rateOf(id, pid, today) == null && !anyFigure ? null
                : Rollup.capped(total, settings.cap(id));
        people.recordStatement(id, pid, dueTotal, today);
        audit.record("STATEMENT sheet=" + id + " by=" + by + " name=" + person.name()
                + " due-total=" + (dueTotal == null ? "n/a" : dueTotal.toPlainString()) + " claims=" + counted);
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }

    /**
     * A claim's figure now: settled, else bound by the last statement, else live at its date's rate
     * (at least the floor, so a statement binds the floored figure).
     */
    private static BigDecimal figure(ClaimResponse c, ClaimRepository claims, String sheetId, long personId,
            net.officefloor.hq.app.setting.SettingRepository.Dated floor, java.math.RoundingMode mode) {
        if (c.settledDue() != null) return new BigDecimal(c.settledDue());
        if (Rollup.bound(c)) return c.statedDue() == null ? null : new BigDecimal(c.statedDue());
        return Rollup.liveDue(c.amount(), claims.rateOf(sheetId, personId, LocalDate.parse(c.date())), Rollup.floorOf(c, floor), mode);
    }
}
