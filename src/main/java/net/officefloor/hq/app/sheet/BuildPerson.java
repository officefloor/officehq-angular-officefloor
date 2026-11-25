package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated person to the sheet (creating the sheet when never loaded) and publishes the sheet. */
public class BuildPerson {
    public void build(@PathVariable("sheetId") String sheetId, @Val PersonRequest person, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.addPerson(id, person.name(), person.grade());
        sheet.set(repository.find(id));
    }
}
