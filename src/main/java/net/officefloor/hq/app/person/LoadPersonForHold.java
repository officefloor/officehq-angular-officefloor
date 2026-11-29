package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Loads the person to hold or release and locks their row, so two users toggling the hold at once
 * toggle it one after the other; a person not on the sheet is refused.
 */
public class LoadPersonForHold {
    public void load(@Val ValidHold request, @PathVariable("personId") String personId,
            PersonRepository repository, Out<Person> person) throws InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("That person is not on this sheet.");
        }
        person.set(repository.findForUpdate(request.sheetId(), id)
                .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet.")));
    }
}
