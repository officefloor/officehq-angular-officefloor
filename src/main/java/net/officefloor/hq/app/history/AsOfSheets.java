package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.officefloor.hq.app.rate.RateRepository;
import org.springframework.stereotype.Component;

/**
 * Reads of one sheet as it stood at the end of a date, served from its past copy ({@link AsOfViews}) with the parent
 * sheets whose rates fill its own as they stood then too. Run outside any transaction: each read takes a connection
 * of its own, pointed at the copy.
 */
@Component
public class AsOfSheets {

    private static final ThreadLocal<LocalDate> DATE = new ThreadLocal<>();

    private final AsOfViews views;
    private final RateRepository rates;

    public AsOfSheets(AsOfViews views, RateRepository rates) {
        this.views = views;
        this.rates = rates;
    }

    /** The as-of date of the screen whose request this thread serves (null: none, or the request's reads are live). */
    public static LocalDate date() {
        return DATE.get();
    }

    /** Set the as-of date of the request this thread serves (null: none). */
    static void useDate(LocalDate date) {
        if (date == null) {
            DATE.remove();
        } else {
            DATE.set(date);
        }
    }

    /** Point this thread's reads at the sheet as it stood at the end of {@code date}. */
    void enter(String sheetId, LocalDate date) {
        AsOfSchema.use(null);
        AsOfSchema.useAncestors(null);
        String schema = views.schemaFor(sheetId, date);
        Map<String, String> ancestors = new HashMap<>();
        for (String a : rates.ancestors(sheetId)) {
            String s = views.schemaFor(a, date);
            if (s != null) {
                ancestors.put(a, s);
            }
        }
        AsOfSchema.use(schema);
        AsOfSchema.useAncestors(ancestors);
    }

    /** Back to the live store. */
    static void leave() {
        AsOfSchema.use(null);
        AsOfSchema.useAncestors(null);
    }

    /**
     * The read made of the sheet as it stood at the end of {@code date}, with the date as its today; null when the sheet
     * is not in the store.
     */
    public <T> T read(String sheetId, LocalDate date, Supplier<T> read) {
        AsOfSchema.use(null);
        AsOfSchema.useAncestors(null);
        if (views.schemaFor(sheetId, date) == null) {
            return null;
        }
        enter(sheetId, date);
        try {
            return read.get();
        } finally {
            leave();
        }
    }
}
