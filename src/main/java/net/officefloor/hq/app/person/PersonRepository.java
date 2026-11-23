package net.officefloor.hq.app.person;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonRepository extends JpaRepository<Person, Long> {

    /** A sheet's people in the order they were added. */
    List<Person> findBySheetIdOrderByIdAsc(String sheetId);

    /** The person on the sheet with this name key (see {@link Person#nameKey}), if any. */
    Optional<Person> findBySheetIdAndNameKey(String sheetId, String nameKey);

    /** The people on the sheet with this contact (see {@link Person#contactKey}). */
    List<Person> findBySheetIdAndContact(String sheetId, String contact);

    Optional<Person> findByIdAndSheetId(Long id, String sheetId);
}
