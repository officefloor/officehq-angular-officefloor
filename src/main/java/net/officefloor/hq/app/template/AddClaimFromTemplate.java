package net.officefloor.hq.app.template;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.AddClaim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a DRAFT claim from a template: the template's amount and note as they are now, with no date (so the
 * entry date while set, else the sheet's today), added by every rule of the claim form. The claim keeps
 * them; changing the template later does not alter it.
 */
public class AddClaimFromTemplate {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody FromTemplateRequest request,
            SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, PersonRepository people,
            Audit audit, Rollup rollup, SettingRepository settings, ClaimTemplateRepository templates,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Choose a template.");
        ClaimTemplate template = templates.find(id, name);
        if (template == null) throw new InvalidSheetException("There is no template named " + name + ".");
        ClaimRequest claim = new ClaimRequest(request.by(), request.personId(), template.amount(), "", template.note());
        new AddClaim().add(sheetId, claim, sheets, claims, periods, people, audit, rollup, settings, response);
    }
}
