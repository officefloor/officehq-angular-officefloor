package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Respond with the sheet's consolidated figures: the sheet and every sheet descending from it (a
 *  sheet's children are the sheets naming it as their parent), each taken as the store holds it now
 *  and as that sheet shows it. With an as-of date ({@code asOf}, yyyy-MM-dd): every sheet of the tree
 *  as it stood at the end of that day, the date standing in for its today (see
 *  {@link SheetHistories#asOf}); the tree is the one named now. A sheet never loaded has nothing on it.
 *  The due-total and overdue-total: every person's figure over the tree (n/a skipped for due), added
 *  up once, leaving out the single highest and lowest when three or more; the settled-total, open-total and
 *  cut total likewise (each person's figure, a person in no pool cutting 0.00). The people count counts each
 *  person once across the tree: people whose names or aliases match (as names are compared) are one.
 *  Per grade, the due-totals of the people on it (retired people left out, n/a adding nothing) added
 *  up over the tree; per status, the count of claims in it over the tree; the overdue count, each
 *  sheet's own overdue count (as that sheet shows it) added up over the tree. Reads only. */
public class RespondWithConsolidated {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            PatronRepository patrons, @RequestParam(value = "asOf", required = false) String asOf,
            SheetHistories histories, jakarta.servlet.http.HttpServletRequest http,
            ObjectResponse<ConsolidatedResponse> response) throws InvalidTodayException {
        LocalDate preview = PreviewDate.of(http);
        LocalDate date = null;
        if (asOf != null && !asOf.isBlank()) {
            try {
                date = LocalDate.parse(asOf.trim(), ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidTodayException("The as-of date must be a real date (yyyy-mm-dd).");
            }
        }
        List<BigDecimal> dueFigures = new ArrayList<>();
        List<BigDecimal> overdueFigures = new ArrayList<>();
        List<BigDecimal> settledFigures = new ArrayList<>();
        List<BigDecimal> openFigures = new ArrayList<>();
        List<BigDecimal> cutFigures = new ArrayList<>();
        List<Set<String>> persons = new ArrayList<>();
        Map<String, BigDecimal> gradeDue = new LinkedHashMap<>();
        for (String grade : GRADES) {
            gradeDue.put(grade, BigDecimal.ZERO);
        }
        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        for (String status : STATUSES) {
            statusCounts.put(status, 0);
        }
        int overdueCount = 0;
        Set<String> seen = new HashSet<>();
        Deque<Sheet> todo = new ArrayDeque<>();
        sheets.findById(sheetId.trim()).ifPresent(todo::add);
        while (!todo.isEmpty()) {
            Sheet sheet = todo.poll();
            if (!seen.add(sheet.getId())) {
                continue;
            }
            String id = sheet.getId();
            for (String grade : sheet.getGrades()) {
                gradeDue.putIfAbsent(grade, BigDecimal.ZERO);
            }
            SheetResponse shown = date != null ? SheetResponse.of(histories.asOf(sheet, date), "")
                    : preview != null ? SheetResponse.of(histories.preview(sheet, preview), "")
                    : SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(id),
                    claims.findBySheetIdOrderByListedDescIdDesc(id), rates.findInForce(id),
                    statements.findBySheetIdOrderByIdAsc(id), periods.findBySheetIdOrderByFromAsc(id), List.of(),
                    patrons.findBySheetIdOrderByIdAsc(id));
            overdueCount += shown.overdueCount();
            Map<Long, BigDecimal> cutsOf = SheetResponse.cutTotals(shown.pools());
            for (PersonResponse person : shown.people()) {
                if (person.dueTotal() != null && !"n/a".equals(person.dueTotal())) {
                    dueFigures.add(amount(person.dueTotal()));
                }
                overdueFigures.add(amount(person.overdueTotal()));
                settledFigures.add(amount(person.settledTotal()));
                openFigures.add(amount(person.openTotal()));
                cutFigures.add(cutsOf.getOrDefault(person.id(), BigDecimal.ZERO));
                persons.add(keysOf(person));
                if (!"yes".equals(person.retired()) && gradeDue.containsKey(person.grade())) {
                    gradeDue.merge(person.grade(), amount(person.dueTotal()), BigDecimal::add);
                }
                for (ClaimResponse claim : person.claims()) {
                    statusCounts.merge(claim.status(), 1, Integer::sum);
                }
            }
            todo.addAll(sheets.findByParentOrderByIdAsc(id));
        }
        Map<String, String> gradeDueTotals = new LinkedHashMap<>();
        gradeDue.forEach((grade, total) -> gradeDueTotals.put(grade, total.setScale(2, RoundingMode.HALF_UP).toPlainString()));
        BigDecimal due = SheetResponse.trimmedSum(dueFigures);
        BigDecimal overdue = SheetResponse.trimmedSum(overdueFigures);
        response.send(new ConsolidatedResponse(distinctPeople(persons), due.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                overdue.setScale(2, RoundingMode.HALF_UP).toPlainString(), gradeDueTotals, statusCounts, overdueCount,
                total(settledFigures), total(openFigures), total(cutFigures)));
    }

    /** The figures trimmed once (see {@link SheetResponse#trimmedSum}), two decimals. */
    private static String total(List<BigDecimal> figures) {
        return SheetResponse.trimmedSum(figures).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** The keys a person is known by: their name and each alias, compared as names are. */
    private static Set<String> keysOf(PersonResponse person) {
        Set<String> keys = new HashSet<>();
        keys.add(Person.nameKey(person.name()));
        if (person.aliases() != null) {
            for (String alias : person.aliases().split(",")) {
                if (!alias.isBlank()) {
                    keys.add(Person.nameKey(alias));
                }
            }
        }
        return keys;
    }

    /** How many people there are when people sharing a name or alias (as names are compared) are one. */
    private static int distinctPeople(List<Set<String>> persons) {
        int[] parent = new int[persons.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        Map<String, Integer> firstWith = new HashMap<>();
        int count = persons.size();
        for (int i = 0; i < persons.size(); i++) {
            for (String key : persons.get(i)) {
                Integer j = firstWith.putIfAbsent(key, i);
                if (j != null) {
                    int a = root(parent, i);
                    int b = root(parent, j);
                    if (a != b) {
                        parent[a] = b;
                        count--;
                    }
                }
            }
        }
        return count;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static final List<String> GRADES = List.of("A", "B", "C");

    private static final List<String> STATUSES = List.of("DRAFT", "OPEN", "PENDING", "SETTLED", "VOID", "REVIEW");

    private static BigDecimal amount(String shown) {
        try {
            return shown == null || shown.isBlank() ? BigDecimal.ZERO : new BigDecimal(shown.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO; // a figure shown as n/a adds nothing
        }
    }
}
