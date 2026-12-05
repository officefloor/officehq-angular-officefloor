package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A user whose role the permission matrix allows to reassign (a steward by default) moves a DRAFT, OPEN or PENDING claim to another person on the sheet: it keeps its number and date,
 * loses any figure a statement bound it to, and is listed as the new person's newest claim. Refused, changing
 * nothing, for a user whose role may not reassign, a SETTLED or VOID claim, the claim's own person, or a date after
 * the new person retired. The claim as it now is goes on.
 */
public class ReassignClaim {
    public Claim apply(@Val Claim claim, @Val ReassignRequest body, ClaimRepository repository,
            PersonRepository people, SettingsRepository settings, HttpServletRequest request)
            throws InvalidClaimStatusException, InvalidClaimException, ClaimAfterRetirementException {
        if (!settings.allowed(claim.sheetId(), AuditLine.user(request), "reassign")) {
            throw new InvalidClaimStatusException("Your role may not move a claim to another person.");
        }
        if (claim.status() != ClaimStatus.DRAFT && !claim.status().isOpen()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be moved to another person.");
        }
        Person to = null;
        try {
            to = people.find(claim.sheetId(), Long.parseLong(body.personId()));
        } catch (NumberFormatException e) {
            // not an id: no such person
        }
        if (to == null) {
            throw new InvalidClaimException("No such person on this sheet.");
        }
        if (to.id() == claim.personId()) {
            throw new InvalidClaimException("The claim is already " + to.name() + "'s.");
        }
        RetirementGuard.check(to, claim.date());
        if (!repository.reassign(claim, to.id())) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; it was not moved.");
        }
        return claim.withPerson(to.id());
    }
}
