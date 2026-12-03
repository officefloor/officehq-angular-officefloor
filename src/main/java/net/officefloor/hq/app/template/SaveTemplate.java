package net.officefloor.hq.app.template;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/templates: save (add or replace) a claim template, audit it and answer with it. */
public class SaveTemplate {
    public void save(@PathVariable("sheetId") String sheetId, @Val ClaimTemplate template, ClaimTemplateStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<ClaimTemplate> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        ClaimTemplate saved = store.save(sheet, template);
        audit.record("TEMPLATE_SAVED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + saved.name()
                + " amount=" + saved.amount() + " note=" + saved.note());
        response.send(saved);
    }
}
