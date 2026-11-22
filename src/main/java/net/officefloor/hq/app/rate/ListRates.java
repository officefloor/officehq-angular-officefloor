package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The rates set on the sheet, by grade. */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()).stream()
                .map(RateResponse::from).toList());
    }
}
