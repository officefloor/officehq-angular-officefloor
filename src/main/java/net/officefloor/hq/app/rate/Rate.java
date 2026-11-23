package net.officefloor.hq.app.rate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Objects;

/** A sheet's rate for a grade: a percent with two decimals, in force from its from-date (null: from
 *  the beginning of time) until the grade's next rate takes over. */
@Entity
@Table(name = "rate")
public class Rate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(nullable = false)
    private String grade;

    @Column(name = "from_date")
    private LocalDate from;

    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal pct;

    protected Rate() {
    }

    public Rate(String sheetId, String grade, LocalDate from, BigDecimal pct) {
        this.sheetId = sheetId;
        this.grade = grade;
        this.from = from;
        this.pct = pct;
    }

    public Long getId() {
        return id;
    }

    public String getSheetId() {
        return sheetId;
    }

    public String getGrade() {
        return grade;
    }

    public LocalDate getFrom() {
        return from;
    }

    public BigDecimal getPct() {
        return pct;
    }

    public void setPct(BigDecimal pct) {
        this.pct = pct;
    }

    /** Whether this rate could apply on {@code date}: it has no from-date or it is on or before it. */
    private boolean appliesOn(LocalDate date) {
        return from == null || !from.isAfter(date);
    }

    /** The percent of the grade's rate in force on {@code date}: the one whose from-date is the latest
     *  on or before it (no from-date counts as the earliest), or null when none applies. */
    public static BigDecimal pctOn(Collection<Rate> rates, String grade, LocalDate date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!Objects.equals(r.grade, grade) || !r.appliesOn(date)) {
                continue;
            }
            if (best == null || (best.from == null && r.from != null)
                    || (best.from != null && r.from != null && r.from.isAfter(best.from))) {
                best = r;
            }
        }
        return best == null ? null : best.pct;
    }

    /** {@code amount} times {@code pct}, divided by 100, rounded half to even to two decimals. */
    public static BigDecimal due(BigDecimal amount, BigDecimal pct) {
        return due(amount, pct, RoundingMode.HALF_EVEN);
    }

    /** {@code amount} times {@code pct}, divided by 100, rounded by {@code mode} to two decimals. */
    public static BigDecimal due(BigDecimal amount, BigDecimal pct, RoundingMode mode) {
        return amount.multiply(pct).movePointLeft(2).setScale(2, mode);
    }
}
