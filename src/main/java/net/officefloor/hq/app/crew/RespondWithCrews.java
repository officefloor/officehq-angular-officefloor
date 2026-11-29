package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every crew on the sheet as stored now (after a change, so the screen shows it at once). */
public class RespondWithCrews {
    public void respond(@PathVariable("sheetId") String sheetId, CrewRepository repository,
            ObjectResponse<List<CrewResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
