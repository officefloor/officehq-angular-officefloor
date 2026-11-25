package net.officefloor.hq.app.claim;

/** A share of a claim held by another person on the sheet: the holder's id and name, and the share
 *  (a percent, two decimals). */
public record ClaimShare(long personId, String name, String share) implements java.io.Serializable {

    /** The share in hundredths of a percent. */
    public long bp() {
        String[] parts = share.split("\\.");
        return Long.parseLong(parts[0]) * 100 + Long.parseLong(parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "0");
    }

    /** The holder's part of a due of {@code cents}: the due times the share divided by 100, rounded half to even. */
    public long partOf(long cents) {
        long n = cents * bp();
        if (n < 0) return -halfEven(-n);
        return halfEven(n);
    }

    private static long halfEven(long n) {
        long q = n / 10000;
        long r = n % 10000;
        return r > 5000 || (r == 5000 && q % 2 == 1) ? q + 1 : q;
    }
}
