package net.officefloor.hq.app.claim;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.TreeSet;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/** The number a claim takes when it is settled or approved. While the sheet's period numbering is on (a from-date
 *  on or before the sheet's today) it is {@code <period name>-<n>}, counting from 1 in the period the
 *  claim's date falls in, or {@code X-<n>} in a sequence of its own for a claim in no period; else
 *  {@code <FY>-<n>}, the next sheet-wide number of the sheet's tree (its root and every sheet below it) within
 *  the fiscal year (by the sheet's fiscal start month) of the date: one after the last number given in
 *  that fiscal year on any sheet of the tree, counting from 1 in each fiscal year. Each sequence is taken
 *  under the sheet row's lock, so concurrent settlements take their numbers one after the other. */
@Service
public class ClaimNumbering {

    @PersistenceContext
    private EntityManager em;

    private final SheetRepository sheets;

    private final PeriodRepository periods;

    public ClaimNumbering(SheetRepository sheets, PeriodRepository periods) {
        this.sheets = sheets;
        this.periods = periods;
    }

    /** Take the next number for a claim dated {@code date} on {@code sheet} (within the caller's transaction). */
    public String next(Sheet sheet, LocalDate date) {
        if (!sheet.periodNumberingOn()) {
            String fy = sheet.fiscalYearOf(date);
            return fy + "-" + nextInTree(sheet.getId(), fy);
        }
        periods.lockSheet(sheet.getId());
        Period period = periods.findBySheetIdOrderByFromAsc(sheet.getId()).stream()
                .filter(p -> p.contains(date)).findFirst().orElse(null);
        String key = period == null ? "none" : "p" + period.getId();
        String prefix = period == null ? "X" : period.getName();
        List<?> found = em.createNativeQuery(
                "SELECT last_number FROM period_claim_number WHERE sheet_id = ?1 AND seq_key = ?2")
                .setParameter(1, sheet.getId()).setParameter(2, key).getResultList();
        long n;
        if (found.isEmpty()) {
            n = 1;
            em.createNativeQuery(
                    "INSERT INTO period_claim_number (sheet_id, seq_key, last_number) VALUES (?1, ?2, ?3)")
                    .setParameter(1, sheet.getId()).setParameter(2, key).setParameter(3, n).executeUpdate();
        } else {
            n = ((Number) found.get(0)).longValue() + 1;
            em.createNativeQuery(
                    "UPDATE period_claim_number SET last_number = ?3 WHERE sheet_id = ?1 AND seq_key = ?2")
                    .setParameter(1, sheet.getId()).setParameter(2, key).setParameter(3, n).executeUpdate();
        }
        return prefix + "-" + n;
    }

    /** The next sheet-wide number of the sheet's tree within fiscal year {@code fy}: one after the last
     *  given in that year on any sheet of the tree, kept as the sheet's last number for the year. The
     *  tree's rows are locked (in id order) so concurrent openings anywhere in the tree go one after the other. */
    private long nextInTree(String sheetId, String fy) {
        Set<String> ids = wholeTree(sheetId);
        sheets.lockSheets(ids);
        Number max = (Number) em.createNativeQuery(
                "SELECT COALESCE(MAX(last_number), 0) FROM fiscal_claim_number WHERE fiscal_year = ?1 AND sheet_id IN (?2)")
                .setParameter(1, fy).setParameter(2, ids).getSingleResult();
        long n = max.longValue() + 1;
        int updated = em.createNativeQuery(
                "UPDATE fiscal_claim_number SET last_number = ?3 WHERE sheet_id = ?1 AND fiscal_year = ?2")
                .setParameter(1, sheetId).setParameter(2, fy).setParameter(3, n).executeUpdate();
        if (updated == 0) {
            em.createNativeQuery(
                    "INSERT INTO fiscal_claim_number (sheet_id, fiscal_year, last_number) VALUES (?1, ?2, ?3)")
                    .setParameter(1, sheetId).setParameter(2, fy).setParameter(3, n).executeUpdate();
        }
        return n;
    }

    /** All the sheets of the tree {@code sheetId} is in: its root (the top of its parent chain) and every
     *  sheet below the root. */
    private Set<String> wholeTree(String sheetId) {
        Set<String> up = new TreeSet<>();
        String root = sheetId;
        up.add(root);
        for (String p = sheets.findById(root).map(Sheet::getParent).orElse(null); p != null && up.add(p);
                p = sheets.findById(p).map(Sheet::getParent).orElse(null)) {
            root = p;
        }
        Set<String> ids = new TreeSet<>();
        ids.add(root);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            for (Sheet child : sheets.findByParentOrderByIdAsc(queue.poll())) {
                if (ids.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }
        ids.add(sheetId);
        return ids;
    }
}
