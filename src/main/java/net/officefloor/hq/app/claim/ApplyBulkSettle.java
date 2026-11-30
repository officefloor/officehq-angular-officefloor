package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
 * Settles every selected claim in list order, each by the rules of settling one claim (one going to PENDING is
 * not refused), all in one batch. All or nothing: the first claim refused escalates, which rolls back every
 * claim settled before it (the batch runs in a savepoint), and the audit lines held back until then are dropped. When all go through, the
 * claims' own lines are written, then BATCH_SETTLED with the batch number, its claim count and the frozen
 * figures of those SETTLED added up.
 */
public class ApplyBulkSettle {
    public void apply(@PathVariable("sheetId") String sheetId, @Val BulkSettleRequest request, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings, PlatformTransactionManager transactions, Out<BulkSettleResponse> result)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        String key = UUID.randomUUID().toString();
        ClaimStatusChange settle = new ClaimStatusChange(request.user(), "SETTLED", List.of("OPEN"), "CLAIM_SETTLED",
                null, key);
        // the batch runs in a savepoint of its own: a refused claim rolls back every claim settled before it
        TransactionTemplate batchTx = new TransactionTemplate(transactions);
        batchTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        audit.hold();
        try {
            BulkSettleResponse settled = batchTx.execute(status -> {
                try {
                    return settle(id, request, settle, sheets, claims, people, audit, rollup, periods, settings);
                } catch (SheetNotFoundException | ClaimNotFoundException | InvalidClaimException refused) {
                    throw new Refused(refused);
                }
            });
            audit.release();
            result.set(settled);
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

    private static BulkSettleResponse settle(String id, BulkSettleRequest request, ClaimStatusChange settle,
            SheetRepository sheets, ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup,
            PeriodRepository periods, SettingsRepository settings)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        List<ClaimResponse> done = new ArrayList<>();
        for (Long cid : request.claimIds()) {
            done.add(ApplyClaimStatus.change(id, String.valueOf(cid), settle, sheets, claims, people, audit, rollup,
                    periods, settings));
        }
        Integer batch = done.stream().map(ClaimResponse::batch).filter(java.util.Objects::nonNull).findFirst()
                .orElse(null);
        BigDecimal total = BigDecimal.ZERO;
        for (ClaimResponse c : done) {
            if ("SETTLED".equals(c.status()) && c.settledDue() != null) {
                total = total.add(new BigDecimal(c.settledDue()));
            }
        }
        audit.change("BATCH_SETTLED", id, request.user(), "batch=" + batch, "count=" + done.size(),
                "total=" + total.setScale(2, RoundingMode.HALF_UP).toPlainString());
        return new BulkSettleResponse(batch, done.size(), done);
    }

    /** A claim refused inside the batch's savepoint: unchecked, so the savepoint rolls back. */
    private static final class Refused extends RuntimeException {
        Refused(Exception cause) {
            super(cause);
        }
    }
}
