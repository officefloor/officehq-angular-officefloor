package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Takes a person's statement: records their due-total and binds each of their counting claims to the figure it shows
 * (the others are unbound); then publishes the sheet. Taken now, it is on the sheet's today with the figures as they
 * are; taken as of a date (on or before the sheet's today, and not before the person was added), it is on that date
 * with the figures as they stood at its end.
 */
public class ApplyStatement {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException, StatementRefusedException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        LocalDate today = repository.today(id);
        LocalDate asOf = null;
        String text = request == null || request.asOf() == null ? "" : request.asOf().trim();
        if (!text.isEmpty()) {
            try {
                asOf = LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                throw new StatementRefusedException("The statement date must be a date (yyyy-MM-dd).");
            }
            if (asOf.isAfter(today)) {
                throw new StatementRefusedException("A statement cannot be taken as of a date after the sheet's today.");
            }
        }
        repository.lockPerson(id, pid); // two statements of one person at once are taken one after the other
        if (asOf != null && !repository.personAddedBy(id, pid, asOf)) {
            throw new StatementRefusedException("This person had not been added by " + asOf + ".");
        }
        Sheet before = repository.find(id);
        Person person = repository.people(id, repository.rates(id), today, repository.periods(id)).stream()
                .filter(p -> p.id() == pid).findFirst()
                .orElseThrow(() -> new PersonNotFoundException("No such person on this sheet"));
        int counted = 0;
        String dueTotal;
        if (asOf == null) {
            for (Claim c : person.claims()) {
                // a deferred claim is left unbound
                boolean counts = !c.deferred()
                        && SheetRepository.counts(ClaimStatus.valueOf(c.status()), person.holdsOut(c, today));
                // a statement binds the due as shown, late charge included (a bound one stays as it is)
                BigDecimal due = counts && !SheetRepository.NA.equals(c.due()) ? new BigDecimal(c.due()) : null;
                repository.bindClaim(id, c.id(), counts, due);
                if (counts) {
                    counted++;
                }
            }
            dueTotal = person.dueTotal();
        } else {
            SheetRepository.AsOf then = repository.personAsOf(id, pid, asOf);
            for (Claim c : person.claims()) {
                boolean counts = then.counting().containsKey(c.id());
                repository.bindClaim(id, c.id(), counts, counts ? then.counting().get(c.id()) : null);
                if (counts) {
                    counted++;
                }
            }
            dueTotal = then.dueTotal();
        }
        repository.recordStatement(id, pid, dueTotal, asOf == null ? today : asOf);
        audit.statement(id, user, person.name(), dueTotal, counted, asOf);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
