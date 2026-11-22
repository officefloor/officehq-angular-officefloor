package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Every tag ever used on a claim of the sheet, sorted. */
public class ListTags {
    public void list(@PathVariable("sheetId") String sheetId, ClaimRepository repository,
            ObjectResponse<List<String>> response) {
        response.send(repository.tagsUsed(sheetId == null ? "" : sheetId.trim()));
    }
}
