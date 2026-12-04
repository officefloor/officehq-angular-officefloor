package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimFieldsCheck;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the quick-add from the body and checks it by the person and claim forms' rules before anything is
 * written: a name is required, and the amount must be a valid claim amount. The claim is dated the sheet's
 * today, with an empty note.
 */
public class ValidateQuickAdd {
    public void validate(@RequestBody QuickAddRequest request, Out<QuickAddName> name, Out<ValidClaim> claim)
            throws InvalidPersonException, InvalidClaimException {
        String typed = request == null || request.name() == null ? "" : request.name().trim();
        if (typed.isEmpty()) {
            throw new InvalidPersonException("A name is required.");
        }
        ValidClaim valid = ClaimFieldsCheck.check(request.amount(), null, "");
        name.set(new QuickAddName(typed));
        claim.set(valid);
    }
}
