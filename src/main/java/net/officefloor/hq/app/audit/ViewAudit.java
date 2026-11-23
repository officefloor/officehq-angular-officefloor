package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Read a sheet's audit lines from the audit file, newest first. With a name, only the lines carrying
 *  {@code name=<the name>} or {@code person=<the name>}, names compared trimmed and case ignored. A read:
 *  nothing is saved and nothing is audited. When the name is that of a person on the sheet who was
 *  transferred here, the lines about them from the sheet they came from follow, newest first, as that
 *  sheet's lines are held in the file. */
public class ViewAudit {

    /** A name or person field: its value runs up to the next {@code <key>=} field or the end of the line. */
    private static final Pattern NAME_FIELD = Pattern.compile(" (?:name|person)=(.*?)(?= [^ =]+=|$)");

    public void view(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit, PersonRepository people,
            ObjectResponse<AuditViewResponse> response) {
        String id = sheetId.trim();
        String key = name == null ? "" : Person.nameKey(name);
        List<String> lines = linesAbout(audit, id, key);
        if (!key.isEmpty()) {
            String origin = people.findBySheetIdAndNameKey(id, key).map(Person::getOrigin).orElse(null);
            if (origin != null && !origin.equals(id)) {
                lines.addAll(linesAbout(audit, origin, key));
            }
        }
        response.send(new AuditViewResponse(lines));
    }

    /** The sheet's lines (about the person with {@code key}, unless blank), newest first. */
    private static List<String> linesAbout(Audit audit, String sheetId, String key) {
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(sheetId)) {
            if (key.isEmpty() || about(line, key)) {
                lines.add(line);
            }
        }
        java.util.Collections.reverse(lines);
        return lines;
    }

    private static boolean about(String line, String key) {
        Matcher m = NAME_FIELD.matcher(line);
        while (m.find()) {
            if (Person.nameKey(m.group(1)).equals(key)) {
                return true;
            }
        }
        return false;
    }
}
