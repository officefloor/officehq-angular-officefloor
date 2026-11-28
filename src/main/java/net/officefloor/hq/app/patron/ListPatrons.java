package net.officefloor.hq.app.patron;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's patron links, in the order they were added. */
public class ListPatrons {
    public void list(@PathVariable("sheetId") String sheetId, PatronRepository patrons,
            ObjectResponse<List<PatronResponse>> response) throws InvalidSheetException {
        response.send(patrons.list(SheetIds.id(sheetId)));
    }
}
