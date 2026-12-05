package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.holiday.HolidayRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Part-settles an OPEN claim: splits the amount off it exactly as {@link SplitClaim} does, then settles the new
 * claim at once as the signed-in user exactly as {@link SettleClaim} does (PENDING above the clerk limit). The
 * four-eyes rules and the proof rule are judged on the original claim (the new claim's opener is the user, who
 * may still part-settle). A split or settle that would be refused refuses the whole action and nothing changes.
 */
public class SettlePartClaim {
    public PartSettle apply(@Val Claim claim, @Val ValidSplit body, ClaimRepository repository,
            PersonRepository people, RateRepository rates, SettingsRepository settings, SheetRepository sheets,
            PeriodRepository periods, HolidayRepository holidays, Rollup rollup, HttpServletRequest request)
            throws InvalidClaimStatusException, InvalidClaimException {
        String user = AuditLine.user(request);
        if (!settings.allowed(claim.sheetId(), user, "settle")) {
            throw new InvalidClaimStatusException("Your role may not settle a claim.");
        }
        if (claim.status() == ClaimStatus.OPEN) {
            if (claim.openedBy() != null && claim.openedBy().equals(user)) {
                throw new InvalidClaimStatusException("The user who opened a claim cannot settle part of it.");
            }
            if (user.equals(repository.editedBy(claim.id()))) {
                throw new InvalidClaimStatusException("The user who last edited a claim cannot settle part of it.");
            }
            if (!claim.deferredOn(sheets.today(claim.sheetId()))) {
                Long due = SettlingDue.of(claim, repository, people, rates, settings, sheets);
                ProofCheck.check(claim, due, settings, people, repository, "settled");
            }
        }
        ClaimSplit split = SplitClaim.split(claim, body.amountCents(), user, repository, people, sheets, settings,
                periods, holidays);
        Figures afterSplit = rollup.figures(claim.sheetId());
        Claim part = split.part();
        if (part.deferredOn(sheets.today(part.sheetId()))) {
            throw new InvalidClaimStatusException("The new claim is deferred and cannot be settled.");
        }
        if (!part.status().canBecome(ClaimStatus.SETTLED)) {
            throw new InvalidClaimStatusException(
                    "A " + part.status() + " claim cannot become " + ClaimStatus.SETTLED + ".");
        }
        Long due = SettlingDue.of(part, repository, people, rates, settings, sheets);
        Claim settled = SettleClaim.fix(part, user, due, repository, people, settings, sheets, periods);
        return new PartSettle(split, afterSplit, settled);
    }
}
