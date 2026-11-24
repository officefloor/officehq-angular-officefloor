package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** After a plan's amount is changed, give its new amount to the claims it generated that are still DRAFT
 *  (oldest first), each as the claim form would edit it: one the form would refuse (due-by in a closed period,
 *  locked by another user's open editor, its amount the sum of its lines, its date after its person's
 *  retirement) keeps its amount. Each edited claim is written as CLAIM_EDITED (in the audit of the sheet it is
 *  on), then the figures the edits moved. Claims in any other status, or already of the new amount, are left. */
public class EditPlanDrafts {

    public void edit(@Val Plan plan, @Val Sheet sheet, ClaimRepository claims, SheetRepository sheets,
            PersonRepository people, PeriodRepository periods, RateRepository rates, StatementRepository statements,
            Audit audit, HttpServletRequest http) {
        String user = Audit.user(http);
        Map<String, Sheet> onSheets = new LinkedHashMap<>();
        Map<String, RollupSnapshot> before = new LinkedHashMap<>();
        record Edited(Sheet on, Claim claim, String person) {
        }
        List<Edited> edited = new ArrayList<>();
        for (Claim claim : claims.findByPlanSheetAndPlanSeqOrderByIdAsc(sheet.getId(), plan.getSeq())) {
            if (claim.getStatus() != ClaimStatus.DRAFT || claim.getAmount().compareTo(plan.getAmount()) == 0) {
                continue;
            }
            Sheet on = onSheets.get(claim.getSheetId());
            if (on == null) {
                on = claim.getSheetId().equals(sheet.getId()) ? sheet
                        : sheets.findById(claim.getSheetId()).orElse(null);
                if (on == null || on.isArchived()) {
                    continue;
                }
                onSheets.put(on.getId(), on);
                before.put(on.getId(), RollupSnapshot.of(on, people, claims, rates, statements));
            }
            Person person = people.findByIdAndSheetId(claim.getPersonId(), on.getId()).orElse(null);
            try {
                ClosedPeriods.refuseIfClosed(periods, on.getId(), "edited", ClaimResponse.dueBy(claim, on));
                if (claim.isLockedByOther(user)) {
                    continue;
                }
                if (claim.hasLines()) {
                    continue;
                }
                if (person != null) {
                    RetiredPeople.refuseIfAfterRetirement(person, claim.getDate());
                }
            } catch (InvalidClaimException e) {
                continue; // the claim form would refuse it: it keeps its amount
            }
            claim.setAmount(plan.getAmount());
            claim.setEditedBy(user);
            claims.save(claim);
            edited.add(new Edited(on, claim, person == null ? "" : person.getName()));
        }
        if (edited.isEmpty()) {
            return;
        }
        claims.flush(); // a refused write fails here, before anything is audited
        for (Edited e : edited) {
            Claim claim = e.claim();
            String fields = "person=" + e.person() + " amount=" + claim.getAmount().setScale(2).toPlainString()
                    + " date=" + claim.getDate() + (claim.getNumber() == null ? "" : " number=" + claim.getNumber());
            audit.change("CLAIM_EDITED", e.on().getId(), user, fields);
        }
        for (Sheet on : onSheets.values()) {
            RollupLines.record(before.get(on.getId()), RollupSnapshot.of(on, people, claims, rates, statements), on,
                    audit, user);
        }
    }
}
