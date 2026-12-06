package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The people a claim is shared with: each holder with their share of the claim's due in hundredths of a percent,
 * in the order they were added.
 */
@Service
public class ClaimShares {

    /** One holder of a share of a claim: the person and their share in hundredths of a percent. */
    public record Share(long personId, long shareBp) implements java.io.Serializable {
    }

    private final JdbcTemplate jdbc;

    public ClaimShares(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Gives the person a share of the claim, on the sheet's today. */
    public void add(String sheetId, long claimId, long personId, long shareBp) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share_bp, on_date)"
                + " VALUES (?, ?, ?, ?, (SELECT s.today FROM sheet s WHERE s.id = ?))",
                sheetId, claimId, personId, shareBp, sheetId);
    }

    /** The claim's shares, in the order added. */
    public List<Share> of(String sheetId, long claimId) {
        return jdbc.query("SELECT person_id, share_bp FROM claim_share WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, i) -> new Share(rs.getLong(1), rs.getLong(2)), sheetId, claimId);
    }

    /** Every claim's shares on the sheet, in the order added, by claim id. */
    public Map<Long, List<Share>> bySheet(String sheetId) {
        return bySheet(sheetId, null);
    }

    /** Every claim's shares on the sheet given on or before {@code upTo} (null: all), in the order added, by claim id. */
    public Map<Long, List<Share>> bySheet(String sheetId, java.time.LocalDate upTo) {
        Map<Long, List<Share>> out = new HashMap<>();
        jdbc.query("SELECT claim_id, person_id, share_bp, on_date FROM claim_share WHERE sheet_id = ? ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    java.sql.Date on = rs.getDate(4);
                    if (upTo != null && on != null && on.toLocalDate().isAfter(upTo)) return;
                    out.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                            .add(new Share(rs.getLong(2), rs.getLong(3)));
                },
                sheetId);
        return out;
    }

    /**
     * A holder's part of a claim's due in cents: the due times their share divided by 100 (the share in hundredths
     * of a percent, so over 10000), rounded half to even.
     */
    public static long part(long dueCents, long shareBp) {
        long product = dueCents * shareBp;
        long q = Math.floorDiv(product, 10000L);
        long r = Math.floorMod(product, 10000L);
        if (r > 5000 || (r == 5000 && q % 2 != 0)) q++;
        return q;
    }

    /**
     * A holder's part of an unsettled claim in cents: the claim's amount times their share divided by 100, times
     * the rate of the holder's own grade divided by 100 (both in hundredths of a percent, so over 10000 each),
     * rounded like the claim (half up away from zero, else half to even).
     */
    public static long holderPart(long amountCents, long shareBp, long rateBp, boolean halfUp) {
        java.math.BigDecimal exact = java.math.BigDecimal.valueOf(amountCents)
                .multiply(java.math.BigDecimal.valueOf(shareBp))
                .multiply(java.math.BigDecimal.valueOf(rateBp))
                .movePointLeft(8);
        return exact.setScale(0, halfUp ? java.math.RoundingMode.HALF_UP : java.math.RoundingMode.HALF_EVEN)
                .longValueExact();
    }
}
