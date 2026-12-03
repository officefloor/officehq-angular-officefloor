package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/aliases: give the person an alias (not equal, as names
 * are compared, to any name or alias on the sheet), audit it and answer with the person.
 */
public class AddAlias {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val AliasFields fields, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person person = store.find(sheet, id);
        if (person == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person changed = store.addAlias(sheet, person, fields.alias());
        audit.record("PERSON_ALIAS_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name="
                + person.name() + " alias=" + fields.alias());
        response.send(changed);
    }
}
