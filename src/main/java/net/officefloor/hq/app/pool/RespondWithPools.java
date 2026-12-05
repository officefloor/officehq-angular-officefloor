package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's pools and their members, in the order added (none for a sheet never used). */
public class RespondWithPools {
    public void respond(@PathVariable("sheetId") String sheetId, PoolRepository repository,
            ObjectResponse<List<PoolResponse>> response) {
        response.send(repository.list(sheetId.trim()));
    }
}
