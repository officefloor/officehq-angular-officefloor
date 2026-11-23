package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimInput;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.sheet.ClaimTemplate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** The claim a template gives now: its amount and note as the store holds them, no date (the date a
 *  claim with no date takes), checked as the claim form checks them. */
public class ClaimFromTemplate {

    public void resolve(@Val TemplateClaimRequest request, @Val Sheet sheet, Out<ClaimInput> claim)
            throws InvalidClaimException {
        ClaimTemplate template = sheet.template(request.template())
                .orElseThrow(() -> new InvalidClaimException("There is no template \"" + request.template() + "\"."));
        claim.set(ClaimChecks.check(new ClaimRequest(template.getAmount().setScale(2).toPlainString(), "",
                template.getNote(), "", "", "")));
    }
}
