package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.DatedSettings;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/statement: take the person's statement. Records
 * their due-total as it stands, binds every claim of theirs that counts (OPEN, PENDING or SETTLED, but not
 * OPEN ones dated within a hold and not yet bound) to the
 * due figure it shows now, and unbinds those that do not count.
 */
public class TakeStatement {

    private static final Object LOCK = new Object();

    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, SheetStore sheets, PersonStore people, ClaimStore claims,
            RateStore rates, SettingsStore settings, StatementStore statements, Audit audit, Rollup rollup, ObjectResponse<StatementTaken> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        synchronized (LOCK) {
            Person person = people.find(sheet, id);
            if (person == null) throw new InvalidPersonException("No such person on this sheet.");
            Rollup.Snapshot before = rollup.snapshot(sheet);
            List<Rate> rateList = rates.list(sheet);
            DatedSettings dated = settings.dated(sheet);
            LocalDate policy = settings.policyDate(sheet);
            long sum = 0;
            int counted = 0;
            boolean figured = false;
            for (Claim c : claims.listOf(sheet, id)) {
                // A deferred OPEN claim, like an OPEN claim dated within a hold, counts in nothing, so a statement neither counts nor
                // binds it — unless an earlier statement already binds it.
                boolean counts = Rollup.counts(c, person, today);
                if (!counts) {
                    if (c.stated()) claims.bind(sheet, c.id(), false, null);
                    continue;
                }
                counted++;
                Long cents = Dues.figure(c, person.gradeOn(c.date()), rateList, dated, policy);
                if (cents != null) {
                    // The statement binds the rate figure; its late charge keeps following the sheet's today,
                    // and the floor is applied last.
                    sum += Dues.total(c, person.gradeOn(c.date()), rateList, dated, today, policy);
                    figured = true;
                }
                claims.bind(sheet, c.id(), true, cents);
            }
            boolean rated = Dues.rateOn(rateList, person.grade(), today.toString()) != null;
            String dueTotal = rated || figured ? money(Rollup.capped(sum, dated.capOn(today))) : "n/a";
            statements.add(sheet, id, dueTotal, counted, today, user);
            audit.change("STATEMENT", sheet, user, "name=" + person.name(), "due-total=" + dueTotal,
                    "claims=" + counted);
            rollup.audit(sheet, user, before);
            response.send(new StatementTaken(statements.of(sheet, id), claims.listOf(sheet, id)));
        }
    }

    static String money(long cents) {
        long a = Math.abs(cents);
        return (cents < 0 ? "-" : "") + String.format("%d.%02d", a / 100, a % 100);
    }
}
