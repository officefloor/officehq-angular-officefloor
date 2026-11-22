package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The periods on the sheet, by from-date. */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, PeriodRepository repository,
            ObjectResponse<List<PeriodResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        Map<String, Map<Long, BigDecimal>> openings = repository.openings(id);
        Map<String, Map<String, Map<String, BigDecimal>>> cuts = repository.poolCuts(id);
        response.send(repository.list(id).stream()
                .map(p -> PeriodResponse.from(p, openings.getOrDefault(p.name(), Map.of()), cuts.getOrDefault(p.name(), Map.of())))
                .toList());
    }
}
