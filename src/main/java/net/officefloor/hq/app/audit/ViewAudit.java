package net.officefloor.hq.app.audit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Read a sheet's audit lines from the audit file, newest first. With a name, only the lines carrying
 *  {@code name=<the name>} or {@code person=<the name>}, names compared trimmed and case ignored. A read:
 *  nothing is saved and nothing is audited. When the name is that of a person on the sheet who was
 *  transferred here, the lines about them from the sheet they came from follow, newest first, as that
 *  sheet's lines are held in the file. Between the two come the lines about them on every sheet descending
 *  from this one (each sheet's newest first, sheets by id). */
public class ViewAudit {

    /** A name or person field: its value runs up to the next {@code <key>=} field or the end of the line. */
    private static final Pattern NAME_FIELD = Pattern.compile(" (?:name|person)=(.*?)(?= [^ =]+=|$)");

    public void view(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit, PersonRepository people,
            SheetRepository sheets,
            ObjectResponse<AuditViewResponse> response) {
        String id = sheetId.trim();
        String key = name == null ? "" : Person.nameKey(name);
        List<String> lines = linesAbout(audit, id, key);
        if (!key.isEmpty()) {
            Set<String> done = new HashSet<>();
            done.add(id);
            for (String child : descendants(sheets, id)) {
                if (done.add(child)) {
                    lines.addAll(linesAbout(audit, child, key));
                }
            }
            String origin = people.findBySheetIdAndNameKey(id, key).map(Person::getOrigin).orElse(null);
            if (origin != null && done.add(origin)) {
                lines.addAll(linesAbout(audit, origin, key));
            }
        }
        response.send(new AuditViewResponse(lines));
    }

    /** Every sheet descending from {@code id} (not itself), sorted by id. */
    private static List<String> descendants(SheetRepository sheets, String id) {
        TreeSet<String> found = new TreeSet<>();
        Deque<String> todo = new ArrayDeque<>();
        todo.add(id);
        while (!todo.isEmpty()) {
            for (Sheet child : sheets.findByParentOrderByIdAsc(todo.poll())) {
                if (!child.getId().equals(id) && found.add(child.getId())) {
                    todo.add(child.getId());
                }
            }
        }
        return new ArrayList<>(found);
    }

    /** The sheet's lines (about the person with {@code key}, unless blank), newest first. */
    private static List<String> linesAbout(Audit audit, String sheetId, String key) {
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(sheetId)) {
            if (key.isEmpty() || about(line, key)) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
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
