package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated person to the sheet (creating the sheet when never loaded) and publishes the sheet. */
public class BuildPerson {
    public void build(@PathVariable("sheetId") String sheetId, @Val PersonRequest person, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        if (repository.nameInUse(id, person.name(), null)) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        try {
            repository.addPerson(id, person.name(), person.grade());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        sheet.set(repository.find(id));
    }
}
