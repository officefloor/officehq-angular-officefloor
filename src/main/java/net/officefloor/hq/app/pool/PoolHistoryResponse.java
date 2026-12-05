package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A period's pools as they stood at the end of its to-date (the sheet's today then being that day): the period's
 * name and to-date (yyyy-mm-dd), the pot then with two decimals ("" for none), the pools and their members then, the
 * ids of the people retired then and of those with a hold covering that day.
 */
public record PoolHistoryResponse(String period, String to, String pot, List<PoolResponse> pools,
        List<String> retired, List<String> held) {
}
