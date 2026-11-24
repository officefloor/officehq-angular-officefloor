package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.person.SheetTree;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Respond with every person of the sheet's tree whose name or an alias contains the text (case
 *  ignored): this sheet's people first in list order, then the other sheets' by sheet id, each line
 *  "sheet-id name (grade) due-total" (the grade in force on that sheet's today) with the due-total as that sheet shows it. Reads only. */
public class RespondWithTreeSearch {

    public void respond(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "text", required = false) String text, SheetTree tree, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements,
            PeriodRepository periods, PatronRepository patrons, ObjectResponse<TreeSearchResponse> response) {
        String id = sheetId.trim();
        String needle = text == null ? "" : text.toLowerCase(Locale.ROOT);
        List<String> order = new ArrayList<>();
        order.add(id);
        order.addAll(new TreeSet<>(tree.othersOf(id)));
        List<String> lines = new ArrayList<>();
        for (String sid : order) {
            Sheet sheet = sheets.findById(sid).orElse(null);
            if (sheet == null) {
                continue;
            }
            List<Person> persons = people.findBySheetIdOrderByPositionAscIdAsc(sid);
            Map<Long, Person> byId = new HashMap<>();
            for (Person p : persons) {
                byId.put(p.getId(), p);
            }
            SheetResponse shown = SheetResponse.from(sheet, persons, claims.findBySheetIdOrderByListedDescIdDesc(sid),
                    rates.findInForce(sid), statements.findBySheetIdOrderByIdAsc(sid),
                    periods.findBySheetIdOrderByFromAsc(sid), List.of(), patrons.findBySheetIdOrderByIdAsc(sid));
            for (PersonResponse p : shown.people()) {
                Person person = byId.get(p.id());
                if (matches(p.name(), needle) || (person != null
                        && person.getAliases().stream().anyMatch(a -> matches(a.getAlias(), needle)))) {
                    lines.add(sid + " " + p.shownName() + " " + p.dueTotal());
                }
            }
        }
        response.send(new TreeSearchResponse(lines));
    }

    private static boolean matches(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }
}
