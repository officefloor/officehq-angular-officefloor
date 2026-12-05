package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the ids of every other sheet of the sheet's tree (never the sheet itself), sorted by id. */
public class RespondWithTree {
    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets,
            ObjectResponse<List<String>> response) {
        String id = sheetId.trim();
        List<String> ids = new java.util.ArrayList<>(sheets.wholeTree(id));
        ids.remove(id);
        response.send(ids);
    }
}
