package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.person.SheetTree;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Respond with every person of the sheet's tree: this sheet's people first in list order, then the
 *  other sheets' by sheet id, each row sheet id, name, grade (in force on that sheet's today) and
 *  due-total as that sheet shows it. Reads only. */
public class RespondWithTreeExport {

    public void respond(@PathVariable("sheetId") String sheetId, SheetTree tree, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements,
            PeriodRepository periods, PatronRepository patrons, ObjectResponse<TreeExportResponse> response) {
        String id = sheetId.trim();
        List<String> order = new ArrayList<>();
        order.add(id);
        order.addAll(new TreeSet<>(tree.othersOf(id)));
        List<List<String>> rows = new ArrayList<>();
        for (String sid : order) {
            Sheet sheet = sheets.findById(sid).orElse(null);
            if (sheet == null) {
                continue;
            }
            SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sid),
                    claims.findBySheetIdOrderByListedDescIdDesc(sid), rates.findInForce(sid),
                    statements.findBySheetIdOrderByIdAsc(sid), periods.findBySheetIdOrderByFromAsc(sid), List.of(),
                    patrons.findBySheetIdOrderByIdAsc(sid));
            for (PersonResponse p : shown.people()) {
                rows.add(List.of(sid, p.name(), p.grade(), p.dueTotal() == null ? "" : p.dueTotal()));
            }
        }
        response.send(new TreeExportResponse(rows));
    }
}
