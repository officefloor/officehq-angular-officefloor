package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Takes the chosen template's amount and note as they are now into the claim's fields, with no date (so it is dated
 * like a claim with no date), no correction, reference or tags; refuses a template not on the sheet.
 */
public class ClaimFromTemplate {
    public void take(@Val ValidTemplateChoice choice, @Val Sheet sheet, TemplateRepository repository,
            Out<ValidClaim> fields) throws InvalidClaimException {
        Template t = repository.find(sheet.id(), choice.name());
        if (t == null) throw new InvalidClaimException("There is no template \"" + choice.name() + "\" on the sheet.");
        fields.set(new ValidClaim(t.amountCents(), null, t.note(), null, null, null));
    }
}
