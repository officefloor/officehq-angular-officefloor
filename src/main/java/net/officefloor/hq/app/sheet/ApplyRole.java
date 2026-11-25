package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Assigns the validated role to its user name on the sheet (creating the sheet when never loaded) and publishes the sheet. */
public class ApplyRole {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRole role,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.setRole(id, role.user(), role.role());
        audit.roleSet(id, user, role.user(), role.role());
        sheet.set(repository.find(id));
    }
}
