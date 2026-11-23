package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A sheet, chosen by its id. Everything else in the app is kept per sheet. */
@Entity
@Table(name = "sheet")
public class Sheet {

    @Id
    private String id;

    /** The sheet's "today": the only date the app's date-dependent rules and defaults may use. */
    @Column(nullable = false)
    private LocalDate today;

    /** The clerk limit: a clerk may settle a claim only when its due is at or below it (null: no limit). */
    @Column(name = "clerk_limit", precision = 12, scale = 2)
    private BigDecimal clerkLimit;

    /** The floor: a claim's live due is at least it (two decimals; starts at 1.00). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal floor = DEFAULT_FLOOR;

    /** The terms: a claim's due-by is its date plus this many days (starts at 14). */
    @Column(nullable = false)
    private int terms = DEFAULT_TERMS;

    /** Grade A's own terms in days (null: the sheet's terms). */
    @Column(name = "terms_a")
    private Integer termsA;

    /** Grade B's own terms in days (null: the sheet's terms). */
    @Column(name = "terms_b")
    private Integer termsB;

    /** Grade C's own terms in days (null: the sheet's terms). */
    @Column(name = "terms_c")
    private Integer termsC;

    /** The late percent: an overdue claim's due gains it of its figure for every full 30 days it is
     *  overdue (two decimals; starts at 0.00). */
    @Column(name = "late_pct", nullable = false, precision = 7, scale = 2)
    private BigDecimal latePct = DEFAULT_LATE_PCT;

    /** The policy date: a claim dated before it rounds half up, on or after it half to even (null:
     *  the sheet's today). */
    @Column(name = "policy_date")
    private LocalDate policyDate;

    /** Period numbering: from this date (null: off), while the sheet's today is on or after it, a
     *  claim opened is numbered within its period. */
    @Column(name = "period_numbering_from")
    private LocalDate periodNumberingFrom;

    /** The cap: a person's due-total is at most it (two decimals; null: no cap). */
    @Column(precision = 12, scale = 2)
    private BigDecimal cap;

    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    /** The terms a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;

    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    protected Sheet() {
    }

    /** A new sheet: its today starts as the real date. */
    public Sheet(String id, LocalDate today) {
        this.id = id;
        this.today = today;
    }

    public String getId() {
        return id;
    }

    public LocalDate getToday() {
        return today;
    }

    public void setToday(LocalDate today) {
        this.today = today;
    }

    public BigDecimal getClerkLimit() {
        return clerkLimit;
    }

    public void setClerkLimit(BigDecimal clerkLimit) {
        this.clerkLimit = clerkLimit;
    }

    public BigDecimal getCap() {
        return cap;
    }

    public void setCap(BigDecimal cap) {
        this.cap = cap;
    }

    public BigDecimal getFloor() {
        return floor == null ? DEFAULT_FLOOR : floor;
    }

    public void setFloor(BigDecimal floor) {
        this.floor = floor;
    }

    public int getTerms() {
        return terms;
    }

    public void setTerms(int terms) {
        this.terms = terms;
    }

    /** The terms set for {@code grade} itself (null: none, it uses the sheet's terms). */
    public Integer getGradeTerms(String grade) {
        return switch (grade == null ? "" : grade) {
            case "A" -> termsA;
            case "B" -> termsB;
            case "C" -> termsC;
            default -> null;
        };
    }

    /** Set the terms for {@code grade} itself (null: it uses the sheet's terms). */
    public void setGradeTerms(String grade, Integer days) {
        switch (grade) {
            case "A" -> termsA = days;
            case "B" -> termsB = days;
            case "C" -> termsC = days;
            default -> throw new IllegalArgumentException(grade);
        }
    }

    /** The terms in force for {@code grade}: its own, or else the sheet's. */
    public int termsFor(String grade) {
        Integer own = getGradeTerms(grade);
        return own != null ? own : terms;
    }

    public BigDecimal getLatePct() {
        return latePct == null ? DEFAULT_LATE_PCT : latePct;
    }

    public void setLatePct(BigDecimal latePct) {
        this.latePct = latePct;
    }

    /** The policy date set, or null when blank. */
    public LocalDate getPolicyDate() {
        return policyDate;
    }

    public void setPolicyDate(LocalDate policyDate) {
        this.policyDate = policyDate;
    }

    /** The policy date in force: the one set, else the sheet's today. */
    public LocalDate getPeriodNumberingFrom() {
        return periodNumberingFrom;
    }

    public void setPeriodNumberingFrom(LocalDate periodNumberingFrom) {
        this.periodNumberingFrom = periodNumberingFrom;
    }

    /** Whether a claim opened now is numbered within its period: the setting is a date and the
     *  sheet's today is on or after it. */
    public boolean periodNumberingOn() {
        return periodNumberingFrom != null && !today.isBefore(periodNumberingFrom);
    }

    public LocalDate policyDateInForce() {
        return policyDate != null ? policyDate : today;
    }
}
