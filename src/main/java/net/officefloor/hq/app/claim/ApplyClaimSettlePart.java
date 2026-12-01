package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Part-settles an OPEN claim: the amount is split off exactly as a split does, and the new claim is settled at
 * once by the user exactly as a settle does (going to PENDING when the clerk limit says so). The four-eyes rules
 * and the proof rule are judged on the original claim, not the new one (whose opener is the user). All or
 * nothing: a split or settle that would be refused rolls back the whole action (in a savepoint) and the audit
 * lines held back until then are dropped.
 */
public class ApplyClaimSettlePart {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimSplit change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings,
            PlatformTransactionManager transactions, Out<ClaimSplitResponse> result)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        audit.hold();
        try {
            ClaimSplitResponse done = tx.execute(status -> {
                try {
                    return settlePart(id, claimId, change, sheets, claims, people, audit, rollup, periods, settings);
                } catch (SheetNotFoundException | ClaimNotFoundException | InvalidClaimException refused) {
                    throw new Refused(refused);
                }
            });
            audit.release();
            result.set(done);
        } catch (Refused refused) {
            Exception cause = (Exception) refused.getCause();
            if (cause instanceof SheetNotFoundException e) {
                throw e;
            } else if (cause instanceof ClaimNotFoundException e) {
                throw e;
            }
            throw (InvalidClaimException) cause;
        } finally {
            audit.drop();
        }
    }

    private static ClaimSplitResponse settlePart(String id, String claimId, ClaimSplit change,
            SheetRepository sheets, ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup,
            PeriodRepository periods, SettingsRepository settings)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse original = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"OPEN".equals(original.status())) {
            throw new InvalidClaimException(
                    "Only an OPEN claim can be part-settled; this one is " + original.status() + ".");
        }
        // the four-eyes rules and the proof rule are judged on the original claim
        ApplyClaimStatus.fourEyesAndProof(id, cid, original, change.user(), false, claims, settings);
        ClaimSplitResponse split = ApplyClaimSplit.split(id, claimId, change, sheets, claims, people, audit, rollup,
                periods, settings);
        ClaimStatusChange settle = new ClaimStatusChange(change.user(), "SETTLED", List.of("OPEN"), "CLAIM_SETTLED");
        ClaimResponse settled = ApplyClaimStatus.change(id, String.valueOf(split.created().id()), settle, sheets,
                claims, people, audit, rollup, periods, settings, true);
        return new ClaimSplitResponse(split.original(), settled);
    }

    /** Carries a refusal out of the savepoint, so it rolls back. */
    private static final class Refused extends RuntimeException {
        Refused(Exception cause) {
            super(cause);
        }
    }
}
