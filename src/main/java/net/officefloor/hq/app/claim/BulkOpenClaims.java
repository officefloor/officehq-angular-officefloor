package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Open each selected claim in list order (people in list order, by position, each person's claims
 *  newest first), each as its own change: it takes the sheet's next number and records who opened it,
 *  then its CLAIM_OPENED line and the ROLLUP and TOTALS lines it moved. A selected claim that cannot be
 *  opened (not a draft, dated in a closed period, not on the sheet, the user's role may not open, its due is above the note threshold with an empty note, its person is flagged and the user is not a steward, or its person already has as many OPEN or PENDING claims in its period as the period caps)
 *  is left as it is and counted as
 *  refused. */
public class BulkOpenClaims {

    public void open(@Val BulkOpenRequest selected, @Val Sheet sheet, ClaimRepository claims, SheetRepository sheets,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            Audit audit, HttpServletRequest http, Out<BulkOpenResult> resultOut, ClaimNumbering numbering,
            net.officefloor.hq.app.setting.SheetRoleRepository roles) {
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
        int opened = 0;
        boolean steward = net.officefloor.hq.app.setting.SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user));
        if (sheet.isArchived() || !sheet.allows("open", roles.roleOf(sheet.getId(), user))) {
            ordered = List.of();
        }
        for (Claim claim : ordered) {
            try {
                ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "opened", ClaimResponse.dueBy(claim, sheet));
            } catch (InvalidClaimException e) {
                continue;
            }
            if (!ClaimAction.OPEN.allowedFrom(claim.getStatus())) {
                continue;
            }
            try {
                ApplyClaimAction.refuseIfFlagged(claim, sheet, people, steward);
                ApplyClaimAction.refuseIfNoteRequired(claim, sheet, people, rates);
                ClosedPeriods.refuseIfOverCap(periods, claims, sheet, claim);
            } catch (InvalidClaimException e) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            boolean review = ApplyClaimAction.needsReview(claim, sheet, people, rates);
            if (!review) {
                claim.setNumber(numbering.next(sheet, ClaimResponse.dueBy(claim, sheet)));
            }
            claim.setOpenedBy(user);
            claim.setStatus(review ? ClaimStatus.REVIEW : ClaimAction.OPEN.to());
            if (review) {
                claim.setReviewDay(sheet.getToday());
            }
            ClaimLog.record(claim, sheet, people, rates, user);
            claims.save(claim);
            claims.flush();
            if (review) {
                audit.change(ClaimAction.REVIEW_EVENT, sheet.getId(), user,
                        "person=" + names.getOrDefault(claim.getPersonId(), ""),
                        "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate());
            } else {
                audit.change(ClaimAction.OPEN.event(), sheet.getId(), user,
                        "person=" + names.getOrDefault(claim.getPersonId(), ""),
                        "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate(),
                        "number=" + claim.getNumber());
            }
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            opened++;
        }
        resultOut.set(new BulkOpenResult(opened, selected.claimIds().size() - opened));
    }
}
