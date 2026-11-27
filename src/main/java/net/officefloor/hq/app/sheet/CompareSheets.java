package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Compare the sheet with another: one line per grade of this sheet, {@code <grade> <this due-total> <other due-total>},
 * each the summary's due-total for the grade (the due-totals of the people on it today, retired people left out);
 * 0.00 for a grade the other sheet has no one on. An other sheet that does not exist (or an invalid id) gives no
 * lines. Read as the sheets stand now; nothing is saved and nothing is audited.
 */
public class CompareSheets {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    public void compare(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "other", required = false) String other, SheetStore store,
            ObjectResponse<SearchResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        List<String> lines = new ArrayList<>();
        String otherId;
        try {
            otherId = SheetIds.check(other == null ? "" : other.trim());
        } catch (InvalidSheetException e) {
            otherId = null;
        }
        if (otherId != null && store.exists(otherId)) {
            Map<String, BigDecimal> mine = dues(id, store);
            Map<String, BigDecimal> theirs = dues(otherId, store);
            for (String g : grades(id, otherId, store)) {
                lines.add(g + " " + mine.getOrDefault(g, ZERO).toPlainString() + " " + theirs.getOrDefault(g, ZERO).toPlainString());
            }
        }
        response.send(new SearchResponse(lines));
    }

    /** The grades of either sheet: the first's, then any only the second has. */
    private static List<String> grades(String id, String other, SheetStore store) {
        java.util.LinkedHashSet<String> grades = new java.util.LinkedHashSet<>(store.gradeList(id));
        if (other != null) {
            grades.addAll(store.gradeList(other));
        }
        return new ArrayList<>(grades);
    }

    private static Map<String, BigDecimal> dues(String id, SheetStore store) {
        Map<String, BigDecimal> dues = new LinkedHashMap<>();
        for (String g : grades(id, null, store)) {
            dues.put(g, BigDecimal.ZERO.setScale(2));
        }
        if (!store.exists(id)) {
            return dues;
        }
        for (PersonResponse p : store.people(id, store.rates(id), store.today(id))) {
            if (!p.retired() && p.dueTotal() != null && p.grade() != null && dues.containsKey(p.grade())) {
                dues.merge(p.grade(), new BigDecimal(p.dueTotal()), BigDecimal::add);
            }
        }
        dues.replaceAll((g, v) -> v.setScale(2));
        return dues;
    }
}
