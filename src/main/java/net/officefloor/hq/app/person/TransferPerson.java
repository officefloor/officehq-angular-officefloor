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
 * claim takes the other sheet's next number, in the order they were opened; statement figures and references
 * dropped, the statement count back to 0), and leave this sheet entirely (patron links, pool memberships,
 * holds and watches dropped). Refused, changing nothing, for a user who is not a steward, a retired person,
 * this sheet's own id, an archived sheet, or a name, alias or contact already on the other sheet
 * (a name or alias also when already used on another sheet of its tree).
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
        if (repository.nameInUse(to, person.name(), null)) {
            throw new InvalidPersonException(person.name() + " is already on sheet " + to + ".");
        }
        for (String alias : person.aliases()) {
            if (repository.nameInUse(to, alias, null)) {
                throw new InvalidPersonException("The alias " + alias + " is already on sheet " + to + ".");
            }
        }
        java.util.List<String> toTree = sheets.tree(to);
        if (repository.nameInSheets(toTree, person.name(), person.id())) {
            throw new InvalidPersonException(person.name() + " is already in use in the tree of sheet " + to + ".");
        }
        for (String alias : person.aliases()) {
            if (repository.nameInSheets(toTree, alias, person.id())) {
                throw new InvalidPersonException("The alias " + alias + " is already in use in the tree of sheet " + to + ".");
            }
        }
        if (person.contact() != null && repository.contactInUse(to, person.contact(), null)) {
            throw new InvalidPersonException("The contact " + person.contact() + " is already on sheet " + to + ".");
        }
        repository.lock(person.id());
        Figures targetBefore = rollup.figures(to);
        repository.transfer(person, to);
        claims.transferAll(from, to, person.id(),
                numbering::next);
        return new PersonTransferred(person, repository.find(to, person.id()), targetBefore);
    }
}
