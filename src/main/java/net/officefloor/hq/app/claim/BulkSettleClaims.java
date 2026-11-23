package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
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

/** Settle each selected claim in list order (people in the order they were added, each person's claims
 *  newest first), each as its own change by exactly the rules of settling one claim (see
 *  {@link ApplyClaimAction}), by the signed-in user: it writes its CLAIM_SETTLED (or CLAIM_PENDING) line and
 *  the ROLLUP and TOTALS lines it moved. A claim that goes PENDING counts as settled; a selected claim that
 *  cannot be settled (or is not on the sheet) is left as it is and counted as refused. */
public class BulkSettleClaims {

    public void settle(@Val BulkSettleRequest selected, @Val Sheet sheet, ClaimRepository claims,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            SheetRoleRepository roles, Audit audit, HttpServletRequest http, Out<BulkSettleResult> resultOut,
            ClaimNumbering numbering, PersonWatchRepository watches) {
        String user = Audit.user(http);
        Set<Long> ids = new HashSet<>(selected.claimIds());
        List<Person> persons = people.findBySheetIdOrderByIdAsc(sheet.getId());
        Map<Long, List<Claim>> byPerson = claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()).stream()
                .filter(c -> ids.contains(c.getId()))
                .collect(Collectors.groupingBy(Claim::getPersonId));
        List<Claim> ordered = new ArrayList<>();
        for (Person p : persons) {
            ordered.addAll(byPerson.getOrDefault(p.getId(), List.of()));
        }
        int settled = 0;
        if (sheet.isArchived()) {
            ordered = List.of(); // an archived sheet changes nothing: every selected claim is refused
        }
        for (Claim claim : ordered) {
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            ClaimNumber number;
            try {
                number = ApplyClaimAction.change(ClaimAction.SETTLE, claim, sheet, claims, people, rates, user,
                        periods, roles, numbering);
            } catch (InvalidClaimException e) {
                continue;
            }
            claims.flush();
            AuditClaimAction.record(ClaimAction.SETTLE, claim, number, new ClaimReason(""), sheet, people, audit,
                    user);
            AuditClaimAction.notifyWatchers(ClaimAction.SETTLE, claim, number, sheet, people, watches, audit, user);
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            settled++;
        }
        resultOut.set(new BulkSettleResult(settled, selected.claimIds().size() - settled));
    }
}
