package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the sheet's audit lines as the file holds them, newest first, optionally only those about a name.
 * Filtered by the name of a person transferred onto the sheet, this sheet's lines about them are followed by the
 * lines about them from the sheet they came from, newest first, as that sheet's lines are held in the file.
 * Filtered by a name, this sheet's own lines are followed by the matching lines of each of its descendants (sheets by
 * id, each sheet's lines newest first), before the lines from the sheet the person came from.
 */
public class RespondWithAuditLines {
    public void respond(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit, PersonRepository people,
            SheetRepository sheets,
            ObjectResponse<List<String>> response) {
        List<String> lines = audit.lines(sheetId, name);
        String sheet = sheetId == null ? "" : sheetId.trim();
        if (name == null || name.trim().isEmpty()) {
            response.send(lines);
            return;
        }
        List<String> out = new ArrayList<>(lines);
        List<String> descendants = new ArrayList<>(sheets.descendants(sheet));
        descendants.remove(sheet);
        java.util.Collections.sort(descendants);
        for (String descendant : descendants) {
            out.addAll(audit.lines(descendant, name));
        }
        Person person = people.findByName(sheet, name.trim());
        if (person == null || person.originSheetId() == null || !person.name().trim().equalsIgnoreCase(name.trim())) {
            response.send(out);
            return;
        }
        out.addAll(audit.lines(person.originSheetId(), person.name()));
        response.send(out);
    }
}
