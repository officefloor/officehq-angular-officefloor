package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** The sheet's plans as they now stand, after one was added. */
public class RespondWithPlansCreated {
    public void respond(@Val PlanChange change, PlanRepository plans, SheetRepository sheets, ObjectResponse<ResponseEntity<List<PlanResponse>>> response) {
        LocalDate today = sheets.find(change.sheetId()).map(Sheet::today).orElse(null);
        response.send(new ResponseEntity<>(plans.list(change.sheetId()).stream().map(p -> PlanResponse.from(p, today)).toList(),
                HttpStatus.CREATED));
    }
}
