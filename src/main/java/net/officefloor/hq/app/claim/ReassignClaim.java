package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A user whose role the permission matrix allows to reassign (a steward by default) moves a DRAFT, OPEN or PENDING claim to another person on the sheet: it keeps its date and, unless a draft (which has no number), takes the next number of the sequence it
 * would be numbered in (as {@link OpenClaim} numbers), its old number never used again;
 * loses any figure a statement bound it to, and is listed as the new person's newest claim. Refused, changing
 * nothing, for a user whose role may not reassign, a SETTLED or VOID claim, the claim's own person, or a date after
 * the new person retired. The claim as it now is goes on.
 */
public class ReassignClaim {
    public Claim apply(@Val Claim claim, @Val ReassignRequest body, ClaimRepository repository,
            PersonRepository people, SettingsRepository settings, SheetRepository sheets, PeriodRepository periods,
            HttpServletRequest request)
            throws InvalidClaimStatusException, InvalidClaimException, ClaimAfterRetirementException {
        return move(claim, body.personId(), AuditLine.user(request), repository, people, settings, sheets, periods,
                false);
    }

    /**
     * Moves the claim by the rules above; {@code sameAllowed} lets a bulk move re-list a claim under its own
     * person (as the newest) rather than refuse it.
     */
    static Claim move(Claim claim, String personId, String user, ClaimRepository repository,
            PersonRepository people, SettingsRepository settings, SheetRepository sheets, PeriodRepository periods,
            boolean sameAllowed)
            throws InvalidClaimStatusException, InvalidClaimException, ClaimAfterRetirementException {
        if (!settings.allowed(claim.sheetId(), user, "reassign")) {
            throw new InvalidClaimStatusException("Your role may not move a claim to another person.");
        }
        if (claim.status() != ClaimStatus.DRAFT && !claim.status().isOpen()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be moved to another person.");
        }
        Person to = null;
        try {
            to = people.find(claim.sheetId(), Long.parseLong(personId));
        } catch (NumberFormatException e) {
            // not an id: no such person
        }
        if (to == null) {
            throw new InvalidClaimException("No such person on this sheet.");
        }
        if (!sameAllowed && to.id() == claim.personId()) {
            throw new InvalidClaimException("The claim is already " + to.name() + "'s.");
        }
        RetirementGuard.check(to, claim.date());
        if (!repository.reassign(claim, to.id())) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; it was not moved.");
        }
        Claim moved = claim.withPerson(to.id());
        if (claim.number() == null) {
            return moved;
        }
        return moved.withNumber(OpenClaim.number(moved, repository, sheets, settings, periods));
    }
}
