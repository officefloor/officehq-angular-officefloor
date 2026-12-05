package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward re-dates an OPEN or PENDING claim. Its due-by stays as it was fixed and a figure bound by a statement
 * stays bound; as a claim belongs to the period of its due-by, its period and number stay as they are.
 * Refused, changing nothing, for a user who is not a steward, a claim in another status, or a new date after the
 * person's retirement (a claim whose due-by is in a closed period is refused before).
 * The claim as it now is goes on.
 */
public class RedateClaim {
    public Claim apply(@Val ValidRedate body, @Val Claim claim, ClaimRepository repository, PersonRepository people,
            SettingsRepository settings, HttpServletRequest request)
            throws InvalidClaimStatusException, ClaimAfterRetirementException {
        return redate(claim, body.date(), AuditLine.user(request), repository, people, settings);
    }

    /** Re-dates the claim to {@code next} as the user, exactly as the row's re-date does; gives back the claim as it now is. */
    static Claim redate(Claim claim, LocalDate next, String user, ClaimRepository repository,
            PersonRepository people, SettingsRepository settings)
            throws InvalidClaimStatusException, ClaimAfterRetirementException {
        String sheetId = claim.sheetId();
        if (!"steward".equals(settings.role(sheetId, user))) {
            throw new InvalidClaimStatusException("Only a steward can re-date a claim.");
        }
        if (!claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only an OPEN or PENDING claim can be re-dated; this one is "
                    + claim.status() + ".");
        }
        RetirementGuard.check(people.find(sheetId, claim.personId()), next);
        if (!repository.redate(claim, next)) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; it was not re-dated.");
        }
        return claim.withDate(next);
    }
}
