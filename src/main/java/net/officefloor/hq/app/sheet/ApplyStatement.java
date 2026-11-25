package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Takes a person's statement: records their due-total as it is now, on the sheet's today, and binds each of their
 * counting claims to the due it shows now (the others are unbound); then publishes the sheet.
 */
public class ApplyStatement {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid); // two statements of one person at once are taken one after the other
        Sheet before = repository.find(id);
        LocalDate today = repository.today(id);
        Person person = repository.people(id, repository.rates(id), today, repository.periods(id)).stream()
                .filter(p -> p.id() == pid).findFirst()
                .orElseThrow(() -> new PersonNotFoundException("No such person on this sheet"));
        int counted = 0;
        for (Claim c : person.claims()) {
            // a deferred claim is left unbound
            boolean counts = !c.deferred()
                    && SheetRepository.counts(ClaimStatus.valueOf(c.status()), person.holdsOut(c, today));
            // a statement binds the figure under the due, never the late charge
            BigDecimal due = counts && !SheetRepository.NA.equals(c.figure()) ? new BigDecimal(c.figure()) : null;
            repository.bindClaim(id, c.id(), counts, due);
            if (counts) {
                counted++;
            }
        }
        repository.recordStatement(id, pid, person.dueTotal(), today);
        audit.statement(id, user, person.name(), person.dueTotal(), counted);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
