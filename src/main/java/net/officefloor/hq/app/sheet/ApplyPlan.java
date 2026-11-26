package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated plan to a person of the sheet (a blank start takes the sheet's today; a named sheet
 *  that is not one of the sheet's descendants is refused) and publishes the sheet. */
public class ApplyPlan {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidPlan plan, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        LocalDate start = plan.start() == null ? repository.today(id) : plan.start();
        if (plan.end().isBefore(start)) {
            throw new InvalidClaimException("The end date cannot be before the start date");
        }
        if (plan.sheet() != null && !repository.descendants(id).contains(plan.sheet())) {
            throw new InvalidClaimException("The plan's sheet must be a descendant of this sheet");
        }
        repository.addPlan(id, pid, plan.amount(), start, plan.every(), plan.day(), plan.end(), plan.sheet());
        audit.planAdded(id, user, repository.personName(id, pid), plan.amount(), start, plan.every(), plan.day(),
                plan.end(), plan.sheet());
        sheet.set(repository.find(id));
    }
}
