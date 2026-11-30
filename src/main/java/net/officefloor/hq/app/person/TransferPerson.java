package net.officefloor.hq.app.person;

import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Transfer a person to another sheet by id (a steward only; not a retired person, not to this sheet itself, and not
 * when their name, an alias or their contact is already on the other sheet). They arrive with every grade (and its
 * from-date), their terms, contact, aliases and claims (status, dates, notes, tags, frozen figures, logs); each claim
 * that had a number takes the other sheet's next number, in the order the claims were opened. Figures a statement
 * bound are lost, the statement count starts at 0 and references are not carried. Patron links, pool memberships,
 * holds and watches stay behind and are dropped. Each sheet writes PERSON_TRANSFERRED, then its rollup lines.
 */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val TransferRequest request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            PeriodRepository periods, SettingsRepository settings, Audit audit, Rollup rollup,
            Out<TransferResponse> transferred)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        String user = request.user();
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidPersonException("Only a steward can transfer people.");
        }
        String to = request.toSheet();
        if (to.equals(id)) {
            throw new InvalidPersonException("A person cannot be transferred to the sheet they are on.");
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse person = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        if (person.retiredFrom() != null) {
            throw new InvalidPersonException(person.name() + " is retired and cannot be transferred.");
        }
        if (sheets.archived(to)) {
            throw new InvalidPersonException("The sheet " + to + " is archived: nothing on it may be changed.");
        }
        sheets.ensure(to, user);
        // the other sheet's row is locked so its names and numbers cannot move under the transfer
        sheets.lock(to);
        if (people.nameInUse(to, person.name(), null)) {
            throw new InvalidPersonException("The name " + person.name() + " is already on the sheet " + to + ".");
        }
        for (String alias : person.aliases()) {
            if (people.nameInUse(to, alias, null)) {
                throw new InvalidPersonException("The name " + alias + " is already on the sheet " + to + ".");
            }
        }
        if (person.contact() != null && people.contactInUse(to, person.contact(), null)) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on the sheet " + to + ".");
        }

        Rollup.Snapshot fromBefore = rollup.take(id);
        Rollup.Snapshot toBefore = rollup.take(to);
        var numbered = claims.numberedInOpenOrder(id, pid);
        claims.transfer(id, to, pid);
        people.transfer(id, to, pid);
        Map<String, String> numbers = new LinkedHashMap<>();
        for (ClaimResponse c : numbered) {
            numbers.put(c.number(), ClaimNumbering.assignNext(to, c.id(), c.dueBy(), sheets, claims, periods, settings));
        }
        claims.renumberLinks(to, pid, numbers);

        audit.change("PERSON_TRANSFERRED", id, user, "name=" + person.name(), "to=" + to);
        rollup.record(id, user, fromBefore);
        audit.change("PERSON_TRANSFERRED", to, user, "name=" + person.name(), "from=" + id);
        rollup.record(to, user, toBefore);
        transferred.set(new TransferResponse(person.name(), id, to));
    }
}
