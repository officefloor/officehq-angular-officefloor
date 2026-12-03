package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * The claim fields of a claim made from a template: the template's amount and note as stored now, no date (so
 * it is dated like a claim added with none), checked by the claim form's rules.
 */
public class ValidateTemplateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateClaimRequest request,
            ClaimTemplateStore store, Out<ClaimFields> fields) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String name = request == null || request.template() == null ? "" : request.template().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a template.");
        }
        ClaimTemplate template = store.find(sheet, name);
        if (template == null) {
            throw new InvalidSheetRequestException("There is no template \"" + name + "\".");
        }
        fields.set(ClaimRules.check(new ClaimRequest(template.amount(), "", template.note())));
    }
}
