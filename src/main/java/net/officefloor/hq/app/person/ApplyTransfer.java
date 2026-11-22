package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A steward transfers a person to another sheet by id. The person arrives there with their grades, terms, contact,
 * aliases and claims (status, dates, notes, frozen figures, tags, logs and statement bindings) and their statements; each numbered claim takes the other sheet's
 * next number in the order the claims were opened. References are lost; the person leaves this
 * sheet entirely. When the person's name or an alias
 * is already on the other sheet (as names are compared), the arriving person is merged into the person holding it there,
 * as a merge does: their claims listed after that person's, their name and aliases joined to that person's, their bound
 * figures kept and their statements joined to that person's. Refused for anyone but a steward, a retired person, this sheet's own id, an archived other sheet, when
 * the names belong to more than one person there or to a retired one, and when their contact is already on the other
 * sheet (other than on the person merged into).
 */
public class ApplyTransfer {
    public void apply(@PathVariable("personId") String personId, @Val TransferChange change, PersonRepository people,
            SettingsRepository settings, PersonTransfers transfers, Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException {
        String sheetId = change.sheetId();
        String to = change.toSheetId();
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person person = people.find(sheetId, id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward may transfer people");
        }
        personOut.set(transfers.transfer(sheetId, change.user(), person, to));
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
