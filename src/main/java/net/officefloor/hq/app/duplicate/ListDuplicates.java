package net.officefloor.hq.app.duplicate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/duplicates: for each person, date and amount with two or more claims (VOID and
 * DELETED claims left out), one line {@code <name> <date> <amount> x<count>}; people in list order, then by
 * date, then by amount.
 */
public class ListDuplicates {
    private record Key(String date, BigDecimal amount) implements Comparable<Key> {
        @Override
        public int compareTo(Key o) {
            int c = date.compareTo(o.date);
            return c != 0 ? c : amount.compareTo(o.amount);
        }
    }

    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            PersonStore people, ClaimStore claims, ObjectResponse<List<String>> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> {
            Map<Long, TreeMap<Key, Integer>> counts = new java.util.HashMap<>();
            for (Claim c : claims.list(sheet)) {
                if (ClaimStatus.VOID.equals(c.status()) || ClaimStatus.DELETED.equals(c.status())) continue;
                counts.computeIfAbsent(c.personId(), k -> new TreeMap<>())
                        .merge(new Key(c.date(), new BigDecimal(c.amount())), 1, Integer::sum);
            }
            List<String> lines = new ArrayList<>();
            for (Person p : people.list(sheet)) {
                TreeMap<Key, Integer> of = counts.get(p.id());
                if (of == null) continue;
                of.forEach((k, n) -> {
                    if (n >= 2) {
                        lines.add(p.name() + " " + k.date() + " " + k.amount().setScale(2).toPlainString() + " x" + n);
                    }
                });
            }
            return lines;
        }));
    }
}
