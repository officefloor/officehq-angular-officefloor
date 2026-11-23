package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimInput;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonChecks;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the quick-add and check it by the person form's and the claim form's rules before anything
 *  is loaded or written: the person as a grade A add, the claim with the sheet's today and no note. */
public class ValidateQuickAdd {

    public void validate(@RequestBody QuickAddRequest request, Out<PersonRequest> person, Out<ClaimInput> claim)
            throws InvalidPersonException, InvalidClaimException {
        PersonRequest checkedPerson = PersonChecks.check(
                new PersonRequest(request == null ? null : request.name(), "A", null));
        ClaimInput checkedClaim = ClaimChecks.check(
                new ClaimRequest(request == null ? null : request.amount(), "", "", "", "", ""));
        person.set(checkedPerson);
        claim.set(checkedClaim);
    }
}
