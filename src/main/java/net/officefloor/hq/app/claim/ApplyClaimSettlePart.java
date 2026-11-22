package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Part-settle an OPEN claim: split the amount off exactly as a split does, then settle the new claim at once by the
 * user exactly as a settle does (to PENDING when the clerk limit says so). The four-eyes rules and the proof rule are
 * judged on the original claim (the new claim's opener is the user). Any refusal of the split or the settle refuses
 * the whole action, before anything is written. Writes the split's lines and rollup, then the settle's line.
 */
public class ApplyClaimSettlePart {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimSplitChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, WatchRepository watches,
            Out<ClaimSplit> out) throws ClaimNotFoundException, InvalidClaimException {
        String sheetId = change.sheetId();
        Claim before = ClaimSplitting.check(claimId, change, claims, periods, settings);
        if (!settings.permits(sheetId, "settle", change.user())) {
            throw new InvalidClaimException("Your role may not settle a claim on this sheet");
        }
        ClaimTransition.judgeSettle(sheetId, change.user(), before, claims, people, rates, settings, sheets);
        audit.hold();
        try {
            Rollup.Snapshot figures = rollup.snapshot(sheetId);
            ClaimSplit split = ClaimSplitting.perform(before, change, claims, people, rates, periods, settings, sheets, audit);
            rollup.record(sheetId, change.user(), figures);
            Claim settled = ClaimTransition.apply(String.valueOf(split.created().id()),
                    new ClaimStatusChange(sheetId, change.user(), ClaimStatus.Action.SETTLE), claims, people, rates,
                    periods, settings, sheets, audit, rollup, watches, true);
            Claim original = claims.find(sheetId, before.id()).orElseThrow();
            audit.release();
            out.set(new ClaimSplit(original, settled));
        } finally {
            audit.discard(); // nothing held is left behind on this thread
        }
    }
}
