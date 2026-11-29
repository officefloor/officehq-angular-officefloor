package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every pool on the sheet as stored now (after a change, so the screen shows it at once). */
public class RespondWithPools {
    public void respond(@PathVariable("sheetId") String sheetId, PoolRepository repository,
            ObjectResponse<List<PoolResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
