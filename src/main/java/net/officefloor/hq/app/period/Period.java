package net.officefloor.hq.app.period;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;

/** A sheet's period: a name unique on the sheet and a from and to date, inclusive. */
@Entity
@Table(name = "period")
public class Period {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(nullable = false)
    private String name;

    @Column(name = "from_date", nullable = false)
    private LocalDate from;

    @Column(name = "to_date", nullable = false)
    private LocalDate to;

    @Column(nullable = false)
    private boolean closed;

    /** True while the period is soft-closed (closed is then true too): figures fixed, claims still changeable. */
    @Column(name = "soft_closed", nullable = false)
    private boolean softClosed;

    /** True while a steward has locked the period: it then cannot be reopened. */
    @Column(nullable = false)
    private boolean locked;

    /** The most OPEN or PENDING claims a person may have in the period; null for no cap. */
    @Column(name = "claim_cap")
    private Integer cap;

    @Column(name = "closed_total")
    private BigDecimal closedTotal;

    /** Each person's due-total for the period (by person id), fixed when it was closed; empty while open. */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "period_person_total",
            joinColumns = @jakarta.persistence.JoinColumn(name = "period_id"))
    @jakarta.persistence.MapKeyColumn(name = "person_id")
    @Column(name = "total", nullable = false)
    private java.util.Map<Long, BigDecimal> closedPersonTotals = new java.util.HashMap<>();

    /** Each person's carried figure for the period (by person id), fixed when it was closed; empty while open. */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "period_person_carried",
            joinColumns = @jakarta.persistence.JoinColumn(name = "period_id"))
    @jakarta.persistence.MapKeyColumn(name = "person_id")
    @Column(name = "carried", nullable = false)
    private java.util.Map<Long, BigDecimal> closedPersonCarried = new java.util.HashMap<>();

    /** Each person's opening balance for the period (by person id): the pasted amounts added together. */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "period_person_opening",
            joinColumns = @jakarta.persistence.JoinColumn(name = "period_id"))
    @jakarta.persistence.MapKeyColumn(name = "person_id")
    @Column(name = "amount", nullable = false)
    private java.util.Map<Long, BigDecimal> personOpenings = new java.util.HashMap<>();

    /** Each pool member's cut for the period (by pool name, a newline, then the member's key), fixed when
     *  it was closed or soft-closed ("" for a member who had none then); empty while open. */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "period_pool_cut",
            joinColumns = @jakarta.persistence.JoinColumn(name = "period_id"))
    @jakarta.persistence.MapKeyColumn(name = "cut_key")
    @Column(name = "cut", nullable = false)
    private java.util.Map<String, String> closedCuts = new java.util.HashMap<>();

    protected Period() {
    }

    public Period(String sheetId, String name, LocalDate from, LocalDate to) {
        this.sheetId = sheetId;
        this.name = name;
        this.from = from;
        this.to = to;
    }

    public Period(String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        this(sheetId, name, from, to);
        this.cap = cap;
    }

    /** The most OPEN or PENDING claims a person may have in the period; null for no cap. */
    public Integer getCap() {
        return cap;
    }

    public Long getId() {
        return id;
    }

    public String getSheetId() {
        return sheetId;
    }

    public String getName() {
        return name;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    public boolean isClosed() {
        return closed;
    }

    /** Whether the period is soft-closed: its figures fixed, but claims dated in it still changeable. */
    public boolean isSoftClosed() {
        return closed && softClosed;
    }

    /** Whether the period is fully closed (not soft): no claim dated in it can be changed. */
    public boolean isHardClosed() {
        return closed && !softClosed;
    }

    /** Soft-close the period, fixing its due-total and each person's figure as a close does. */
    public void softClose(BigDecimal total, java.util.Map<Long, BigDecimal> personTotals,
            java.util.Map<Long, BigDecimal> personCarried) {
        close(total, personTotals, personCarried);
        this.softClosed = true;
    }

    /** The due-total fixed when the period was closed; null while open. */
    public BigDecimal getClosedTotal() {
        return closedTotal;
    }

    /** Close the period, fixing its due-total at {@code total}. */
    public void close(BigDecimal total) {
        close(total, java.util.Map.of(), java.util.Map.of());
    }

    /** Close the period, fixing its due-total at {@code total} and each person's due-total for it at
     *  {@code personTotals} and each person's carried figure for it at {@code personCarried} (by person id). */
    public void close(BigDecimal total, java.util.Map<Long, BigDecimal> personTotals,
            java.util.Map<Long, BigDecimal> personCarried) {
        this.closed = true;
        this.softClosed = false;
        this.closedTotal = total;
        this.closedPersonTotals.clear();
        this.closedPersonTotals.putAll(personTotals);
        this.closedPersonCarried.clear();
        this.closedPersonCarried.putAll(personCarried);
    }

    /** The person's carried figure fixed when the period was closed: 0.00 when they had none then (added later). */
    public BigDecimal closedCarriedOf(long personId) {
        BigDecimal carried = closedPersonCarried == null ? null : closedPersonCarried.get(personId);
        return (carried == null ? BigDecimal.ZERO : carried).setScale(2);
    }

    /** The person's opening balance for the period: 0.00 when none was pasted. */
    public BigDecimal openingOf(long personId) {
        BigDecimal opening = personOpenings == null ? null : personOpenings.get(personId);
        return (opening == null ? BigDecimal.ZERO : opening).setScale(2);
    }

    /** Add {@code amount} to the person's opening balance for the period. */
    public void addOpening(long personId, BigDecimal amount) {
        personOpenings.merge(personId, amount.setScale(2), BigDecimal::add);
    }

    /** Take {@code amount} back off the person's opening balance for the period (none left: removed). */
    public void takeBackOpening(long personId, BigDecimal amount) {
        BigDecimal left = openingOf(personId).subtract(amount.setScale(2));
        if (left.signum() == 0) {
            personOpenings.remove(personId);
        } else {
            personOpenings.put(personId, left.setScale(2));
        }
    }

    /** The person's due-total fixed when the period was closed: 0.00 when they had none then (added later). */
    public BigDecimal closedTotalOf(long personId) {
        return closedPersonTotals.getOrDefault(personId, BigDecimal.ZERO).setScale(2);
    }

    /** Move the person {@code fromId}'s fixed figures and opening balance for the period to the person
     *  {@code intoId} (a merge), added to any the other already has. */
    public void mergePerson(long fromId, long intoId) {
        moveFigure(closedPersonTotals, fromId, intoId);
        moveFigure(closedPersonCarried, fromId, intoId);
        moveFigure(personOpenings, fromId, intoId);
    }

    private static void moveFigure(java.util.Map<Long, BigDecimal> figures, long fromId, long intoId) {
        BigDecimal moved = figures == null ? null : figures.remove(fromId);
        if (moved != null) {
            figures.merge(intoId, moved, BigDecimal::add);
        }
    }

    /** Whether a steward has locked the period: it then cannot be reopened. */
    public boolean isLocked() {
        return locked;
    }

    /** Lock or unlock the period. */
    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    /** Fix each pool member's cut for the period at {@code cuts} (see {@link #closedCuts}). */
    public void fixCuts(java.util.Map<String, String> cuts) {
        this.closedCuts.clear();
        this.closedCuts.putAll(cuts);
    }

    /** The pool member's cut fixed when the period was closed ("" when the member was not in the pool
     *  then), or null while open ({@code key}: the pool's name, a newline, then the member's key). */
    public String closedCutOf(String key) {
        return !closed ? null : closedCuts == null ? "" : closedCuts.getOrDefault(key, "");
    }

    /** Reopen the period: its due-total is live again. */
    public void reopen() {
        this.closed = false;
        this.softClosed = false;
        this.closedTotal = null;
        this.closedPersonTotals.clear();
        this.closedPersonCarried.clear();
        this.closedCuts.clear();
    }

    /** The (fully, not soft) closed period containing {@code date}, or null when none does. */
    public static Period closedOn(Collection<Period> periods, LocalDate date) {
        return periods.stream().filter(p -> p.isHardClosed() && p.contains(date)).findFirst().orElse(null);
    }

    /** The soft-closed period containing {@code date}, or null when none does. */
    public static Period softClosedOn(Collection<Period> periods, LocalDate date) {
        return periods.stream().filter(p -> p.isSoftClosed() && p.contains(date)).findFirst().orElse(null);
    }

    /** Whether {@code date} falls in this period (both ends included). */
    public boolean contains(LocalDate date) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }

    /** Whether this period shares a day with the dates {@code from} to {@code to}, inclusive. */
    public boolean overlaps(LocalDate from, LocalDate to) {
        return !from.isAfter(this.to) && !to.isBefore(this.from);
    }

    /** The period containing {@code date}, or null when none does. */
    public static Period on(Collection<Period> periods, LocalDate date) {
        return periods.stream().filter(p -> p.contains(date)).findFirst().orElse(null);
    }

    /** The name of the period containing {@code date}, or "" when none does. */
    public static String nameOn(Collection<Period> periods, LocalDate date) {
        return periods.stream().filter(p -> p.contains(date)).map(Period::getName).findFirst().orElse("");
    }
}
