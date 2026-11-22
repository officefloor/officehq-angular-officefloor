package net.officefloor.hq.app.person;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimTransition;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A steward transfers a person to another sheet by id. The person arrives there with their grades, terms, contact,
 * aliases and claims (status, dates, notes, frozen figures, tags and logs); each numbered claim takes the other sheet's
 * next number in the order the claims were opened. Statement bindings and references are lost; the person leaves this
 * sheet entirely. Refused for anyone but a steward, a retired person, this sheet's own id, an archived other sheet, and
 * when the person's name, an alias or their contact is already on the other sheet.
 */
public class ApplyTransfer {
    public void apply(@PathVariable("personId") String personId, @Val TransferChange change, PersonRepository people,
            ClaimRepository claims, PeriodRepository periods, SheetRepository sheets, SettingsRepository settings,
            Audit audit, Rollup rollup, Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException {
        String sheetId = change.sheetId();
        String to = change.toSheetId();
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person person = people.find(sheetId, id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward may transfer people");
        }
        if (person.retired()) {
            throw new InvalidPersonException("A retired person cannot be transferred");
        }
        if (to.equals(sheetId)) {
            throw new InvalidPersonException("Choose another sheet to transfer to");
        }
        if (sheets.find(to).isPresent() && settings.isArchived(to)) {
            throw new InvalidPersonException("The sheet " + to + " is archived: no one can be transferred to it");
        }
        if (taken(people, to, person.name())) {
            throw new InvalidPersonException("The name " + person.name() + " is already on the sheet " + to);
        }
        for (String alias : person.aliases()) {
            if (taken(people, to, alias)) {
                throw new InvalidPersonException("The alias " + alias + " is already on the sheet " + to);
            }
        }
        if (people.contactTaken(to, person.contact(), PersonRepository.NO_PERSON)) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on the sheet " + to);
        }

        sheets.createIfAbsent(to, change.user());
        Rollup.Snapshot beforeHere = rollup.snapshot(sheetId);
        Rollup.Snapshot beforeThere = rollup.snapshot(to);
        List<Long> numbered = people.numberedClaimsInOpenOrder(sheetId, id);
        Map<Long, Claim> byId = new HashMap<>();
        for (Claim c : claims.listForPerson(sheetId, id)) {
            byId.put(c.id(), c);
        }
        people.transfer(sheetId, to, id);
        Map<String, String> numbers = new HashMap<>();
        for (Long claimId : numbered) {
            Claim was = byId.get(claimId);
            ClaimTransition.assignNumber(to, claimId, was.periodDate(), claims, periods, settings, sheets);
            claims.find(to, claimId).ifPresent(now -> numbers.put(was.number(), now.number()));
        }
        people.renumberReferences(to, id, numbers);

        audit.record("PERSON_TRANSFERRED sheet=" + sheetId + " by=" + change.user() + " name=" + person.name() + " to=" + to);
        rollup.record(sheetId, change.user(), beforeHere);
        audit.record("PERSON_TRANSFERRED sheet=" + to + " by=" + change.user() + " name=" + person.name() + " from=" + sheetId);
        rollup.record(to, change.user(), beforeThere);
        personOut.set(people.find(to, id).orElseThrow());
    }

    private static boolean taken(PersonRepository people, String sheetId, String name) {
        return people.nameTaken(sheetId, name, PersonRepository.NO_PERSON) || people.aliasTaken(sheetId, name);
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
