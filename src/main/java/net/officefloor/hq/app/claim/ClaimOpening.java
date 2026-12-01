package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;

/** Opens a claim for another feature exactly as the open button does (every rule, audit line and rollup). */
public final class ClaimOpening {
    private ClaimOpening() {
    }

    /** Open a DRAFT claim as the user; answers the opened claim, or refuses as the open button would. */
    public static ClaimResponse open(String sheetId, long claimId, String user, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        ClaimStatusChange open = new ClaimStatusChange(user, "OPEN", List.of("DRAFT"), "CLAIM_OPENED");
        return ApplyClaimStatus.change(sheetId, String.valueOf(claimId), open, sheets, claims, people, audit, rollup,
                periods, settings);
    }
}
