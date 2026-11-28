package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add an alias to a person: not blank, and (ignoring case) equal to no name or alias on the sheet.
 * A refusal writes nothing. Responds with the person, aliases included.
 */
public class AddAlias {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody AliasRequest request, SheetRepository sheets, PersonRepository people, Audit audit,
            SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String alias = request == null || request.alias() == null ? "" : request.alias().trim();
        if (alias.isEmpty()) throw new InvalidSheetException("Enter an alias.");
        if (alias.length() > 200) throw new InvalidSheetException("The alias is too long.");
        if (people.nameTaken(id, alias, null))
            throw new InvalidSheetException("The name " + alias + " is already in use.");
        if (people.treeNameTaken(id, alias))
            throw new InvalidSheetException("The name " + alias + " is already in use on a sheet of this sheet's tree.");
        people.addAlias(id, pid, alias);
        audit.record("PERSON_ALIAS_ADDED sheet=" + id + " by=" + by + " name=" + person.name() + " alias=" + alias);
        PersonResponse saved = people.find(id, pid);
        response.send(saved != null ? saved : person);
    }
}
