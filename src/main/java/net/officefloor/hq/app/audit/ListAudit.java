package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The sheet's audit lines as the file holds them, newest first. With a name, only the lines about that person: those
 * carrying name=&lt;the name&gt; or person=&lt;the name&gt;, compared as names are (case and surrounding spaces
 * ignored).
 */
public class ListAudit {

    /** A name= or person= field; its value runs to the next " key=" field or the end of the line. */
    private static final Pattern PERSON_FIELD = Pattern.compile(" (?:name|person)=(.*?)(?= [a-z][a-z0-9-]*=|$)");

    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit,
            ObjectResponse<List<String>> response) {
        String wanted = key(name);
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(sheetId == null ? "" : sheetId.trim())) {
            if (wanted.isEmpty() || isAbout(line, wanted)) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        response.send(lines);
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
