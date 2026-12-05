package net.officefloor.hq.app.opening;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every person's opening for every period on the sheet (none for a sheet never used). */
public class RespondWithOpenings {
    public void respond(@PathVariable("sheetId") String sheetId, OpeningRepository repository,
            ObjectResponse<List<OpeningResponse>> response) {
        response.send(repository.list(sheetId.trim()).stream().map(OpeningResponse::from).toList());
    }
}
