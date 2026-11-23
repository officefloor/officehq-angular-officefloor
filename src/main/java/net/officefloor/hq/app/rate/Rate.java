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
import java.util.List;
import java.util.Objects;

/** A sheet's rate for a grade: a percent with two decimals, in force from its from-date (null: from
 *  the beginning of time) until the grade's next rate takes over or through its to-date (null: open-ended). */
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

    @Column(name = "to_date")
    private LocalDate to;

    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal pct;

    /** How many versions the rate has had (its older values are kept as {@link RateVersion}s); the
     *  values on this row are always the newest version, the one in force. */
    @Column(nullable = false)
    private int version = 1;

    /** Forward-only (saved with a from-date on or after the sheet's today): the largest claim key
     *  when it was saved, so it applies only to claims with a larger key. Null: applies to every claim. */
    @Column(name = "forward_after")
    private Long forwardAfter;

    /** How many sheets up the rate comes from: 0 this sheet's own, 1 its parent's, and so on. Never stored. */
    private transient int level;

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

    public LocalDate getTo() {
        return to;
    }

    public void setTo(LocalDate to) {
        this.to = to;
    }

    public BigDecimal getPct() {
        return pct;
    }

    public void setPct(BigDecimal pct) {
        this.pct = pct;
    }

    public int getVersion() {
        return version < 1 ? 1 : version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public Long getForwardAfter() {
        return forwardAfter;
    }

    public void setForwardAfter(Long forwardAfter) {
        this.forwardAfter = forwardAfter;
    }

    /** Whether this rate is inherited from a sheet further up rather than the sheet's own. */
    public boolean isInherited() {
        return level > 0;
    }

    /** A detached copy of this rate standing in from {@code level} sheets up; never saved. */
    public Rate inherited(int level) {
        Rate copy = new Rate(sheetId, grade, from, pct);
        copy.to = to;
        copy.version = version;
        copy.forwardAfter = forwardAfter;
        copy.level = level;
        return copy;
    }

    /** Whether this rate could apply on {@code date}: it has no from-date or it is on or before it. */
    private boolean appliesOn(LocalDate date) {
        return from == null || !from.isAfter(date);
    }

    /** The percent of the grade's rate in force on {@code date}: the one whose from-date is the latest
     *  on or before it (no from-date counts as the earliest), or null when none applies or
     *  that rate's to-date is before {@code date}. */
    public static BigDecimal pctOn(Collection<Rate> rates, String grade, LocalDate date) {
        // this sheet's own rates first; where none is in force, the parent's, then the parent's parent's ...
        java.util.SortedSet<Integer> levels = new java.util.TreeSet<>();
        for (Rate r : rates) {
            levels.add(r.level);
        }
        for (int level : levels) {
            BigDecimal pct = pctOn(rates, grade, date, level);
            if (pct != null) {
                return pct;
            }
        }
        return null;
    }

    /** As {@link #pctOn(Collection, String, LocalDate)}, among the rates from {@code level} sheets up only. */
    private static BigDecimal pctOn(Collection<Rate> rates, String grade, LocalDate date, int level) {
        Rate best = null;
        for (Rate r : rates) {
            if (r.level != level || !Objects.equals(r.grade, grade) || !r.appliesOn(date)) {
                continue;
            }
            if (best == null || (best.from == null && r.from != null)
                    || (best.from != null && r.from != null && r.from.isAfter(best.from))) {
                best = r;
            }
        }
        // a rate applies through its to-date: past it, the grade has no rate until a later one starts
        if (best == null || (best.to != null && best.to.isBefore(date))) {
            return null;
        }
        return best.pct;
    }

    /** The percent of the grade's rate that applies to {@code claim} on its date: as
     *  {@link #pctOn(Collection, String, LocalDate)}, leaving out forward-only rates saved after the
     *  claim was added. */
    public static BigDecimal pctFor(Collection<Rate> rates, String grade, net.officefloor.hq.app.claim.Claim claim) {
        Long key = claim.getAddedKey();
        if (key == null) {
            return pctOn(rates, grade, claim.getDate()); // not yet added: every rate applies
        }
        List<Rate> applying = new java.util.ArrayList<>();
        for (Rate r : rates) {
            if (r.forwardAfter == null || key > r.forwardAfter) {
                applying.add(r);
            }
        }
        return pctOn(applying, grade, claim.getDate());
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
