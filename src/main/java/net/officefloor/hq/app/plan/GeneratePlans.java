package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimForm;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/plans/generate: for every plan on the sheet, in the order they were
 *  added, add a DRAFT claim with the plan's amount for every plan date (the start, then every N days)
 *  up to the end and the sheet's today that it has not made one for yet, dated that day with an
 *  empty note, by the claim form's rules: a date the form refuses is skipped (and tried again next
 *  time). Returns how many were made, the claims made and the sheet's plans. */
public class GeneratePlans {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateRequest request,
            SheetStore sheets, SettingsStore settings, ClaimStore claims, PlanStore store, Audit audit,
            Rollup rollup, PeriodStore periods, PersonStore people, ObjectResponse<PlansGenerated> response)
            throws InvalidPlanException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPlanException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPlanException("Load the sheet first.");
        if (settings.viewer(sheet, user)) throw new InvalidPlanException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPlanException(Role.ARCHIVED_REFUSED);

        List<Claim> made = new ArrayList<>();
        for (Plan plan : store.list(sheet)) {
            LocalDate end = LocalDate.parse(plan.end());
            LocalDate last = end.isBefore(today) ? end : today;
            for (LocalDate d = LocalDate.parse(plan.start()); !d.isAfter(last); d = d.plusDays(plan.every())) {
                if (store.made(plan.id(), d)) continue;
                try {
                    Claim c = ClaimForm.add(sheet, String.valueOf(plan.personId()),
                            new ClaimRequest(plan.amount(), d.toString(), "", user, "", "", null), sheets, claims,
                            audit, rollup, periods, people, settings);
                    store.recordMade(plan.id(), d, c.id());
                    made.add(c);
                } catch (InvalidClaimException refused) {
                    // the claim form refuses this date: skipped, and tried again next time
                }
            }
        }
        response.send(new PlansGenerated(made.size(), made, store.list(sheet)));
    }
}
