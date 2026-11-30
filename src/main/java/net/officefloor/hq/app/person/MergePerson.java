package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Merges the loaded person into another on the sheet: neither may be retired, and a person cannot be
 * merged into themselves. The merged person's claims (each keeping any figure a statement bound it to),
 * statements (counted with the other's; the other's last statement stays theirs, or having none becomes
 * the merged person's), aliases, patrons, patronage and pool memberships
 * go to the other, the rest of what is kept about them is dropped, and they leave the sheet.
 */
public class MergePerson {
    public void merge(@Val ValidMerge request, @Val Person person, PersonRepository repository,
            net.officefloor.hq.app.claim.ClaimRepository claims, net.officefloor.hq.app.pool.PoolRepository pools, Rollup rollup,
            Out<Merged> merged) throws InvalidPersonException {
        repository.lockSheet(request.sheetId());
        if (person.id() == request.intoId()) {
            throw new InvalidPersonException("A person cannot be merged into themselves.");
        }
        Person into = repository.findForUpdate(request.sheetId(), request.intoId())
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet."));
        if (person.retired()) {
            throw new InvalidPersonException(person.name() + " is retired and cannot be merged.");
        }
        if (into.retired()) {
            throw new InvalidPersonException(into.name() + " is retired, so no one can be merged into them.");
        }
        Rollup.Figures departed = rollup.forget(request.sheetId(), person.id());
        java.util.List<Long> moved = claims.listOfPerson(request.sheetId(), person.id()).stream()
                .map(net.officefloor.hq.app.claim.Claim::id).toList();
        claims.moveAll(request.sheetId(), person.id(), into.id());
        pools.moveMembers(person.id(), into.id());
        repository.merge(request.sheetId(), person, into, request.user(), moved);
        merged.set(new Merged(person.name(), into.name(), departed));
    }
}
