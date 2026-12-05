package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Takes a blank start as the sheet's today and refuses an end before the start, or a sheet named that is not one of
 * the sheet's descendants.
 */
public class CheckPlan {
    public void check(@Val PlanFields fields, @Val Sheet sheet, SheetRepository sheets, Out<ValidPlan> plan)
            throws InvalidPlanException {
        LocalDate start = fields.start() == null ? sheet.todayDate() : fields.start();
        if (fields.end().isBefore(start)) {
            throw new InvalidPlanException("The plan's end " + fields.end() + " is before its start " + start + ".");
        }
        if (fields.sheet() != null && !sheets.descendants(sheet.id()).contains(fields.sheet())) {
            throw new InvalidPlanException("The sheet " + fields.sheet() + " is not a descendant of this sheet.");
        }
        plan.set(new ValidPlan(fields.amountCents(), start, fields.every(), fields.end(), fields.day(), fields.sheet()));
    }
}
