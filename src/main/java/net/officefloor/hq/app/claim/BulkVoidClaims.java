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
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Void each selected claim in list order (people in list order, by position, each person's claims
 *  newest first), each as its own change by exactly the rules of voiding one claim (the reason it needs
 *  while the sheet has void reasons, its status, closed periods, the user's role, a settled claim only by a
 *  steward within its days): its CLAIM_VOIDED line, then the ROLLUP and TOTALS lines it moved. A selected
 *  claim that cannot be voided (or is not on the sheet, or the sheet is archived) is left as it is and
 *  counted as refused. */
public class BulkVoidClaims {

    public void voidAll(@Val BulkVoidRequest selected, @Val Sheet sheet, ClaimRepository claims,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            Audit audit, HttpServletRequest http, Out<BulkVoidResult> resultOut, ClaimNumbering numbering,
            SheetRoleRepository roles) {
        String user = Audit.user(http);
        ClaimReason reason = new ClaimReason(selected.reason());
        Set<Long> ids = new HashSet<>(selected.claimIds());
        List<Person> persons = people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId());
        Map<Long, List<Claim>> byPerson = claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()).stream()
                .filter(c -> ids.contains(c.getId()))
                .collect(Collectors.groupingBy(Claim::getPersonId));
        List<Claim> ordered = new ArrayList<>();
        for (Person p : persons) {
            ordered.addAll(byPerson.getOrDefault(p.getId(), List.of()));
        }
        if (sheet.isArchived()) {
            ordered = List.of();
        }
        int voided = 0;
        for (Claim claim : ordered) {
            try {
                ApplyClaimAction.refuseIfVoidReasonMissing(reason, sheet);
                ApplyClaimAction.refuse(ClaimAction.VOID, claim, sheet, people, rates, user, periods, roles);
            } catch (InvalidClaimException e) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            ClaimNumber number;
            try {
                number = ApplyClaimAction.make(ClaimAction.VOID, claim, sheet, claims, people, rates, user, periods,
                        roles, numbering);
            } catch (InvalidClaimException e) {
                continue;
            }
            if (!reason.value().isEmpty()) {
                claim.setVoidReason(reason.value());
                claims.save(claim);
            }
            claims.flush();
            AuditClaimAction.record(ClaimAction.VOID, claim, number, reason, sheet, people, audit, user);
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit,
                    user);
            voided++;
        }
        resultOut.set(new BulkVoidResult(voided, selected.claimIds().size() - voided));
    }
}
