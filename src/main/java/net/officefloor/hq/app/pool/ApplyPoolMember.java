package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person to the pool; a pool or person not on the sheet, or a person already in the pool, is refused. */
public class ApplyPoolMember {

    public void apply(@Val NewPoolMember member, @Val Sheet sheet, PersonRepository people, SheetRepository sheets,
            Out<AddedPoolMember> added) throws InvalidPoolException {
        if (!sheet.hasPool(member.pool())) {
            throw new InvalidPoolException("There is no pool named \"" + member.pool() + "\".");
        }
        Person person = people.findByIdAndSheetId(member.personId(), sheet.getId())
                .orElseThrow(() -> new InvalidPoolException("That person is not on this sheet."));
        if (!sheet.addPoolMember(member.pool(), person.getId(), member.share())) {
            throw new InvalidPoolException(person.getName() + " is already in pool \"" + member.pool() + "\".");
        }
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
        added.set(new AddedPoolMember(member.pool(), person.getName(), member.share()));
    }
}
