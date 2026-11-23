package net.officefloor.hq.app.claim;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/** The number a claim takes when it is opened. While the sheet's period numbering is on (a from-date
 *  on or before the sheet's today) it is {@code <period name>-<n>}, counting from 1 in the period the
 *  claim's date falls in, or {@code X-<n>} in a sequence of its own for a claim in no period; else
 *  the sheet's next sheet-wide number (which continues where it left off). Each sequence is taken
 *  under the sheet row's lock, so concurrent openings take their numbers one after the other. */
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
            return String.valueOf(sheets.nextClaimNumber(sheet.getId()));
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
}
