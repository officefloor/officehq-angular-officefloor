package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's crews with their leads and members, in the order added. */
public class ListCrews {
    public void list(@PathVariable("sheetId") String sheetId, CrewRepository crews, ObjectResponse<List<Crew>> response) {
        response.send(crews.list(sheetId == null ? "" : sheetId.trim()));
    }
}
