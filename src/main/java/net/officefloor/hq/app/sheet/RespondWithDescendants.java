package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the ids of the sheet's descendants: its children (the sheets naming it as parent), theirs and so on. */
public class RespondWithDescendants {
    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets,
            ObjectResponse<List<String>> response) {
        response.send(sheets.descendants(sheetId.trim()));
    }
}
