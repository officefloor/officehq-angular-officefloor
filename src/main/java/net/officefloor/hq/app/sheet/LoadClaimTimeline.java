package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A claim's timeline: the sheet's audit lines about the claim, newest first, exactly as the audit file holds them. A
 * claim with a number has the lines carrying {@code number=<its number>}; a claim with no number has the lines that
 * carry no number and name its person, amount and date together. It reads the file; it writes nothing.
 */
public class LoadClaimTimeline {

    /** A field of a line: its key and its value, which runs to the next field ({@code " key="}) or the line's end. */
    private static final Pattern FIELD = Pattern.compile("(?:^| )([A-Za-z][A-Za-z0-9_-]*)=(.*?)(?= [A-Za-z][A-Za-z0-9_-]*=|$)");

    public void load(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId, Audit audit,
            SheetRepository repository, Out<AuditView> view) throws InvalidSheetIdException, ClaimNotFoundException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        if (cid < 0 || repository.claimStatus(id, cid) == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        StoredClaim claim = repository.claim(id, cid);
        String amount = claim.amount().setScale(2).toPlainString();
        String date = claim.date().toString();
        String sheetField = " sheet=" + id + " by=";
        List<String> lines = new ArrayList<>();
        for (String line : audit.lines()) {
            int space = line.indexOf(' ');
            if (space < 0 || !line.startsWith(sheetField, space)) {
                continue;
            }
            List<String[]> fields = fields(line.substring(space + 1));
            String number = value(fields, "number");
            boolean about;
            if (claim.number() != null) {
                about = claim.number().equals(number);
            } else {
                about = number == null && claim.person().equals(value(fields, "person"))
                        && amount.equals(value(fields, "amount")) && date.equals(value(fields, "date"));
            }
            if (about) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        view.set(new AuditView(lines));
    }

    private static List<String[]> fields(String rest) {
        List<String[]> fields = new ArrayList<>();
        Matcher m = FIELD.matcher(rest);
        while (m.find()) {
            fields.add(new String[] { m.group(1), m.group(2) });
        }
        return fields;
    }

    private static String value(List<String[]> fields, String key) {
        for (String[] f : fields) {
            if (f[0].equals(key)) {
                return f[1];
            }
        }
        return null;
    }
}
