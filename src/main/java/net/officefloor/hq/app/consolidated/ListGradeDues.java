package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** A sheet's due-totals per grade, to compare another sheet with it (see {@link GradeDuesResponse}). */
public class ListGradeDues {
    public void list(@PathVariable("sheetId") String sheetId, ChangeHistory history, PersonRepository people,
            ClaimRepository claims, SheetRepository sheets, Rollup rollup, Audit audit,
            ObjectResponse<GradeDuesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        if (sheets.today(id) == null) {
            response.send(new GradeDuesResponse(false, Map.of()));
            return;
        }
        ListConsolidated.Figures f = ListConsolidated.figures(id, null, history, people, claims, sheets, rollup, audit);
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, BigDecimal> e : f.gradeDues().entrySet())
            out.put(e.getKey(), e.getValue().setScale(2).toPlainString());
        response.send(new GradeDuesResponse(true, out));
    }
}
