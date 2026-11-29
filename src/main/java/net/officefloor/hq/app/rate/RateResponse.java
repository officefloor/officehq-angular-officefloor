package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;

/**
 * A grade's rate as the screen sees it: the percent with two decimals and its from-date (yyyy-mm-dd,
 * null for the beginning of time), its to-date (yyyy-mm-dd, null for no end) and its version count;
 * when it was saved (a value of the sequence claims are added by) and whether it is forward-only (saved
 * with a from-date on or after the sheet's today: it applies only to claims added after it was saved);
 * and the earlier sets of the same grade and from-date, oldest first, that claims added before it keep.
 */
public record RateResponse(String grade, String pct, String from, String to, int version, Long seq, boolean forward,
        List<Earlier> earlier) {

    /** An earlier set of the rate: its percent, to-date, when it was saved and whether it is forward-only. */
    public record Earlier(String pct, String to, long seq, boolean forward) {
    }

    /** The rate with when it was saved and its earlier sets, as the sheet's rate log holds them. */
    static RateResponse from(Rate rate, List<RateRepository.LogEntry> log) {
        List<RateRepository.LogEntry> sets = log.stream().filter(e -> e.grade().equals(rate.grade())
                && java.util.Objects.equals(e.from(), rate.from())).toList();
        Long seq = null;
        boolean forward = false;
        List<Earlier> earlier = new ArrayList<>();
        for (int i = 0; i < sets.size(); i++) {
            RateRepository.LogEntry e = sets.get(i);
            if (i == sets.size() - 1) {
                seq = e.seq();
                forward = e.forward();
            } else {
                earlier.add(new Earlier(e.pct().toPlainString(), e.to() == null ? null : e.to().toString(), e.seq(), e.forward()));
            }
        }
        return new RateResponse(rate.grade(), rate.pct().toPlainString(),
                rate.from() == null ? null : rate.from().toString(),
                rate.to() == null ? null : rate.to().toString(), rate.version(), seq, forward, earlier);
    }
}
