package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.statement.Rollup;

/**
 * Edit a DRAFT claim's amount as the claim form would, keeping its date, note, corrects, ref and tags: audited as
 * CLAIM_EDITED. A claim that is not a DRAFT, already has the amount, or that the claim form would refuse (locked by
 * another, in a closed period, after a retirement, with lines, a correction too large) is left as it is.
 */
public final class DraftAmounts {
    private DraftAmounts() {
    }

    /** True when the claim was edited. */
    public static boolean edit(String sheetId, long claimId, BigDecimal amount, String user, ClaimRepository claims,
            PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup) {
        ClaimResponse current = claims.find(sheetId, claimId).orElse(null);
        if (current == null || !"DRAFT".equals(current.status())
                || new BigDecimal(current.amount()).compareTo(amount) == 0) {
            return false;
        }
        if (current.lockedBy() != null && !current.lockedBy().equals(user)) {
            return false;
        }
        LocalDate date = LocalDate.parse(current.date());
        try {
            ClosedPeriods.refuse(periods, sheetId, current);
            Retirement.refuse(people, sheetId, current.personId(), date);
            Corrections.refuse(claims, sheetId, current.personId(), current.corrects(), amount, claimId);
        } catch (InvalidClaimException e) {
            return false;
        }
        if (claims.hasLines(sheetId, claimId)) {
            return false;
        }
        Rollup.Snapshot before = rollup.take(sheetId);
        ClaimResponse edited = claims.update(sheetId, claimId, amount, date, current.note(), current.corrects(),
                current.ref(), current.tags()).orElse(null);
        if (edited == null) {
            return false;
        }
        claims.setEditedBy(sheetId, claimId, user);
        edited = claims.find(sheetId, claimId).orElse(edited);
        String name = people.name(sheetId, edited.personId()).orElse("");
        audit.change("CLAIM_EDITED", sheetId, user, "person=" + name, "amount=" + edited.amount(),
                "date=" + edited.date());
        rollup.record(sheetId, user, before);
        return true;
    }
}
