package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Take the person's statement: record their due-total now (late charges included), bind each of their
 * claims that counts live (an open claim dated within one of its person's holds, and not yet bound, does not) to the rate figure it has now — never
 * the floor or the late charge, which keeps following the sheet's today — and release (make live again) each that does not.
 */
public class ApplyStatement {
    public void apply(@PathVariable("personId") String personId, @Val StatementChange change,
            PersonRepository people, ClaimRepository claims, RateRepository rates, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Rollup rollup, Out<Person> personOut) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        LocalDate today = sheets.find(change.sheetId()).orElseThrow().today();
        var floor = settings.floor(change.sheetId());
        List<Claim> theirs = claims.listForPerson(change.sheetId(), id);
        Dues.Late late = settings.late(change.sheetId(), today);
        BigDecimal total = Dues.capped(Dues.total(theirs, person.leftOutLive(today), today,
                date -> rates.findOn(change.sheetId(), person.gradeOn(date), date).orElse(null), floor,
                late, date -> !person.gradeOn(date).equals(person.gradeOn(today))), settings.cap(change.sheetId()).orElse(null));
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        int counted = 0;
        for (Claim c : theirs) {
            if (Dues.countsLive(c, person.leftOutLive(today))) {
                claims.bind(change.sheetId(), c.id(),
                        Dues.figure(c, rates.findOn(change.sheetId(), person.gradeOn(c.date()), c.date()).orElse(null), late));
                counted++;
            } else if (c.stated()) {
                claims.unbind(change.sheetId(), c.id());
            }
        }
        people.recordStatement(change.sheetId(), id, total, today);
        audit.record("STATEMENT sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " due-total=" + (total == null ? "n/a" : total.toPlainString()) + " claims=" + counted);
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
