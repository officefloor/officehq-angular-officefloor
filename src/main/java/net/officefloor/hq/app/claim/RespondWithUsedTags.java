package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every tag ever given to a claim on the sheet, sorted (none for a sheet never used). */
public class RespondWithUsedTags {
    public void respond(@PathVariable("sheetId") String sheetId, ClaimRepository repository,
            ObjectResponse<List<String>> response) {
        response.send(repository.usedTags(sheetId.trim()));
    }
}
