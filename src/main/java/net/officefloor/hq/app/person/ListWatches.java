package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The ids of the people the signed-in user watches on the sheet. */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "by", required = false) String by,
            WatchRepository watches, ObjectResponse<List<Long>> response) throws InvalidSheetException {
        response.send(watches.watchedBy(SheetIds.id(sheetId), SheetIds.user(by)));
    }
}
