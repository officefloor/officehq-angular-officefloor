package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/crews: the sheet's crews, in the order added, with lead and members. */
public class ListCrews {
    public void list(@PathVariable("sheetId") String sheetId, CrewStore store,
            ObjectResponse<List<Crew>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
