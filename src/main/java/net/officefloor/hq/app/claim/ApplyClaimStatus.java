package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Move the claim to its next status when the stored status allows it; otherwise refuse and change nothing. */
public class ApplyClaimStatus {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimStatusChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, WatchRepository watches, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        claimOut.set(ClaimTransition.apply(claimId, change, claims, people, rates, periods, settings, sheets, audit, rollup, watches));
    }
}
