package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.hq.app.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the comparison of two snapshot dates: one line per person, in list order. */
public class CompareSnapshots {
    public void compare(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to, Rollup rollup,
            ObjectResponse<List<String>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(rollup.compareSnapshots(id, AsOfDate.parse(from), AsOfDate.parse(to)));
    }
}
