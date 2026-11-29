package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every tag ever used on the sheet, sorted. */
public class ListTags {
    public void list(@PathVariable("sheetId") String sheetId, ClaimRepository repository,
            ObjectResponse<List<String>> response) {
        response.send(repository.tags(sheetId == null ? "" : sheetId.trim()));
    }
}
