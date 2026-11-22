package net.officefloor.hq.app.rate;

import java.util.List;
import java.util.Map;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The rates set on the sheet, by grade. */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository repository,
            ObjectResponse<List<RateResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        Map<String, Integer> versions = repository.versions(id);
        response.send(repository.list(id).stream()
                .map(r -> RateResponse.from(r, versions.getOrDefault(
                        RateRepository.versionKey(r.grade(), r.from() == null ? "start" : r.from().toString()), 1)))
                .toList());
    }
}
