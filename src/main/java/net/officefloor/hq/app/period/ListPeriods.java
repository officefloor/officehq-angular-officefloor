package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The periods on the sheet, by from-date. */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, PeriodRepository repository,
            ObjectResponse<List<PeriodResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()).stream()
                .map(PeriodResponse::from).toList());
    }
}
