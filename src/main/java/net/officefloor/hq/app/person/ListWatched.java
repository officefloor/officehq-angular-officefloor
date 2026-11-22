package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The ids of the people on the sheet the user watches. */
public class ListWatched {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "user", required = false) String user,
            WatchRepository watches, ObjectResponse<List<String>> response) {
        String who = user == null ? "" : user.trim();
        response.send(who.isEmpty() ? List.of() : watches.watchedBy(sheetId == null ? "" : sheetId.trim(), who));
    }
}
