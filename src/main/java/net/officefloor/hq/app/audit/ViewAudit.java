package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The sheet's audit lines as the file holds them, newest first. With a name, only the lines about
 * that person: those carrying name=&lt;name&gt; or person=&lt;name&gt; (case and surrounding spaces ignored),
 * then, for a person transferred here, the lines about them from the sheet they came from, newest first.
 */
public class ViewAudit {

    /** A name/person field: its value runs up to the next " key=" field or the end of the line. */
    private static final Pattern FIELD = Pattern.compile("(?:^| )(?:name|person)=(.*?)(?= [A-Za-z][\\w-]*=|$)");

    public void view(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit,
            PersonRepository people, ObjectResponse<AuditViewResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String wanted = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesFor(id)) {
            if (wanted.isEmpty() || about(line, wanted)) lines.add(line);
        }
        java.util.Collections.reverse(lines);
        if (!wanted.isEmpty()) {
            // A person transferred here: then the lines about them from the sheet they came from, newest first.
            for (PersonRepository.Origin origin : people.originsOf(id, wanted)) {
                String was = origin.name().trim().toLowerCase(Locale.ROOT);
                List<String> before = new ArrayList<>();
                for (String line : audit.linesFor(origin.sheet())) {
                    if (about(line, was)) before.add(line);
                }
                java.util.Collections.reverse(before);
                lines.addAll(before);
            }
        }
        response.send(new AuditViewResponse(lines));
    }

    private static boolean about(String line, String wanted) {
        Matcher m = FIELD.matcher(line);
        while (m.find()) {
            if (m.group(1).trim().toLowerCase(Locale.ROOT).equals(wanted)) return true;
        }
        return false;
    }
}
