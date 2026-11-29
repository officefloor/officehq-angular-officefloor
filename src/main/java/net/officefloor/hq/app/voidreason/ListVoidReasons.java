package net.officefloor.hq.app.voidreason;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the void reasons on the sheet and their counts (as they stood on the as-of date, when given). */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            VoidReasonRepository repository, ObjectResponse<List<VoidReasonResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        response.send(date == null ? repository.list(id) : repository.listAsOf(id, date));
    }
}
