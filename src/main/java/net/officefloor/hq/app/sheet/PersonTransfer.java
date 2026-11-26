package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;

/**
 * The transfer rules and lines shared by a transfer ({@link ApplyTransfer}) and the undo of one
 * ({@link ApplyTransferUndo}).
 */
final class PersonTransfer {

    private PersonTransfer() {
    }

    /**
     * Transfers a person of sheet {@code id} (known to exist) to sheet {@code to} by the transfer rules, writing the
     * transfer's lines; returns sheet {@code id} after. Throws (having written nothing) when refused.
     */
    static Sheet transfer(SheetRepository repository, SheetAudit audit, String id, long pid, String to, String user)
            throws InvalidPersonException {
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
        return afterFrom;
    }
}
