package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Give the person an alias; refuses one equal (as names are compared) to any name or alias on the
 *  sheet. */
public class AddAlias {

    public void add(@Val AliasInput input, @Val Person person, @Val Sheet sheet, PersonRepository people, SheetTree tree)
            throws InvalidPersonException {
        if (people.nameOrAliasTaken(sheet.getId(), input.alias())) {
            throw new InvalidPersonException("That name is already in use on this sheet.");
        }
        if (tree.takenInTree(sheet.getId(), input.alias())) {
            throw new InvalidPersonException(SheetTree.NAME_IN_TREE);
        }
        person.addAlias(input.alias());
        people.save(person);
    }
}
