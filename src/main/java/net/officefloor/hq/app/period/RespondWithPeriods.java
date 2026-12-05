package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's periods, by from-date; at the screen's as-of date, as they stood at the end of it. */
public class RespondWithPeriods {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            PeriodRepository repository, SheetHistory history, ObjectResponse<List<PeriodResponse>> response) {
        String sheet = sheetId.trim();
        LocalDate asOf = AsOfView.of(request);
        List<Period> periods = asOf != null ? history.asOfOrEmpty(sheet, asOf).periods() : repository.list(sheet);
        response.send(periods.stream().map(PeriodResponse::from).toList());
    }
}
