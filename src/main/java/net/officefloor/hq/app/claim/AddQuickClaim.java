package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;

/** Adds the person when they are not on the sheet yet, then the draft claim, in the one transaction. */
public class AddQuickClaim {
    public void add(@Val ValidQuickAdd request, PersonRepository people, ClaimRepository claims,
            Out<QuickAdded> added) throws InvalidClaimException {
        var c = request.claim();
        var person = request.existing();
        boolean adding = person == null;
        if (adding) {
            people.lockTree(c.sheetId());
            if (people.takenInTree(c.sheetId(), request.person().name(), null)) {
                throw new InvalidClaimException("That name is already in use on this sheet.");
            }
            try {
                person = people.insert(c.sheetId(), request.person().name(), request.person().grade(), null, null, null, c.user());
            } catch (DuplicateKeyException e) {
                throw new InvalidClaimException("That name is already in use on this sheet.");
            }
        }
        var claim = claims.insert(c.sheetId(), person.id(), c.amount(), request.date(), c.note(), c.user(), null, c.ref(), null);
        claims.log(claim, c.user());
        added.set(new QuickAdded(person, claim, adding));
    }
}
