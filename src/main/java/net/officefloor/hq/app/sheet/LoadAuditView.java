package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Reads the audit file for the lines of the sheet named by the path, newest first. With a name (?name=) only the lines
 * about that person are kept: those carrying {@code name=} or {@code person=} that name, compared as names are compared
 * (case and surrounding spaces ignored). The lines about them of the sheet's descendants follow, each sheet's newest
 * first, the sheets in id order. When that person was transferred here, the lines about them of the sheet they
 * came from follow those, newest first, as that sheet's lines are held. It reads the file; it writes nothing.
 */
public class LoadAuditView {

    /** A {@code name=} or {@code person=} field: its value runs to the next field ({@code " key="}) or the line's end. */
    private static final Pattern PERSON_FIELD = Pattern.compile("(?:^| )(?:name|person)=(.*?)(?= [A-Za-z][A-Za-z0-9_-]*=|$)");

    public void load(@PathVariable("sheetId") String sheetId, @RequestParam(value = "name", required = false) String name,
            Audit audit, SheetRepository repository, Out<AuditView> view) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        String key = name == null ? "" : fold(name);
        List<String> all = audit.lines();
        List<String> lines = sheetLines(all, id, key);
        if (!key.isEmpty()) {
            java.util.Set<String> shown = new java.util.HashSet<>();
            shown.add(id);
            List<String> descendants = new ArrayList<>(repository.descendants(id));
            java.util.Collections.sort(descendants);
            for (String d : descendants) {
                if (shown.add(d)) {
                    lines.addAll(sheetLines(all, d, key));
                }
            }
            for (String origin : repository.originsOf(id, key)) {
                if (shown.add(origin)) {
                    lines.addAll(sheetLines(all, origin, key));
                }
            }
        }
        view.set(new AuditView(lines));
    }

    /** The lines of a sheet, newest first, only those about the person when a key is given. */
    private static List<String> sheetLines(List<String> all, String id, String key) {
        String sheetField = " sheet=" + id + " by=";
        List<String> lines = new ArrayList<>();
        for (String line : all) {
            int space = line.indexOf(' ');
            if (space < 0 || !line.startsWith(sheetField, space)) {
                continue;
            }
            if (!key.isEmpty() && !about(line, key)) {
                continue;
            }
            lines.add(line);
        }
        java.util.Collections.reverse(lines);
        return lines;
    }

    private static boolean about(String line, String key) {
        Matcher m = PERSON_FIELD.matcher(line);
        while (m.find()) {
            if (fold(m.group(1)).equals(key)) {
                return true;
            }
        }
        return false;
    }

    private static String fold(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
