package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Re-date each selected claim, in list order (people in list positions, newest claim first within a person), by
 * the rules of the row's re-date: only a steward, only an OPEN or PENDING claim, not in a closed period, not after
 * the person's retirement. Each re-dated claim writes its CLAIM_REDATED and rollup lines; each refused is left as it is.
 */
public class ApplyBulkRedate {
    public void apply(@Val BulkRedateChange change, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, Audit audit, Rollup rollup,
            Out<BulkRedateResponse> out) {
        String sheetId = change.sheetId();
        BulkClaims.Selection selection = BulkClaims.inListOrder(sheetId, change.claimIds(), claims, people);
        boolean steward = settings.roleOf(sheetId, change.user()) == Role.STEWARD;
        int redated = 0;
        int refused = selection.missing();
        for (Claim selected : selection.found()) {
            try {
                if (!steward) {
                    throw new InvalidClaimException("Only a steward can re-date a claim");
                }
                Claim before = claims.find(sheetId, selected.id()).orElseThrow(() -> new InvalidClaimException("gone"));
                ApplyClaimRedate.redate(sheetId, change.user(), before, change.date(), claims, people, periods, audit,
                        rollup);
                redated++;
            } catch (InvalidClaimException e) {
                refused++;
            }
        }
        out.set(new BulkRedateResponse(redated, refused));
    }
}
