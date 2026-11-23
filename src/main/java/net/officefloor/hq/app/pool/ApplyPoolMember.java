package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person, or another pool, to the pool; a pool or person not on the sheet, or a person already
 *  in the pool, is refused. A pool as the member is refused when it is already a member of a pool, when
 *  it would contain itself through any chain, or when the chain of pools would be more than three deep. */
public class ApplyPoolMember {

    /** How many pools deep a chain of pools may go. */
    private static final int MAX_DEPTH = 3;

    public void apply(@Val NewPoolMember member, @Val Sheet sheet, PersonRepository people, SheetRepository sheets,
            Out<AddedPoolMember> added) throws InvalidPoolException {
        if (sheet.crew(member.pool()) != null) {
            throw new InvalidPoolException("Pool \"" + member.pool() + "\" is a crew: its members are the crew's.");
        }
        if (!sheet.hasPool(member.pool())) {
            throw new InvalidPoolException("There is no pool named \"" + member.pool() + "\".");
        }
        if (member.memberPool() != null) {
            addPool(member, sheet);
            sheets.saveAndFlush(sheet);
            added.set(new AddedPoolMember(member.pool(), member.memberPool(), member.share(), member.from(),
                    member.to()));
            return;
        }
        Person person = people.findByIdAndSheetId(member.personId(), sheet.getId())
                .orElseThrow(() -> new InvalidPoolException("That person is not on this sheet."));
        if (!sheet.addPoolMember(member.pool(), person.getId(), member.share(), member.from(), member.to())) {
            throw new InvalidPoolException(person.getName() + " is already in pool \"" + member.pool() + "\".");
        }
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
        added.set(new AddedPoolMember(member.pool(), person.getName(), member.share(), member.from(),
                member.to()));
    }

    private static void addPool(NewPoolMember member, Sheet sheet) throws InvalidPoolException {
        String pool = member.pool();
        String child = member.memberPool();
        if (!sheet.hasPool(child) && sheet.crew(child) == null) {
            throw new InvalidPoolException("There is no pool named \"" + child + "\".");
        }
        if (sheet.poolContains(child, pool)) {
            throw new InvalidPoolException("Pool \"" + pool + "\" cannot contain itself.");
        }
        String above = sheet.parentPool(child);
        if (above != null) {
            throw new InvalidPoolException("Pool \"" + child + "\" is already a member of pool \"" + above + "\".");
        }
        if (sheet.poolDepth(pool) + sheet.poolHeight(child) > MAX_DEPTH) {
            throw new InvalidPoolException("A chain of pools is at most " + MAX_DEPTH + " deep.");
        }
        sheet.addPoolPoolMember(pool, child, member.share(), member.from(), member.to());
    }
}
