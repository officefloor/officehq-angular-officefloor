package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/watches?user=<name>: the ids of the people the user watches. */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "user", required = false) String user, WatchStore store,
            ObjectResponse<List<Long>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String by = user == null ? "" : user.trim();
        response.send(by.isEmpty() ? List.of() : store.watchedBy(sheet, by));
    }
}
