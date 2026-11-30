package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonChecks;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a quick-add before anything is written, by every rule of the person and claim forms: the
 * person as added with grade A, and a claim of the amount dated the sheet's today with an empty note
 * (refused inside a closed period). Finds the person already on the sheet by name, ignoring case and
 * surrounding spaces.
 */
public class ValidateQuickAdd {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody QuickAddRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            Out<ValidQuickAdd> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String user = request == null ? null : request.user();
        String name = request == null ? null : request.name();
        String amount = request == null ? null : request.amount();
        PersonRequest person;
        try {
            // a new person takes the sheet's default grade, falling back to A when that grade is retired
            String id = sheetId == null ? "" : sheetId.trim();
            String grade = viewerRoles.defaultGrade(id);
            if (people.gradeRetired(id, grade)) grade = "A";
            person = PersonChecks.check(sheetId, new PersonRequest(user, name, grade, null, null, null, null), people);
        } catch (InvalidPersonException e) {
            throw new InvalidClaimException(e.getMessage());
        }
        ValidClaim claim = ValidateClaim.check(sheetId, new ClaimRequest(user, amount, "", "", "", "", ""), claims);
        var date = claims.entryDate(claim.sheetId());
        var existing = people.findByName(claim.sheetId(), person.name()).orElse(null);
        ClosedPeriods.refuse(periods, claim.sheetId(), existing != null
                ? claims.dueByOf(claim.sheetId(), existing.id(), date)
                : claims.dueByOfNew(claim.sheetId(), person.grade(), date));
        if (existing != null) {
            RetiredPeople.refuse(claims, claim.sheetId(), existing.id(), date);
        }
        body.set(new ValidQuickAdd(person, claim, date, existing));
    }
}
