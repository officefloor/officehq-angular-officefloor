package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/template-claims: add a DRAFT claim with the named
 *  template's amount and note as they are now, with no date (so the claim form's default date), by
 *  every rule of the claim form. The claim keeps no link to the template. */
public class AddTemplateClaim {
    public void create(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TemplateClaimRequest request, TemplateStore templates, SheetStore sheets, ClaimStore store,
            Audit audit, Rollup rollup, PeriodStore periods, PersonStore people, SettingsStore roles,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.template() == null ? "" : request.template().trim();
        String user = request == null || request.user() == null ? "" : request.user();
        if (name.isEmpty()) throw new InvalidClaimException("Choose a template.");
        ClaimTemplate t = templates.find(sheet, name);
        if (t == null) throw new InvalidClaimException("No such template on this sheet.");
        ClaimRequest claim = new ClaimRequest(t.amount(), "", t.note(), user, "", "", "");
        response.send(AddClaim.add(sheet, personId, claim, sheets, store, audit, rollup, periods, people, roles));
    }
}
