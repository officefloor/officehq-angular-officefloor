package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The rates in force on the sheet, by grade: its own, its parent sheets' filling the dates it has none for. */
public class ListEffectiveRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        response.send(repository.effective(sheetId == null ? "" : sheetId.trim()).stream()
                .map(RateResponse::from).toList());
    }
}
