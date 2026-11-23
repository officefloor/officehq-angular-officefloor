package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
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

/** Re-date each selected claim in list order (people in list order, by position, each person's claims
 *  newest first), each as its own change by the rules of re-dating one claim (see
 *  {@link ApplyRedate#refuseUnlessRedatable}); a claim that cannot be re-dated is left as it is and
 *  counted as refused. Each re-date is followed by its CLAIM_REDATED line and the ROLLUP and TOTALS
 *  lines it moved. A blank date is the sheet's today. */
public class BulkRedateClaims {

    public void redate(@Val BulkRedateSelection selected, @Val Sheet sheet, ClaimRepository claims,
            PersonRepository people, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            SheetRoleRepository roles, Audit audit, HttpServletRequest http, Out<BulkRedateResult> resultOut) {
        String user = Audit.user(http);
        String role = roles.roleOf(sheet.getId(), user);
        LocalDate date = selected.date() != null ? selected.date() : sheet.getToday();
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
            ordered = List.of(); // nothing changes: every selected claim is refused
        }
        int redated = 0;
        for (Claim claim : ordered) {
            try {
                ApplyRedate.refuseUnlessRedatable(claim, date, sheet, people, periods, role);
            } catch (InvalidClaimException e) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            LocalDate old = claim.getDate();
            claim.setDate(date);
            claims.save(claim);
            claims.flush();
            String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName)
                    .orElse("");
            List<String> fields = new ArrayList<>(List.of("person=" + person,
                    "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
            if (claim.getNumber() != null) {
                fields.add("number=" + claim.getNumber());
            }
            fields.add("old=" + old);
            fields.add("new=" + claim.getDate());
            audit.change("CLAIM_REDATED", sheet.getId(), user, fields.toArray(String[]::new));
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            redated++;
        }
        resultOut.set(new BulkRedateResult(redated, selected.claimIds().size() - redated));
    }
}
