package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Split an amount (more than 0.00, less than the claim's amount) off an OPEN claim not deferred and not in a closed
 * period, by a user whose role may open a claim. The claim keeps the rest of its amount and is released from any
 * statement binding; a new OPEN claim with the split-off amount, the same date, note and tags, the next number, opened by
 * the user, its due-by fixed now from the terms in force on the date, and split from the original's number, is listed
 * as the person's newest claim. Writes CLAIM_SPLIT (the original, ending into=&lt;new number&gt;), then CLAIM_OPENED
 * for the new claim, then the rollup lines. Anything else is refused, changing nothing.
 */
public class ApplyClaimSplit {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimSplitChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, Out<ClaimSplit> out)
            throws ClaimNotFoundException, InvalidClaimException {
        Claim before = ClaimSplitting.check(claimId, change, claims, periods, settings);
        Rollup.Snapshot figures = rollup.snapshot(change.sheetId());
        ClaimSplit split = ClaimSplitting.perform(before, change, claims, people, rates, periods, settings, sheets, audit);
        rollup.record(change.sheetId(), change.user(), figures);
        out.set(split);
    }
}
