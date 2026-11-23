package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

/** Move each selected claim to the chosen person in list order (people in list order, by position,
 *  each person's claims newest first), each as its own change by the rules of moving one claim: only a
 *  role the permission matrix allows moves; a SETTLED or VOID claim, a correction, a claim whose due-by
 *  falls in a closed period or that is dated after the new person's retirement is left as it is and
 *  counted as refused. Each move is followed by its CLAIM_REASSIGNED line and the ROLLUP and TOTALS
 *  lines it moved. */
public class BulkReassignClaims {

    public void reassign(@Val BulkReassignSelection selected, @Val Sheet sheet, ClaimRepository claims,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            SheetRoleRepository roles, ClaimNumbering numbering, Audit audit, HttpServletRequest http, Out<BulkReassignResult> resultOut) {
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
        Map<Long, String> names = persons.stream().collect(Collectors.toMap(Person::getId, Person::getName,
                (a, b) -> a));
        Optional<Person> target = people.findByIdAndSheetId(selected.toPersonId(), sheet.getId());
        if (sheet.isArchived() || target.isEmpty()
                || !sheet.allows("reassign", roles.roleOf(sheet.getId(), user))) {
            ordered = List.of(); // nothing moves: every selected claim is refused
        }
        int moved = 0;
        for (Claim claim : ordered) {
            Person to = target.get();
            ClaimStatus status = claim.getStatus();
            if (status != ClaimStatus.DRAFT && status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
                continue;
            }
            if (claim.isCorrection()) {
                continue;
            }
            try {
                ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "moved", ClaimResponse.dueBy(claim, sheet));
                RetiredPeople.refuseIfAfterRetirement(to, claim.getDate());
            } catch (InvalidClaimException e) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            String from = names.getOrDefault(claim.getPersonId(), "");
            claim.setPersonId(to.getId());
            claim.unbind();
            ApplyReassign.renumber(claim, sheet, numbering);
            claims.save(claim);
            claims.relist(claim.getId());
            claims.flush();
            List<String> fields = new ArrayList<>(List.of("person=" + to.getName(),
                    "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
            if (claim.getNumber() != null) {
                fields.add("number=" + claim.getNumber());
            }
            fields.add("from=" + from);
            fields.add("to=" + to.getName());
            audit.change("CLAIM_REASSIGNED", sheet.getId(), user, fields.toArray(String[]::new));
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            moved++;
        }
        resultOut.set(new BulkReassignResult(moved, selected.claimIds().size() - moved));
    }
}
