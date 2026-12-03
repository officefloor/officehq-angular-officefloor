package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/periods/{periodName}/close: close a period, fixing its due-total (the
 * figures of the claims dated in it counted by their status at its end) as it is now; audit it and answer with it.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, ClaimStore claims, PersonStore people, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!settings.allowed(sheet, by, "close")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by) + ") may not close a period.");
        }
        Period period = store.lockForClose(sheet, periodName == null ? "" : periodName.trim());
        LocalDate from = LocalDate.parse(period.from());
        LocalDate to = LocalDate.parse(period.to());
        java.util.Map<Long, Person> onSheet = new java.util.HashMap<>();
        java.util.Map<Long, BigDecimal> personTotals = new java.util.TreeMap<>();
        for (Person p : people.list(sheet)) {
            onSheet.put(p.id(), p);
            personTotals.put(p.id(), BigDecimal.ZERO.setScale(2));
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        String today = claims.today(sheet).toString();
        for (Claim c : claims.list(sheet)) {
            LocalDate date = LocalDate.parse(c.date());
            Person person = onSheet.get(c.personId());
            if (person == null || !ClaimStatus.countsAtEnd(c, person, today, period.to()) || date.isBefore(from) || date.isAfter(to)) {
                continue;
            }
            BigDecimal figure = claims.shown(sheet, c);
            if (figure != null) {
                total = total.add(figure);
                personTotals.merge(c.personId(), figure, BigDecimal::add);
            }
        }
        Period closed = store.close(sheet, period, total, personTotals);
        audit.record("PERIOD_CLOSED sheet=" + sheet + " by=" + SignedInUser.name(user) + " period=" + closed.name()
                + " total=" + closed.closedTotal());
        response.send(closed);
    }
}
