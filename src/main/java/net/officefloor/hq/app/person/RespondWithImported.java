package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the counts, the added people and the updated people. */
public class RespondWithImported {
    public void respond(@Val ImportedPeople added, ObjectResponse<ResponseEntity<ImportResponse>> response) {
        var people = added.people().stream().map(PersonResponse::from).toList();
        response.send(new ResponseEntity<>(new ImportResponse(people.size(), added.updated().size(), people,
                added.updated()), HttpStatus.CREATED));
    }
}
