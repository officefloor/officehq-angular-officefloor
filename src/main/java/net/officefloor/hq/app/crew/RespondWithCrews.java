package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's crews, their leads and members, in the order added (none for a sheet never used). */
public class RespondWithCrews {
    public void respond(@PathVariable("sheetId") String sheetId, CrewRepository repository,
            ObjectResponse<List<CrewResponse>> response) {
        response.send(repository.list(sheetId.trim()));
    }
}
