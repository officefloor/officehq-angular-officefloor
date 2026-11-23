package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Swap the person with the one above (up) or below (down) in the sheet's list; the top person cannot
 *  move up nor the bottom one down. Publishes their new position, counting from 1. */
public class MovePerson {

    public void move(@Val MoveInput input, @Val Sheet sheet, @Val Person person, PersonRepository repository,
            Out<MovedPosition> movedOut) throws InvalidPersonException {
        List<Person> list = repository.findBySheetIdOrderByPositionAscIdAsc(sheet.getId());
        // Make the positions distinct and in list order, so a swap of two is a swap in the list.
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setPosition(i + 1);
        }
        int at = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(person.getId())) {
                at = i;
            }
        }
        int to = input.up() ? at - 1 : at + 1;
        if (at < 0 || to < 0 || to >= list.size()) {
            throw new InvalidPersonException(input.up() ? person.getName() + " is already at the top of the list."
                    : person.getName() + " is already at the bottom of the list.");
        }
        Person other = list.get(to);
        Person moving = list.get(at);
        moving.setPosition(to + 1);
        other.setPosition(at + 1);
        repository.saveAll(list);
        movedOut.set(new MovedPosition(to + 1));
    }
}
