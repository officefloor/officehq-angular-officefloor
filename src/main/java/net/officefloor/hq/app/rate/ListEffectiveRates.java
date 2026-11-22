package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The rates in force on the sheet, by grade: its own, its parent sheets' filling the dates it has none for. Each is
 * bounded by the ids of the claims it prices: the rates in force now (no upper bound) price the claims added since the
 * last forward-only rate was saved; the claims added before keep their own rates, which follow with an upper bound.
 */
public class ListEffectiveRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        RateRepository.RateBook book = repository.book(sheetId == null ? "" : sheetId.trim());
        List<RateResponse> out = new ArrayList<>();
        int last = book.classes() - 1;
        for (Rate r : book.ratesOfClass(last)) {
            out.add(RateResponse.forClaims(r, null, book.classAfter(last), null));
        }
        for (int k = 0; k < last; k++) {
            for (Rate r : book.ratesOfClass(k)) {
                out.add(RateResponse.forClaims(r, null, book.classAfter(k), book.classThrough(k)));
            }
        }
        response.send(out);
    }
}
