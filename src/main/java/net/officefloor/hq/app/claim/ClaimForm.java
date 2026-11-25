package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;

/** The claim form's add, for other features that add claims by its rules (not a REST step). */
public final class ClaimForm {

    private ClaimForm() {
    }

    /** Add a claim to a person by every rule of the claim form; the claim as stored. */
    public static Claim add(String sheet, String personId, ClaimRequest request, SheetStore sheets, ClaimStore store,
            Audit audit, Rollup rollup, PeriodStore periods, PersonStore people, SettingsStore roles)
            throws InvalidClaimException {
        return AddClaim.add(sheet, personId, request, sheets, store, audit, rollup, periods, people, roles);
    }

    /** Edit a claim by every rule of the claim form (writing CLAIM_EDITED); the claim as stored. */
    public static Claim edit(String sheet, long claimId, ClaimRequest request, SheetStore sheets, ClaimStore store,
            Audit audit, Rollup rollup, PeriodStore periods, PersonStore people, SettingsStore roles)
            throws InvalidClaimException {
        return EditClaim.edit(sheet, String.valueOf(claimId), request, sheets, store, audit, rollup, periods, people, roles);
    }
}
