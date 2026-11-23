package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A person's plan: an amount, a start date, every N days and an end date. Its dates are the start, then
 *  every N days, up to the end. {@code seq} is its place in the order plans were added on the sheet (and
 *  its id there); {@code made} holds the plan dates it has made a claim for (yyyy-MM-dd, comma separated). */
@Embeddable
public class Plan {

    @Column(name = "seq", nullable = false)
    private int seq;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "start_date", nullable = false)
    private LocalDate start;

    @Column(name = "every_days", nullable = false)
    private int every;

    @Column(name = "end_date", nullable = false)
    private LocalDate end;

    @Column(name = "made", nullable = false)
    private String made = "";

    protected Plan() {
    }

    public Plan(int seq, Long personId, BigDecimal amount, LocalDate start, int every, LocalDate end) {
        this.seq = seq;
        this.personId = personId;
        this.amount = amount;
        this.start = start;
        this.every = every;
        this.end = end;
    }

    public int getSeq() {
        return seq;
    }

    public Long getPersonId() {
        return personId;
    }

    void setPersonId(Long personId) {
        this.personId = personId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getStart() {
        return start;
    }

    public int getEvery() {
        return every;
    }

    public LocalDate getEnd() {
        return end;
    }

    /** The plan's dates up to {@code until} (and its end), earliest first. */
    public List<LocalDate> datesUpTo(LocalDate until) {
        LocalDate last = until.isBefore(end) ? until : end;
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) {
            dates.add(d);
        }
        return dates;
    }

    private List<String> madeDates() {
        return made == null || made.isEmpty() ? List.of() : Arrays.asList(made.split(","));
    }

    /** Whether the plan has made a claim for its date {@code date}. */
    public boolean hasMade(LocalDate date) {
        return madeDates().contains(date.toString());
    }

    /** Record that the plan made a claim for its date {@code date}. */
    public void markMade(LocalDate date) {
        made = made == null || made.isEmpty() ? date.toString() : made + "," + date;
    }

    /** How many claims the plan has made so far. */
    public int madeCount() {
        return madeDates().size();
    }
}
