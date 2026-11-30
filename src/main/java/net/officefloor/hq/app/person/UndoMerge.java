package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Undoes the last merge into the loaded person: only the steward who made it, and only on the sheet's today
 * it was made. The merged person is back at the end of the list with the claims that came from them (as they
 * are now) and their own aliases; patron, pool and other changes the merge made stay.
 */
public class UndoMerge {
    public void undo(@Val ValidMergeUndo request, @Val Person person, PersonRepository repository, ClaimRepository claims,
            Out<MergeUndone> undone) throws InvalidPersonException {
        repository.lockSheet(request.sheetId());
        PersonRepository.LastMerge last = repository.lastMergeInto(request.sheetId(), person.id());
        if (last == null) {
            throw new InvalidPersonException("No one has been merged into " + person.name() + " to undo.");
        }
        if (!request.user().equals(last.by())) {
            throw new InvalidPersonException("Only the steward who merged " + last.name() + " into " + person.name()
                    + " can undo it.");
        }
        if (!last.on().equals(repository.today(request.sheetId()))) {
            throw new InvalidPersonException("A merge can only be undone on the day it was made.");
        }
        List<Long> moved = repository.mergedClaims(request.sheetId(), last.mergedId(), person.id());
        repository.unmerge(request.sheetId(), last.mergedId(), person.id());
        claims.moveTo(request.sheetId(), moved, last.mergedId());
        undone.set(new MergeUndone(last.name(), person.name()));
    }
}
