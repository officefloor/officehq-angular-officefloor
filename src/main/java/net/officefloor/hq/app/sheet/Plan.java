package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A person's plan: an amount, a start date, every N days and an end date. Its dates are the start, then
 *  every N days, up to the end. A monthly plan instead runs on a day of the month: that day in every month
 *  from the start's month (on the month's last day when it is shorter), leaving out dates before the start. {@code seq} is its place in the order plans were added on the sheet (and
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

    /** The day of the month (1 to 31) a monthly plan runs on; null for a plan every N days. */
    @Column(name = "day_of_month")
    private Integer day;

    @Column(name = "end_date", nullable = false)
    private LocalDate end;

    /** The descendant sheet the plan makes its claims on (for the person of the same name there); null
     *  for the plan's own sheet. */
    @Column(name = "target_sheet")
    private String target;

    @Column(name = "made", nullable = false)
    private String made = "";

    /** Whether the plan is paused now. */
    @Column(name = "paused", nullable = false)
    private boolean paused;

    /** The plan's pause intervals, {@code <paused-on>:<resumed-on>} comma separated (resumed-on blank
     *  while still paused): a plan date on or after paused-on and before resumed-on is skipped. */
    @Column(name = "pauses", nullable = false)
    private String pauses = "";

    /** The plan's amount changes, oldest first, {@code <changed-on>=<amount>} comma separated. */
    @Column(name = "changes", nullable = false)
    private String changes = "";

    protected Plan() {
    }

    /** A plan every {@code every} days, or (with {@code day} given, every 0) monthly on that day of the month. */
    public Plan(int seq, Long personId, BigDecimal amount, LocalDate start, int every, Integer day, LocalDate end,
            String target) {
        this.seq = seq;
        this.target = target;
        this.day = day;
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

    /** The day of the month a monthly plan runs on; null for a plan every N days. */
    public Integer getDay() {
        return day;
    }

    public LocalDate getEnd() {
        return end;
    }

    /** The descendant sheet the plan makes its claims on; null for the plan's own sheet. */
    public String getTarget() {
        return target;
    }

    /** Change the plan's amount from {@code on}: claims made from then on take it, those made keep theirs. */
    public void changeAmount(LocalDate on, BigDecimal newAmount) {
        amount = newAmount;
        String change = on + "=" + newAmount.setScale(2).toPlainString();
        changes = changes == null || changes.isEmpty() ? change : changes + "," + change;
    }

    /** The plan's amount changes, oldest first, as {@code <date> amount=<amount>}. */
    public List<String> changeLines() {
        if (changes == null || changes.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(changes.split(",")).map(c -> {
            String[] parts = c.split("=", 2);
            return parts[0] + " amount=" + parts[1];
        }).toList();
    }

    /** Whether the plan is paused now. */
    public boolean isPaused() {
        return paused;
    }

    /** Pause the plan from {@code on}; false (nothing changed) when it is already paused. */
    public boolean pause(LocalDate on) {
        if (paused) {
            return false;
        }
        paused = true;
        String interval = on + ":";
        pauses = pauses == null || pauses.isEmpty() ? interval : pauses + "," + interval;
        return true;
    }

    /** Resume the plan from {@code on}; false (nothing changed) when it is not paused. */
    public boolean resume(LocalDate on) {
        if (!paused) {
            return false;
        }
        paused = false;
        pauses = pauses + on;
        return true;
    }

    /** Whether the plan date {@code date} falls in one of its pauses, so it is skipped. */
    private boolean skipped(LocalDate date) {
        if (pauses == null || pauses.isEmpty()) {
            return false;
        }
        for (String interval : pauses.split(",")) {
            String[] parts = interval.split(":", -1);
            LocalDate from = LocalDate.parse(parts[0]);
            LocalDate to = parts.length < 2 || parts[1].isEmpty() ? null : LocalDate.parse(parts[1]);
            if (!date.isBefore(from) && (to == null || date.isBefore(to))) {
                return true;
            }
        }
        return false;
    }

    /** The plan's dates up to {@code until} (and its end), earliest first, leaving out those skipped by a pause. */
    public List<LocalDate> datesUpTo(LocalDate until) {
        return scheduleUpTo(until).stream().filter(d -> !skipped(d)).toList();
    }

    /** The plan's scheduled dates up to {@code until} (and its end), earliest first. */
    private List<LocalDate> scheduleUpTo(LocalDate until) {
        LocalDate last = until.isBefore(end) ? until : end;
        List<LocalDate> dates = new ArrayList<>();
        if (day != null) {
            // that day in every month from the start's month, a day beyond the month's length on its last day
            for (YearMonth m = YearMonth.from(start); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                if (!d.isBefore(start) && !d.isAfter(last)) {
                    dates.add(d);
                }
            }
            return dates;
        }
        for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) {
            dates.add(d);
        }
        return dates;
    }

    /** The plan's first {@code count} dates after {@code today} (and on or before its end), earliest first. */
    public List<LocalDate> nextDates(LocalDate today, int count) {
        return datesUpTo(end).stream().filter(d -> d.isAfter(today)).limit(count).toList();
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
