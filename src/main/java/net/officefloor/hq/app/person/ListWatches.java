package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The ids of the people the signed-in user watches on the sheet (as at the end of the as-of date, when given). */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "by", required = false) String by,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            WatchRepository watches, ObjectResponse<List<Long>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String user = SheetIds.user(by);
        response.send(AsOf.read(history, id, asof, () -> watches.watchedBy(id, user),
                jdbc -> new WatchRepository(jdbc).watchedBy(id, user)));
    }
}
