package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Changes a plan's amount on the sheet's today, records the change and publishes the sheet. */
public class ApplyPlanAmount {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @Val ValidPlanAmount amount, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        SheetRepository.StoredPlan plan = repository.storedPlan(id, Ids.parse(planId));
        LocalDate today = repository.today(id);
        if (plan == null || today == null) {
            throw new PersonNotFoundException("No such plan on this sheet");
        }
        repository.lockSheet(id);
        repository.changePlanAmount(id, plan.id(), today, amount.amount());
        audit.planChanged(id, user, repository.personName(id, plan.personId()), plan.start(), amount.amount());
        sheet.set(repository.find(id));
    }
}
