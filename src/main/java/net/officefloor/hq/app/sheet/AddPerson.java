package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a person to a sheet. A blank name or an unknown grade is refused and nothing changes. */
public class AddPerson {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request, SheetStore store,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String name = People.name(request);
        String grade = People.grade(request);
        store.ensure(id);
        store.addPerson(id, name, grade);
        sheet.set(SheetResponse.of(id, store));
    }
}
