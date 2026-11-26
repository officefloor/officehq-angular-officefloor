package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Transfers a person of the sheet to another sheet by id (a steward only; not a retired person, not to this sheet, not
 * to an archived sheet, not when their name or an alias is on another sheet of the other sheet's tree, and not when
 * their contact is already on the other sheet) and publishes this sheet. The person arrives on the other sheet with
 * their grades, terms, contact, aliases and claims (see {@link SheetRepository#transferPerson}) and leaves this sheet
 * entirely. When a person of the other sheet already has their name or an alias of theirs (as names are compared; their
 * name first, then their aliases in order), the arriving person is merged into that person exactly as a merge does
 * (see {@link SheetRepository#transferAndMergePerson}; refused when that person is retired), and their contact does
 * not matter. Each sheet writes PERSON_TRANSFERRED followed by its rollup lines; the other sheet writes PERSON_MERGED
 * after it when the person was merged.
 */
public class ApplyTransfer {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidTransfer transfer, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        String to = transfer.toSheet();
        if (to.equals(id)) {
            throw new InvalidPersonException("A person cannot be transferred to their own sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPersonException("Only a steward may transfer people");
        }
        if (repository.retiredFrom(id, pid) != null) {
            throw new InvalidPersonException("A retired person cannot be transferred");
        }
        if (repository.today(to) != null) {
            repository.lockSheet(to);
        }
        if (repository.isArchived(to)) {
            throw new InvalidPersonException("The sheet " + to + " is archived");
        }
        String name = repository.personName(id, pid);
        List<String> names = new ArrayList<>();
        names.add(name);
        names.addAll(repository.personAliases(id, pid));
        Long into = null;
        if (repository.today(to) != null) {
            for (String n : names) {
                into = repository.personIdByName(to, n);
                if (into != null) {
                    break;
                }
            }
        }
        if (into != null && repository.retiredFrom(to, into) != null) {
            throw new InvalidPersonException("A retired person cannot be merged into");
        }
        for (String n : names) {
            if (into == null && repository.nameOrAliasInUse(to, n)) {
                throw new InvalidPersonException("The name " + n + " is already on the sheet " + to);
            }
            if (repository.nameInTree(to, n, pid)) {
                throw new InvalidPersonException("The name " + n + " is already on a sheet of the tree of " + to);
            }
        }
        String contact = repository.personContact(id, pid);
        if (into == null && contact != null && repository.contactInUse(to, contact, null)) {
            throw new InvalidPersonException("The contact " + contact + " is already on the sheet " + to);
        }
        Sheet beforeFrom = repository.find(id);
        Sheet beforeTo = repository.today(to) == null ? null : repository.find(to);
        repository.ensure(to);
        String intoName = into == null ? null : repository.personName(to, into);
        if (into == null) {
            repository.transferPerson(id, pid, to);
        } else {
            repository.transferAndMergePerson(id, pid, to, into);
        }
        Sheet afterFrom = repository.find(id);
        audit.personTransferredTo(id, user, name, to);
        audit.rollup(id, user, beforeFrom, afterFrom);
        audit.personTransferredFrom(to, user, name, id);
        if (into != null) {
            audit.personMerged(to, user, name, intoName);
        }
        audit.rollup(to, user, beforeTo, repository.find(to));
        sheet.set(afterFrom);
    }
}
