package net.officefloor.hq.app.person;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonWatchRepository extends JpaRepository<PersonWatch, Long> {

    /** The person's watchers, in the order they started watching. */
    List<PersonWatch> findByPersonIdOrderByIdAsc(Long personId);

    /** The watches a user holds on a sheet. */
    List<PersonWatch> findBySheetIdAndUser(String sheetId, String user);

    Optional<PersonWatch> findByPersonIdAndUser(Long personId, String user);
}
