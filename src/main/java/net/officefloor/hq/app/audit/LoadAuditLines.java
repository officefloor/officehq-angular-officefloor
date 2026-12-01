package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads the sheet's lines from the audit file (it is not a second record), optionally about one person;
 * for a person transferred in, followed by the lines about them on the sheet they came from. */
public class LoadAuditLines {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit, PersonRepository people,
            Out<AuditLinesResponse> out) {
        String id = sheetId.trim();
        List<String> lines = new ArrayList<>(audit.linesFor(id, name));
        // a person transferred in: after this sheet's lines about them, the lines about them on the sheet they came from
        people.originOf(id, name).ifPresent(origin -> lines.addAll(audit.linesFor(origin, name)));
        out.set(new AuditLinesResponse(lines));
    }
}
