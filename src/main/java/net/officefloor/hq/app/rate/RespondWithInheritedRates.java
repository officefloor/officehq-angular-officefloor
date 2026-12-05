package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the rates of the sheet's parent sheets: one list per level, the parent first, up to three levels
 * up (none when the sheet has no parent); at the screen's as-of date, each parent's rates as they stood at the end
 * of it.
 */
public class RespondWithInheritedRates {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            RateRepository repository, SheetHistory history, ObjectResponse<List<List<RateResponse>>> response) {
        LocalDate asOf = AsOfView.of(request);
        List<List<Rate>> levels = asOf == null ? repository.inherited(sheetId.trim())
                : repository.inherited(sheetId.trim(), parent -> history.asOfOrEmpty(parent, asOf).rates());
        response.send(levels.stream().map(level -> level.stream().map(RateResponse::from).toList()).toList());
    }
}
