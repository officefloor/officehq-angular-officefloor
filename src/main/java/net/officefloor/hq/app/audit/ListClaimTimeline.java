package net.officefloor.hq.app.audit;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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

/**
 * A claim's timeline: the sheet's audit lines about the claim, newest first, exactly as the file holds them. A claim
 * with a number: the lines carrying number=&lt;its number&gt;. A claim with no number: the lines (carrying no number)
 * naming its person, amount and date together. It reads the file; it is not a second record.
 */
public class ListClaimTimeline {

    /** A key=value field; its value runs to the next " key=" field or the end of the line. */
    private static final Pattern FIELD = Pattern.compile(" ([a-z][a-z0-9-]*)=(.*?)(?= [a-z][a-z0-9-]*=|$)");

    public void list(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            Audit audit, ClaimRepository claims, PersonRepository people, ObjectResponse<List<String>> response)
            throws ClaimNotFoundException {
        String here = sheetId == null ? "" : sheetId.trim();
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        Claim claim = claims.find(here, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        String number = claim.number();
        String person = people.find(here, claim.personId()).map(Person::name).orElse("");
        String amount = claim.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        String date = String.valueOf(claim.date());

        List<String> lines = new ArrayList<>();
        for (String line : audit.linesOf(here)) {
            Map<String, String> fields = fields(line);
            boolean about = number != null && !number.isBlank()
                    ? number.equals(fields.get("number"))
                    : !fields.containsKey("number")
                            && key(person).equals(key(fields.get("person")))
                            && amount.equals(fields.get("amount"))
                            && date.equals(fields.get("date"));
            if (about) {
                lines.add(line);
            }
        }
        Collections.reverse(lines);
        response.send(lines);
    }

    private static Map<String, String> fields(String line) {
        Map<String, String> fields = new HashMap<>();
        Matcher m = FIELD.matcher(line);
        while (m.find()) {
            fields.putIfAbsent(m.group(1), m.group(2));
        }
        return fields;
    }

    private static String key(String name) {
        return name == null ? "\u0000" : name.trim().toLowerCase(Locale.ROOT);
    }
}
