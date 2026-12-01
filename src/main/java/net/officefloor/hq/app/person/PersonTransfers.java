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
import org.springframework.stereotype.Service;

/**
 * The transfer of a person, shared by a transfer and its undo: transfer a person to another sheet by id (a steward only; not a retired person, not to this sheet itself, and not
 * when their name, an alias or their contact is already used elsewhere in the other sheet's tree). When a person on
 * the other sheet already has their name or an alias (as names are compared), the arriving person is merged into
 * them exactly as a merge does (claims after theirs, aliases joined, bound figures kept, statements joined) and the other sheet writes
 * PERSON_TRANSFERRED then PERSON_MERGED; refused when their names match more than one person there or that person
 * is retired. They arrive with every grade (and its
 * from-date), their terms, contact, aliases and claims (status, dates, notes, tags, frozen figures, logs); each claim
 * that had a number takes the other sheet's next number, in the order the claims were opened. Figures a statement
 * bound are kept, as are their statements (count, last statement), and references are not carried. Patron links, pool memberships,
 * holds and watches stay behind and are dropped. Each sheet writes PERSON_TRANSFERRED, then its rollup lines.
 */
@Service
public class PersonTransfers {
    private final SheetRepository sheets;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final PeriodRepository periods;
    private final SettingsRepository settings;
    private final Audit audit;
    private final Rollup rollup;

    public PersonTransfers(SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            PeriodRepository periods, SettingsRepository settings, Audit audit, Rollup rollup) {
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.periods = periods;
        this.settings = settings;
        this.audit = audit;
        this.rollup = rollup;
    }

    /** Transfer the person on {@code sheetId} to the sheet {@code to}, by the user. */
    public TransferResponse transfer(String sheetId, String personId, String user, String to)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidPersonException("Only a steward can transfer people.");
        }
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
        // a person already on the other sheet with the arriving name or an alias (as names are compared) takes them in
        PersonResponse into = null;
        java.util.List<String> names = new java.util.ArrayList<>();
        names.add(person.name());
        names.addAll(person.aliases());
        for (String n : names) {
            var there = people.findByName(to, n);
            if (there.isPresent()) {
                if (into != null && into.id() != there.get().id()) {
                    throw new InvalidPersonException("The names of " + person.name() + " belong to more than one person"
                            + " on the sheet " + to + ".");
                }
                into = there.get();
            }
        }
        for (String n : names) {
            if (people.findByName(to, n).isEmpty() && people.nameTaken(to, n, null)) {
                throw new InvalidPersonException("The name " + n + " is already on the sheet " + to + ".");
            }
        }
        if (into != null && into.retiredFrom() != null) {
            throw new InvalidPersonException(into.name() + " is retired and cannot be merged into.");
        }
        if (into == null && person.contact() != null && people.contactInUse(to, person.contact(), null)) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on the sheet " + to + ".");
        }
        if (into != null && !people.lock(to, into.id())) {
            throw new InvalidPersonException("That person is not on the sheet " + to + ".");
        }

        Rollup.Snapshot fromBefore = rollup.take(id);
        Rollup.Snapshot toBefore = rollup.take(to);
        var numbered = claims.numberedInOpenOrder(id, pid);
        claims.transfer(id, to, pid);
        if (into == null) {
            people.transfer(id, to, pid);
        }
        Map<String, String> numbers = new LinkedHashMap<>();
        for (ClaimResponse c : numbered) {
            numbers.put(c.number(), ClaimNumbering.assignNext(to, c.id(), c.dueBy(), sheets, claims, periods, settings));
        }
        claims.renumberLinks(to, pid, numbers);
        if (into != null) {
            people.transferInto(id, to, pid, into.id());
        }

        audit.change("PERSON_TRANSFERRED", id, user, "name=" + person.name(), "to=" + to);
        rollup.record(id, user, fromBefore);
        audit.change("PERSON_TRANSFERRED", to, user, "name=" + person.name(), "from=" + id);
        if (into != null) {
            audit.change("PERSON_MERGED", to, user, "from=" + person.name(), "into=" + into.name());
        }
        rollup.record(to, user, toBefore);
        return new TransferResponse(person.name(), id, to);
    }
}
