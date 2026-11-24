package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;

/** Find a plan on the sheet by its id. */
final class FindPlan {

    private FindPlan() {
    }

    static Plan find(Sheet sheet, String planId) throws InvalidPlanException {
        int seq;
        try {
            seq = Integer.parseInt(planId == null ? "" : planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("There is no such plan on this sheet.");
        }
        return sheet.getPlans().stream().filter(p -> p.getSeq() == seq).findFirst()
                .orElseThrow(() -> new InvalidPlanException("There is no such plan on this sheet."));
    }
}
