package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the plan to the person; a blank start takes the sheet's today. An end before the start is refused,
 *  as is a named sheet that is not one of this sheet's descendants. */
public class ApplyPlan {

    public void apply(@Val PlanInput input, @Val Sheet sheet, @Val Person person, SheetRepository sheets,
            Out<Plan> planOut) throws InvalidPlanException {
        LocalDate start = input.start() != null ? input.start() : sheet.getToday();
        if (input.end().isBefore(start)) {
            throw new InvalidPlanException("The end date must be on or after the start date.");
        }
        if (input.target() != null && !isDescendant(sheets, sheet.getId(), input.target())) {
            throw new InvalidPlanException("Sheet " + input.target() + " is not a descendant of this sheet.");
        }
        planOut.set(sheet.addPlan(person.getId(), input.amount(), start, input.every(), input.day(), input.end(),
                input.target()));
    }

    /** Whether {@code candidate} (not {@code sheetId} itself) has {@code sheetId} up its parent chain. */
    static boolean isDescendant(SheetRepository sheets, String sheetId, String candidate) {
        if (candidate.equals(sheetId)) {
            return false;
        }
        Set<String> seen = new HashSet<>();
        String id = sheets.findById(candidate).map(Sheet::getParent).orElse(null);
        while (id != null && seen.add(id)) {
            if (id.equals(sheetId)) {
                return true;
            }
            id = sheets.findById(id).map(Sheet::getParent).orElse(null);
        }
        return false;
    }
}
