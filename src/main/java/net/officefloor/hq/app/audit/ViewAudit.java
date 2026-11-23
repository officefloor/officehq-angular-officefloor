package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Read a sheet's audit lines from the audit file, newest first. With a name, only the lines carrying
 *  {@code name=<the name>} or {@code person=<the name>}, names compared trimmed and case ignored. A read:
 *  nothing is saved and nothing is audited. */
public class ViewAudit {

    /** A name or person field: its value runs up to the next {@code <key>=} field or the end of the line. */
    private static final Pattern NAME_FIELD = Pattern.compile(" (?:name|person)=(.*?)(?= [^ =]+=|$)");

    public void view(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit,
            ObjectResponse<AuditViewResponse> response) {
        String key = name == null ? "" : Person.nameKey(name);
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(sheetId.trim())) {
            if (key.isEmpty() || about(line, key)) {
                lines.add(line);
            }
        }
        java.util.Collections.reverse(lines);
        response.send(new AuditViewResponse(lines));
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
