package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the sheet's audit lines read from the audit file, newest first, filtered by person name when
 * given. When the person so named was transferred here, the lines about them from the sheet they came from
 * follow, newest first, each as that sheet's file holds it.
 */
public class ListAuditLines {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "name", required = false) String name,
            Audit audit, PersonRepository people, ObjectResponse<List<String>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<String> lines = new ArrayList<>(audit.linesFor(id, name));
        if (name != null && !name.isBlank()) {
            String origin = people.originOf(id, name);
            if (origin != null && !origin.equals(id)) lines.addAll(audit.linesFor(origin, name));
        }
        response.send(lines);
    }
}
