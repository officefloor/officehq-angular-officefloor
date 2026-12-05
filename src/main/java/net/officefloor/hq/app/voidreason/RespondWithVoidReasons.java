package net.officefloor.hq.app.voidreason;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's void reasons, in the order added (none for a sheet never used). */
public class RespondWithVoidReasons {
    public void respond(@PathVariable("sheetId") String sheetId, VoidReasonRepository repository,
            ObjectResponse<List<VoidReasonResponse>> response) {
        response.send(repository.list(sheetId.trim()).stream().map(VoidReasonResponse::new).toList());
    }
}
