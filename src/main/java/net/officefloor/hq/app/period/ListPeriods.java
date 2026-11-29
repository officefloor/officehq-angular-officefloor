package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the periods on the sheet, by from-date. */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, PeriodRepository repository,
            ObjectResponse<List<PeriodResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(repository.list(id).stream().map(PeriodResponse::from).toList());
    }
}
