package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Settle the selected claims all or nothing: when any of them cannot be settled by the user (any refusal settling
 * one claim gives; a claim sent to PENDING is not refused), none is settled, every one counts as refused and nothing
 * is written. Otherwise each is settled by the rules of settling one claim, in list order (people in the order they
 * were added, newest claim first within a person), they make the sheet's next batch, and a BATCH_SETTLED line follows
 * the claims' own lines.
 */
public class ApplyBulkSettle {
    public void apply(@Val BulkOpenChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, WatchRepository watches, PlatformTransactionManager transactions,
            Out<BulkSettleResponse> out) {
        BulkClaims.Selection selection = BulkClaims.inListOrder(change.sheetId(), change.claimIds(), claims, people);
        int selected = selection.found().size() + selection.missing();
        if (selection.missing() > 0 || selection.found().isEmpty()) {
            out.set(new BulkSettleResponse(0, selected, sheets.lastSettleBatch(change.sheetId())));
            return;
        }
        ClaimStatusChange settle = new ClaimStatusChange(change.sheetId(), change.user(), ClaimStatus.Action.SETTLE);
        List<Claim> done = new ArrayList<>();
        audit.hold();
        // The settles run in a transaction of their own, rolled back as a whole when any claim is refused.
        boolean refused;
        try {
            refused = Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(status -> {
                try {
                    for (Claim claim : selection.found()) {
                        done.add(ClaimTransition.apply(String.valueOf(claim.id()), settle, claims, people, rates,
                                periods, settings, sheets, audit, rollup, watches));
                    }
                    return false;
                } catch (ClaimNotFoundException | InvalidClaimException e) {
                    status.setRollbackOnly();
                    return true;
                }
            }));
        } catch (RuntimeException e) {
            audit.discard();
            throw e;
        }
        if (refused) {
            audit.discard();
            out.set(new BulkSettleResponse(0, selected, sheets.lastSettleBatch(change.sheetId())));
            return;
        }
        try {
            int batch = claims.nextSettleBatch(change.sheetId());
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (Claim claim : done) {
                claims.setSettleBatch(change.sheetId(), claim.id(), batch);
                if (claim.status() == ClaimStatus.SETTLED && claim.settledDue() != null) {
                    total = total.add(claim.settledDue());
                }
            }
            audit.record("BATCH_SETTLED sheet=" + change.sheetId() + " by=" + change.user() + " batch=" + batch
                    + " count=" + done.size() + " total=" + total.setScale(2).toPlainString());
            audit.release();
        } finally {
            audit.discard(); // nothing held is left behind on this thread
        }
        out.set(new BulkSettleResponse(done.size(), 0, sheets.lastSettleBatch(change.sheetId())));
    }
}
