package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Turns the named template of the sheet into the claim the claim form would take: its amount and note as they are
 * now, no date (so it is dated like a claim with no date). Refused when the sheet has no template of that name.
 */
public class ValidateTemplateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateClaimRequest request,
            SheetRepository repository, Out<ValidClaim> claim) throws InvalidSheetIdException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        String name = request == null || request.template() == null ? "" : request.template().trim();
        ClaimTemplate template = name.isEmpty() ? null : repository.template(id, name);
        if (template == null) {
            throw new InvalidClaimException("Choose a template");
        }
        claim.set(ClaimRules.check(template.amount(), null, template.note(), null));
    }
}
