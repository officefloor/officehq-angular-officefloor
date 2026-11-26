package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Pauses a plan of the sheet from the sheet's today and publishes the sheet. Pausing a paused plan is refused. */
public class ApplyPlanPause {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        SheetRepository.StoredPlan plan = repository.storedPlan(id, Ids.parse(planId));
        LocalDate today = repository.today(id);
        if (plan == null || today == null) {
            throw new PersonNotFoundException("No such plan on this sheet");
        }
        repository.lockSheet(id);
        if (repository.planPaused(id, plan.id())) {
            throw new InvalidClaimException("The plan is already paused");
        }
        repository.pausePlan(id, plan.id(), today);
        audit.planPaused(id, user, repository.personName(id, plan.personId()), plan.start());
        sheet.set(repository.find(id));
    }
}
