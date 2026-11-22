package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonChange;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonRules;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a quick-add with the person form's rules (the name, grade A) and the claim form's rules (the amount; the sheet's today, an empty note). */
public class ValidateQuickClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody QuickClaimRequest request,
            SheetRepository sheets, Out<QuickClaimChange> out) throws InvalidClaimException {
        QuickClaimRequest r = request == null ? new QuickClaimRequest(null, null, null) : request;
        PersonChange person;
        try {
            person = PersonRules.check(sheetId, new PersonRequest(r.user(), r.name(), "A", null, null), sheets);
        } catch (InvalidPersonException e) {
            throw new InvalidClaimException(e.getMessage());
        }
        ClaimChange claim = ClaimRules.check(sheetId, new ClaimRequest(r.user(), r.amount(), "", "", ""), sheets);
        out.set(new QuickClaimChange(person.name(), claim));
    }
}
