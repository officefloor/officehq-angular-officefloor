package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/periods/{periodName}/close: close a period, fixing its due-total (the
 * figures of the counted claims dated in it) as it is now; audit it and answer with it.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, ClaimStore claims, PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Period period = store.lockForClose(sheet, periodName == null ? "" : periodName.trim());
        LocalDate from = LocalDate.parse(period.from());
        LocalDate to = LocalDate.parse(period.to());
        Set<Long> onSheet = new HashSet<>();
        Set<Long> held = new HashSet<>();
        for (Person p : people.list(sheet)) {
            onSheet.add(p.id());
            if (p.held()) {
                held.add(p.id());
            }
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim c : claims.list(sheet)) {
            LocalDate date = LocalDate.parse(c.date());
            if (!ClaimStatus.counts(c.status(), held.contains(c.personId())) || !onSheet.contains(c.personId())
                    || date.isBefore(from) || date.isAfter(to)) {
                continue;
            }
            BigDecimal figure = claims.figure(sheet, c);
            if (figure != null) {
                total = total.add(figure);
            }
        }
        Period closed = store.close(sheet, period, total);
        audit.record("PERIOD_CLOSED sheet=" + sheet + " by=" + SignedInUser.name(user) + " period=" + closed.name()
                + " total=" + closed.closedTotal());
        response.send(closed);
    }
}
