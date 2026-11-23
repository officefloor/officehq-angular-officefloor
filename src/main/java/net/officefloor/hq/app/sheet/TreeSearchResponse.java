package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people of a sheet's tree matching a search, each line "sheet-id name due-total". */
public record TreeSearchResponse(List<String> lines) {
}
