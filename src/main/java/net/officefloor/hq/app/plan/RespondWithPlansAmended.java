package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's plans as they now stand, after one's amount was changed. */
public class RespondWithPlansAmended {
    public void respond(@Val PlanAmountChange change, PlanRepository plans, SheetRepository sheets,
            ObjectResponse<List<PlanResponse>> response) {
        LocalDate today = sheets.find(change.sheetId()).map(Sheet::today).orElse(null);
        response.send(plans.list(change.sheetId()).stream().map(p -> PlanResponse.from(p, today)).toList());
    }
}
