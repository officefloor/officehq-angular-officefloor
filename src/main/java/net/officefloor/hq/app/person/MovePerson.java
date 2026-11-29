package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Swaps the loaded person with the one above or below them; the top cannot move up nor the bottom down. */
public class MovePerson {
    public void move(@Val ValidMove request, @Val Person person, PersonRepository repository,
            Out<PersonMoved> moved) throws InvalidPersonException {
        int position = repository.move(person.sheetId(), person.id(), request.up());
        if (position < 0) {
            throw new InvalidPersonException(request.up() ? "The person at the top cannot move up."
                    : "The person at the bottom cannot move down.");
        }
        moved.set(new PersonMoved(person.id(), position));
    }
}
