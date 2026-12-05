package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward transfers the person to another sheet by id: they arrive there with their dated grades, terms,
 * contact, aliases and their claims (status, dates, notes, tags, settled figures and logs kept; each numbered
 * claim takes the other sheet's next number, in the order they were opened; statement figures and statements kept,
 * references dropped), and leave this sheet entirely (patron links, pool memberships,
 * holds and watches dropped). When the other sheet already has a person with the arriving name or one of their
 * aliases (as names are compared), the arriving person is merged into them as a merge does: their claims come after
 * the other's (bound figures kept, statement counts added, the other's last
 * statement kept or, having none, the arriving person's), their name and aliases join the other's aliases, and the rest is dropped.
 * Refused, changing nothing, for a user who is not a steward, a retired person,
 * this sheet's own id, an archived sheet, a retired person to merge into, names matching two people there,
 * a contact already on the other sheet (when not merging), or a name or alias when already used on another sheet of its tree).
 */
public class TransferPerson {
    public PersonTransferred apply(@Val ValidTransfer request, @Val Person person, HttpServletRequest http,
            SettingsRepository settings, SheetRepository sheets, PersonRepository repository, ClaimRepository claims,
            ClaimNumbering numbering, Rollup rollup) throws InvalidPersonException {
        String user = AuditLine.user(http);
        String from = person.sheetId();
        String to = request.toSheetId();
        if (!"steward".equals(settings.role(from, user))) {
            throw new InvalidPersonException("Only a steward can transfer people.");
        }
        if (person.retired()) {
            throw new InvalidPersonException(person.name() + " is retired and cannot be transferred.");
        }
        if (to.equals(from)) {
            throw new InvalidPersonException("Choose another sheet to transfer to.");
        }
        if (sheets.isArchived(to)) {
            throw new InvalidPersonException("Sheet " + to + " is archived.");
        }
        sheets.loadOrCreate(to, user);
        Person into = mergeTarget(repository, to, person);
        if (into != null && into.retired()) {
            throw new InvalidPersonException(into.name() + " on sheet " + to + " is retired; nobody can be merged into them.");
        }
        if (into == null) {
            if (repository.nameInUse(to, person.name(), null)) {
                throw new InvalidPersonException(person.name() + " is already on sheet " + to + ".");
            }
            for (String alias : person.aliases()) {
                if (repository.nameInUse(to, alias, null)) {
                    throw new InvalidPersonException("The alias " + alias + " is already on sheet " + to + ".");
                }
            }
        }
        java.util.List<String> toTree = new java.util.ArrayList<>(sheets.tree(to));
        toTree.remove(to);
        if (repository.nameInSheets(toTree, person.name(), person.id())) {
            throw new InvalidPersonException(person.name() + " is already in use in the tree of sheet " + to + ".");
        }
        for (String alias : person.aliases()) {
            if (repository.nameInSheets(toTree, alias, person.id())) {
                throw new InvalidPersonException("The alias " + alias + " is already in use in the tree of sheet " + to + ".");
            }
        }
        if (into == null && person.contact() != null && repository.contactInUse(to, person.contact(), null)) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on sheet " + to + ".");
        }
        if (into != null) {
            repository.lock(Math.min(person.id(), into.id()));
            repository.lock(Math.max(person.id(), into.id()));
            Figures targetBefore = rollup.figures(to);
            claims.transferAll(from, to, person.id(), numbering::next);
            claims.moveAll(to, person.id(), into.id());
            repository.mergeArriving(person, into);
            return new PersonTransferred(person, repository.find(to, into.id()), targetBefore, true);
        }
        repository.lock(person.id());
        Figures targetBefore = rollup.figures(to);
        repository.transfer(person, to);
        claims.transferAll(from, to, person.id(),
                numbering::next);
        return new PersonTransferred(person, repository.find(to, person.id()), targetBefore, false);
    }

    /**
     * The person on the other sheet the arriving person merges into: the one whose name or alias equals (as names
     * are compared) the arriving name or one of their aliases; null when none. Refused when those match two people.
     */
    private static Person mergeTarget(PersonRepository repository, String to, Person person)
            throws InvalidPersonException {
        Person into = null;
        java.util.List<String> names = new java.util.ArrayList<>();
        names.add(person.name());
        names.addAll(person.aliases());
        for (String name : names) {
            Person match = repository.findByName(to, name);
            if (match == null) continue;
            if (into != null && into.id() != match.id()) {
                throw new InvalidPersonException(person.name() + " matches both " + into.name() + " and "
                        + match.name() + " on sheet " + to + ".");
            }
            into = match;
        }
        return into;
    }
}
