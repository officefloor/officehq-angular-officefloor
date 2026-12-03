package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonRules;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a quick-add by the person form's and the claim form's rules before anything is written. */
public class ValidateQuickAdd {
    public void validate(@RequestBody QuickAddRequest request, Out<QuickAddFields> fields)
            throws InvalidSheetRequestException {
        QuickAddRequest r = request == null ? new QuickAddRequest(null, null) : request;
        fields.set(new QuickAddFields(PersonRules.check(new PersonRequest(r.name(), "A", null, null, null, null)),
                ClaimRules.check(new ClaimRequest(r.amount(), null, ""))));
    }
}
