package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Transfers the loaded person to the other sheet: not a retired person, and not when their name, an alias
 * or their contact is already on the other sheet. They arrive with their dated grades, terms, contact,
 * aliases and claims (each numbered claim numbered anew on the other sheet; statements and references
 * dropped) and leave this sheet entirely.
 */
public class TransferPerson {
    public void transfer(@Val ValidTransfer request, @Val Person person, PersonRepository repository,
            ClaimRepository claims, Rollup rollup, net.officefloor.hq.app.sheet.SheetRepository sheets, Out<Transferred> transferred) throws InvalidPersonException {
        // lock both sheets, always in the same order, so concurrent transfers between them take turns
        String first = request.sheetId().compareTo(request.toSheetId()) < 0 ? request.sheetId() : request.toSheetId();
        String second = first.equals(request.sheetId()) ? request.toSheetId() : request.sheetId();
        java.util.TreeSet<String> locks = new java.util.TreeSet<>(repository.treeOf(request.sheetId()));
        locks.addAll(repository.treeOf(request.toSheetId()));
        locks.add(first);
        locks.add(second);
        for (String lock : locks) repository.lockSheet(lock);
        Person current = repository.findForUpdate(request.sheetId(), person.id())
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet."));
        if (current.retired()) {
            throw new InvalidPersonException(current.name() + " is retired and cannot be transferred.");
        }
        String to = request.toSheetId();
        if (repository.nameOrAliasTaken(to, current.name(), null)
                || repository.treeTaken(to, current.name(), request.sheetId(), current.id())) {
            throw new InvalidPersonException(current.name() + " is already a name on sheet " + to + ".");
        }
        for (String alias : repository.aliases(request.sheetId(), current.id())) {
            if (repository.nameOrAliasTaken(to, alias, null)
                    || repository.treeTaken(to, alias, request.sheetId(), current.id())) {
                throw new InvalidPersonException("The alias " + alias + " is already a name on sheet " + to + ".");
            }
        }
        if (repository.contactTaken(to, current.contact(), null)) {
            throw new InvalidPersonException("The contact " + current.contact() + " is already on sheet " + to + ".");
        }
        // a sheet id never used starts an empty sheet, as loading it would
        sheets.openOrCreate(to, request.user());
        Rollup.Figures departed = rollup.forget(request.sheetId(), current.id());
        claims.transferAll(request.sheetId(), current.id(), to);
        repository.transfer(request.sheetId(), current, to);
        transferred.set(new Transferred(current.name(), departed));
    }
}
