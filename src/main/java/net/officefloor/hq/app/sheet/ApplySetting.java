package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores the validated setting on the sheet (creating the sheet when never loaded) and publishes the sheet. */
public class ApplySetting {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidSetting setting,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.setClerkLimit(id, setting.value());
        audit.settingChanged(id, user, setting.key(),
                setting.value() == null ? "" : setting.value().toPlainString());
        sheet.set(repository.find(id));
    }
}
