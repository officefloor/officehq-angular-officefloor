package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.ClaimShare;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;

/** The claim shares on the people shown. Each claim shows its holders, "<name> <share>" in the order added,
 *  comma and space separated. For a claim that counts for its person with a due (not n/a), each holder's part
 *  is worked out per holder: the claim's amount times their share / 100, times the rate of the holder's own
 *  grade in force on the claim's date / 100, rounded like the claim to two decimals (0.00 when their grade has
 *  no rate). A SETTLED claim keeps its parts as frozen: its frozen due times each share / 100, rounded half to
 *  even. Each part is added to the
 *  holder's due-total (an n/a due-total then shows the part alone) and taken off the claim's own person's
 *  (an n/a due-total stays n/a), and likewise to their settled-total (a SETTLED claim) or open-total (an
 *  OPEN or PENDING claim). */
public final class ClaimShares {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private ClaimShares() {
    }

    /** {@code shown} are the people as shown before shares, {@code people} and {@code claims} the sheet's. */
    public static List<PersonResponse> apply(List<PersonResponse> shown, List<Person> people, List<Claim> claims,
            List<Rate> rates, Sheet sheet) {
        LocalDate today = sheet.getToday();
        Map<Long, Claim> claimById = claims.stream().filter(c -> c.getId() != null)
                .collect(Collectors.toMap(Claim::getId, Function.identity(), (a, b) -> a));
        if (claimById.values().stream().allMatch(c -> c.getShares().isEmpty())) {
            return shown;
        }
        Map<Long, Person> personById = people.stream().collect(Collectors.toMap(Person::getId, Function.identity(), (a, b) -> a));
        Map<Long, String> names = shown.stream().collect(Collectors.toMap(PersonResponse::id, PersonResponse::name, (a, b) -> a));
        Map<Long, BigDecimal> due = new HashMap<>();
        Map<Long, BigDecimal> settled = new HashMap<>();
        Map<Long, BigDecimal> open = new HashMap<>();
        Map<Long, List<ClaimResponse>> shownClaims = new HashMap<>();
        for (PersonResponse p : shown) {
            Person person = personById.get(p.id());
            shownClaims.put(p.id(), p.claims().stream().map(c -> {
                Claim claim = claimById.get(c.id());
                if (claim == null || claim.getShares().isEmpty()) {
                    return c;
                }
                List<ClaimShare> holders = claim.getShares().stream().filter(s -> names.containsKey(s.personId())).toList();
                if (person != null && claim.countsFor(person, today) && !"n/a".equals(c.due())) {
                    BigDecimal claimDue = new BigDecimal(c.due());
                    ClaimStatus status = claim.getStatus();
                    for (ClaimShare s : holders) {
                        BigDecimal part = status == ClaimStatus.SETTLED
                                ? claimDue.multiply(s.share()).divide(HUNDRED).setScale(2, RoundingMode.HALF_EVEN)
                                : holderPart(claim, s, personById.get(s.personId()), rates, sheet);
                        move(due, p.id(), s.personId(), part);
                        if (status == ClaimStatus.SETTLED) {
                            move(settled, p.id(), s.personId(), part);
                        } else if (status.isOpen()) {
                            move(open, p.id(), s.personId(), part);
                        }
                    }
                }
                return c.withShares(holders.stream()
                        .map(s -> names.get(s.personId()) + " " + s.share().setScale(2).toPlainString())
                        .collect(Collectors.joining(", ")));
            }).toList());
        }
        return shown.stream().map(p -> {
            String dueTotal = p.dueTotal();
            BigDecimal d = due.get(p.id());
            if (d != null) {
                if ("n/a".equals(dueTotal)) {
                    dueTotal = d.signum() > 0 ? d.setScale(2).toPlainString() : dueTotal;
                } else {
                    dueTotal = new BigDecimal(dueTotal).add(d).setScale(2).toPlainString();
                }
            }
            return p.withShared(shownClaims.get(p.id()), dueTotal, plus(p.settledTotal(), settled.get(p.id())),
                    plus(p.openTotal(), open.get(p.id())));
        }).toList();
    }

    /** The holder's part of a live claim: the claim's amount times their share / 100, at the rate of the
     *  holder's grade in force on the claim's date, rounded like the claim; 0.00 when their grade has no rate. */
    private static BigDecimal holderPart(Claim claim, ClaimShare s, Person holder, List<Rate> rates, Sheet sheet) {
        BigDecimal pct = holder == null ? null : Rate.pctFor(rates, holder.gradeOn(claim.getDate()), claim);
        if (pct == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        return Rate.due(claim.getAmount().multiply(s.share()).movePointLeft(2), pct, claim.roundingMode(sheet));
    }

    private static void move(Map<Long, BigDecimal> moves, long from, long to, BigDecimal part) {
        moves.merge(from, part.negate(), BigDecimal::add);
        moves.merge(to, part, BigDecimal::add);
    }

    private static String plus(String total, BigDecimal move) {
        if (move == null) {
            return total;
        }
        try {
            return new BigDecimal(total).add(move).setScale(2).toPlainString();
        } catch (NumberFormatException e) {
            return total;
        }
    }
}
