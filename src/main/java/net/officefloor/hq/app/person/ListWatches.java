package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import net.officefloor.hq.app.asof.AsOfHistory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/watches: the ids of the people on the sheet the signed-in user watches. */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history, WatchStore watches,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<List<Long>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> watches.watchedBy(sheet, SignedInUser.name(user))));
    }
}
