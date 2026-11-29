package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the rates set on the sheet, by grade. */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(repository.list(id).stream().map(RateResponse::from).toList());
    }
}
