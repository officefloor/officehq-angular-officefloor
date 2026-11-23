package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Settle each selected claim in list order (people in list order, by position, each person's claims
 *  newest first), each as its own change by exactly the rules of settling one claim (see
 *  {@link ApplyClaimAction}), by the signed-in user: it writes its CLAIM_SETTLED (or CLAIM_PENDING) line and
 *  the ROLLUP and TOTALS lines it moved. A claim that goes PENDING counts as settled; a selected claim that
 *  cannot be settled (or is not on the sheet) refuses the whole bulk settle: none is settled, every selected
 *  claim counts as refused and nothing is written. Otherwise the bulk settle is the sheet's next batch: each
 *  claim carries the batch number, and after the claims' own lines BATCH_SETTLED is written with the batch,
 *  the count of claims and the frozen dues of those SETTLED added up. */
public class BulkSettleClaims {

    public void settle(@Val BulkSettleRequest selected, @Val Sheet sheet, ClaimRepository claims,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            SheetRoleRepository roles, Audit audit, HttpServletRequest http, Out<BulkSettleResult> resultOut,
            ClaimNumbering numbering, PersonWatchRepository watches,
            net.officefloor.hq.app.sheet.SheetRepository sheets) {
        String user = Audit.user(http);
        Set<Long> ids = new HashSet<>(selected.claimIds());
        List<Person> persons = people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId());
        Map<Long, List<Claim>> byPerson = claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()).stream()
                .filter(c -> ids.contains(c.getId()))
                .collect(Collectors.groupingBy(Claim::getPersonId));
        List<Claim> ordered = new ArrayList<>();
        for (Person p : persons) {
            ordered.addAll(byPerson.getOrDefault(p.getId(), List.of()));
        }
        int settled = 0;
        boolean refused = sheet.isArchived() // an archived sheet changes nothing
                || ordered.size() != selected.claimIds().size(); // a selected claim not on the sheet
        for (Claim claim : refused ? List.<Claim>of() : ordered) {
            try {
                ApplyClaimAction.refuse(ClaimAction.SETTLE, claim, sheet, people, rates, user, periods, roles);
            } catch (InvalidClaimException e) {
                refused = true; // all or nothing: one refusal refuses them all
                break;
            }
        }
        if (refused) {
            ordered = List.of();
        }
        Integer batch = null;
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim claim : ordered) {
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            ClaimNumber number;
            try {
                number = ApplyClaimAction.change(ClaimAction.SETTLE, claim, sheet, claims, people, rates, user,
                        periods, roles, numbering);
            } catch (InvalidClaimException e) {
                throw new IllegalStateException("Claim " + claim.getId() + " passed its settle check", e);
            }
            if (batch == null) {
                batch = (sheet.getLastBatch() == null ? 0 : sheet.getLastBatch()) + 1;
                sheet.setLastBatch(batch);
                sheets.saveAndFlush(sheet);
            }
            claim.setBatch(batch);
            claims.flush();
            if (claim.getStatus() == ClaimStatus.SETTLED && claim.getSettledDue() != null) {
                total = total.add(claim.getSettledDue());
            }
            AuditClaimAction.record(ClaimAction.SETTLE, claim, number, new ClaimReason(""), sheet, people, audit,
                    user);
            AuditClaimAction.notifyWatchers(ClaimAction.SETTLE, claim, number, sheet, people, watches, audit, user);
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            settled++;
        }
        if (batch != null) {
            audit.change("BATCH_SETTLED", sheet.getId(), user, "batch=" + batch, "count=" + settled,
                    "total=" + total.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        }
        resultOut.set(new BulkSettleResult(settled, selected.claimIds().size() - settled));
    }
}
