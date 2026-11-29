package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the crews on the sheet, in the order added, with their leads and members. */
public class ListCrews {
    public void list(@PathVariable("sheetId") String sheetId, CrewRepository repository,
            ObjectResponse<List<CrewResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
