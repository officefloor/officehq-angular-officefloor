package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimNotFoundException;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Read a claim's timeline: the sheet's audit lines about it, newest first, exactly as the file holds
 *  them. A claim with a number: the lines carrying {@code number=<its number>}. A claim without one: the
 *  lines carrying no number that name its person, amount and date together. Nothing is saved or audited. */
public class ViewClaimTimeline {

    /** A field: its value runs up to the next {@code <key>=} field or the end of the line. */
    private static final Pattern FIELD = Pattern.compile(" ([^ =]+)=(.*?)(?= [^ =]+=|$)");

    public void view(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimRepository claims, PersonRepository people, Audit audit,
            ObjectResponse<AuditViewResponse> response) throws ClaimNotFoundException {
        String sheet = sheetId.trim();
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException("No such claim on this sheet.");
        }
        Claim claim = claims.findByIdAndSheetId(id, sheet)
                .orElseThrow(() -> new ClaimNotFoundException("No such claim on this sheet."));
        String number = claim.getNumber();
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet).map(Person::getName).orElse("");
        String amount = claim.getAmount().setScale(2).toPlainString();
        String date = String.valueOf(claim.getDate());
        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(sheet)) {
            Map<String, String> fields = fields(line);
            boolean about = number != null && !number.isEmpty()
                    ? number.equals(fields.get("number"))
                    : !fields.containsKey("number") && person.equals(fields.get("person"))
                            && amount.equals(fields.get("amount")) && date.equals(fields.get("date"));
            if (about) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        response.send(new AuditViewResponse(lines));
    }

    /** The line's fields, each key with its first value. */
    private static Map<String, String> fields(String line) {
        Map<String, String> fields = new HashMap<>();
        Matcher m = FIELD.matcher(line);
        while (m.find()) {
            fields.putIfAbsent(m.group(1), m.group(2));
        }
        return fields;
    }
}
