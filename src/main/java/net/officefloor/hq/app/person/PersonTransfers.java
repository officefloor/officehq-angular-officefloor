package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimTransition;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * Moves a person to another sheet by the transfer rules and writes the transfer lines (the caller checks the role).
 * A steward transfers a person to another sheet by id. The person arrives there with their grades, terms, contact,
 * aliases and claims (status, dates, notes, frozen figures, tags, logs and statement bindings) and their statements; each numbered claim takes the other sheet's
 * next number in the order the claims were opened. References are lost; the person leaves this
 * sheet entirely. When the person's name or an alias
 * is already on the other sheet (as names are compared), the arriving person is merged into the person holding it there,
 * as a merge does: their claims listed after that person's, their name and aliases joined to that person's, their bound
 * figures kept and their statements joined to that person's. Refused for anyone but a steward, a retired person, this sheet's own id, an archived other sheet, when
 * the names belong to more than one person there or to a retired one, and when their contact is already on the other
 * sheet (other than on the person merged into).
 */
@Service
public class PersonTransfers {
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final PeriodRepository periods;
    private final SheetRepository sheets;
    private final SettingsRepository settings;
    private final Audit audit;
    private final Rollup rollup;

    public PersonTransfers(PersonRepository people, ClaimRepository claims, PeriodRepository periods, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Rollup rollup) {
        this.people = people;
        this.claims = claims;
        this.periods = periods;
        this.sheets = sheets;
        this.settings = settings;
        this.audit = audit;
        this.rollup = rollup;
    }

    /** Transfer the person from {@code sheetId} to {@code to} as {@code user}; returns the person as they now stand there. */
    public Person transfer(String sheetId, String user, Person person, String to) throws InvalidPersonException {
        long id = person.id();
        if (person.retired()) {
            throw new InvalidPersonException("A retired person cannot be transferred");
        }
        if (to.equals(sheetId)) {
            throw new InvalidPersonException("Choose another sheet to transfer to");
        }
        if (sheets.find(to).isPresent() && settings.isArchived(to)) {
            throw new InvalidPersonException("The sheet " + to + " is archived: no one can be transferred to it");
        }
        Person into = null;
        List<String> names = new ArrayList<>();
        names.add(person.name());
        names.addAll(person.aliases());
        for (String name : names) {
            Person match = people.findByNameOrAlias(to, name).orElse(null);
            if (match == null) continue;
            if (into != null && into.id() != match.id()) {
                throw new InvalidPersonException("The names of " + person.name() + " belong to more than one person on the sheet " + to);
            }
            into = match;
        }
        if (into != null && into.retired()) {
            throw new InvalidPersonException("A retired person cannot be merged");
        }
        if (people.contactTaken(to, person.contact(), into == null ? PersonRepository.NO_PERSON : into.id())) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on the sheet " + to);
        }

        sheets.createIfAbsent(to, user);
        Rollup.Snapshot beforeHere = rollup.snapshot(sheetId);
        Rollup.Snapshot beforeThere = rollup.snapshot(to);
        List<Long> numbered = people.numberedClaimsInOpenOrder(sheetId, id);
        Map<Long, Claim> byId = new HashMap<>();
        for (Claim c : claims.listForPerson(sheetId, id)) {
            byId.put(c.id(), c);
        }
        people.transfer(sheetId, to, id, into != null);
        Map<String, String> numbers = new HashMap<>();
        for (Long claimId : numbered) {
            Claim was = byId.get(claimId);
            ClaimTransition.assignNumber(to, claimId, was.periodDate(), claims, periods, settings, sheets);
            claims.find(to, claimId).ifPresent(now -> numbers.put(was.number(), now.number()));
        }
        people.renumberReferences(to, id, numbers);

        audit.record("PERSON_TRANSFERRED sheet=" + sheetId + " by=" + user + " name=" + person.name() + " to=" + to);
        rollup.record(sheetId, user, beforeHere);
        audit.record("PERSON_TRANSFERRED sheet=" + to + " by=" + user + " name=" + person.name() + " from=" + sheetId);
        if (into != null) {
            // the arriving row holds a placeholder name until the merge removes it: merge as the person who left
            people.mergeJoining(to, person, into);
            audit.record("PERSON_MERGED sheet=" + to + " by=" + user + " from=" + person.name() + " into=" + into.name());
        }
        rollup.record(to, user, beforeThere);
        return people.find(to, into == null ? id : into.id()).orElseThrow();
    }
}
