package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Open each selected claim that can be opened, in list order (people in the order they were added,
 * newest claim first within a person), so they are numbered in that order; each that cannot be
 * opened is refused and left as it is.
 */
public class ApplyBulkOpen {
    public void apply(@Val BulkOpenChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, Out<BulkOpenResponse> out) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (String raw : new LinkedHashSet<>(change.claimIds())) {
            Claim claim = null;
            try {
                claim = claims.find(change.sheetId(), Long.parseLong(raw == null ? "" : raw.trim())).orElse(null);
            } catch (NumberFormatException e) {
                // not a claim id: refused
            }
            if (claim == null) {
                refused++;
            } else {
                found.add(claim);
            }
        }
        found.sort(Comparator.comparingLong(Claim::personId).thenComparing(Comparator.comparingLong(Claim::listed).reversed()));
        ClaimStatusChange open = new ClaimStatusChange(change.sheetId(), change.user(), ClaimStatus.Action.OPEN);
        int opened = 0;
        for (Claim claim : found) {
            try {
                ClaimTransition.apply(String.valueOf(claim.id()), open, claims, people, rates, periods, settings,
                        sheets, audit, rollup);
                opened++;
            } catch (ClaimNotFoundException | InvalidClaimException e) {
                refused++;
            }
        }
        out.set(new BulkOpenResponse(opened, refused));
    }
}
