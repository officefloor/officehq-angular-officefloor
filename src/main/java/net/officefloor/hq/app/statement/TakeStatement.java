package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val StatementRequest request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            RateRepository rates, SettingsRepository settings, Audit audit, Rollup rollup, Out<StatementResponse> statement)
            throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        // the person's row stays locked until the statement is written, so two statements of the same
        // person are taken one after the other
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse person = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        Rollup.Snapshot before = rollup.take(id);
        List<ClaimResponse> mine = claims.listOf(id, pid);
        Dues dues = new Dues(rates.list(id), settings.floors(id), settings.late(id, today), claims.numberDates(id));
        // a held person's open claims dated within a hold (and unbound) are left out: they count in no live figure
        List<ClaimResponse> live = mine.stream().filter(c -> Dues.live(c, person.liveHolds(today.toString()))).toList();
        BigDecimal total = Dues.capped(dues.dueTotal(live, person.grades(), today.toString()), settings.cap(id).orElse(null));
        String dueTotal = total == null ? "n/a" : total.toPlainString();
        int counted = 0;
        for (ClaimResponse c : mine) {
            boolean counts = Dues.live(c, person.liveHolds(today.toString()));
            claims.bind(id, c.id(), counts, counts ? dues.figure(c, person.grades()) : null);
            if (counts) {
                counted++;
            }
        }
        people.recordStatement(id, pid, dueTotal, today);
        audit.change("STATEMENT", id, request.user(), "name=" + person.name(), "due-total=" + dueTotal,
                "claims=" + counted);
        rollup.record(id, request.user(), before);
        statement.set(new StatementResponse(people.find(id, pid).orElseThrow(), claims.listOf(id, pid)));
    }
}
