package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Transfers the loaded person to the other sheet: not a retired person. When their name or an alias is
 * already the name or an alias of one person on the other sheet (as names are compared), they are merged
 * into that person, exactly as a merge does (not into a retired person). Otherwise their contact must not
 * be on the other sheet. Arriving as themselves, they arrive with their dated grades, terms, contact,
 * aliases, statements and claims (each numbered claim numbered anew on the other sheet, keeping any
 * figure a statement bound it to; references dropped) and leave this sheet entirely.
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
        List<String> aliases = repository.aliases(request.sheetId(), current.id());
        // the person already on the other sheet going by the arriving name or an alias, if any: they are merged into
        Person into = null;
        List<String> texts = new ArrayList<>();
        texts.add(current.name());
        texts.addAll(aliases);
        for (String text : texts) {
            Optional<Person> found = repository.findByName(to, text);
            if (found.isEmpty()) continue;
            if (into != null && into.id() != found.get().id()) {
                throw new InvalidPersonException(current.name() + " goes by names of more than one person on sheet " + to + ".");
            }
            into = found.get();
        }
        for (String text : texts) {
            if (repository.treeTaken(to, text, request.sheetId(), current.id())) {
                throw new InvalidPersonException(text.equals(current.name())
                        ? current.name() + " is already a name on sheet " + to + "."
                        : "The alias " + text + " is already a name on sheet " + to + ".");
            }
        }
        if (into != null) {
            if (into.retired()) {
                throw new InvalidPersonException(into.name() + " is retired, so no one can be merged into them.");
            }
            Rollup.Figures departed = rollup.forget(request.sheetId(), current.id());
            claims.transferAll(request.sheetId(), current.id(), to);
            claims.moveAll(to, current.id(), into.id());
            repository.transferInto(request.sheetId(), current, to, into, request.user());
            transferred.set(new Transferred(current.name(), departed, into.name()));
            return;
        }
        if (repository.contactTaken(to, current.contact(), null)) {
            throw new InvalidPersonException("The contact " + current.contact() + " is already on sheet " + to + ".");
        }
        // a sheet id never used starts an empty sheet, as loading it would
        sheets.openOrCreate(to, request.user());
        Rollup.Figures departed = rollup.forget(request.sheetId(), current.id());
        claims.transferAll(request.sheetId(), current.id(), to);
        repository.transfer(request.sheetId(), current, to, request.user());
        transferred.set(new Transferred(current.name(), departed, null));
    }
}
