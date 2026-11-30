package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyTemplate {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidTemplate request, SheetRepository sheets,
            TemplateRepository templates, SettingsRepository settings, Audit audit, Out<SettingsResponse> out)
            throws SheetNotFoundException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        templates.save(id, request.name(), request.amount(), request.note());
        audit.change("TEMPLATE_SAVED", id, request.user(), "name=" + request.name() + " amount="
                + request.amount().toPlainString() + " note=" + request.note());
        out.set(settings.settings(id));
    }
}
