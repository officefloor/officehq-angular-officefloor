package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Saves the validated claim template on the sheet (creating the sheet when never loaded), replacing the template of
 * the same name, and publishes the sheet. The sheet's row is locked first, so two saves of one name cannot both insert.
 */
public class ApplyTemplate {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidTemplate template,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        repository.saveTemplate(id, template.name(), template.amount(), template.note());
        audit.templateSaved(id, user, template.name(), template.amount(), template.note());
        sheet.set(repository.find(id));
    }
}
