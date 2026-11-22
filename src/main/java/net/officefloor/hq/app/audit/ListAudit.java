package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The sheet's audit lines as the file holds them, newest first. With a name, only the lines about that person: those
 * carrying name=&lt;the name&gt; or person=&lt;the name&gt;, compared as names are (case and surrounding spaces
 * ignored). When that name is a person transferred here, the lines about them on the sheet they came from follow this
 * sheet's, newest first, as that sheet's file holds them: up to the record of their transfer here.
 */
public class ListAudit {

    /** A name= or person= field; its value runs to the next " key=" field or the end of the line. */
    private static final Pattern PERSON_FIELD = Pattern.compile(" (?:name|person)=(.*?)(?= [a-z][a-z0-9-]*=|$)");

    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit, PersonRepository people,
            ObjectResponse<List<String>> response) {
        String wanted = key(name);
        String here = sheetId == null ? "" : sheetId.trim();
        List<String> lines = about(audit.linesOf(here), wanted);
        if (!wanted.isEmpty()) {
            people.findByName(here, name).map(Person::origin).filter(o -> !o.isBlank()).ifPresent(origin ->
                    lines.addAll(beforeLeaving(about(audit.linesOf(origin), wanted), here)));
        }
        response.send(lines);
    }

    /** The lines about the wanted person (all when none is wanted), newest first. */
    private static List<String> about(List<String> fileOrder, String wanted) {
        List<String> lines = new ArrayList<>();
        for (String line : fileOrder) {
            if (wanted.isEmpty() || isAbout(line, wanted)) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        return lines;
    }

    /** The newest-first lines from the latest record of the transfer to {@code to} on (all when there is none). */
    private static List<String> beforeLeaving(List<String> newestFirst, String to) {
        for (int i = 0; i < newestFirst.size(); i++) {
            String line = newestFirst.get(i);
            if (line.startsWith("PERSON_TRANSFERRED ") && (line.endsWith(" to=" + to) || line.contains(" to=" + to + " "))) {
                return new ArrayList<>(newestFirst.subList(i, newestFirst.size()));
            }
        }
        return newestFirst;
    }

    private static boolean isAbout(String line, String wanted) {
        Matcher m = PERSON_FIELD.matcher(line);
        while (m.find()) {
            if (key(m.group(1)).equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    private static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}
