package coursewatcher;

import java.io.IOException;
import java.util.List;
import java.util.Map;

// this is an interface so the tests can use a fake search instead of the real site
public interface ClassSearch {
    // the maps go from code to name, like "CMIS" to "Computer Information Systems"
    Map<String, String> getTerms() throws IOException;

    Map<String, String> getSubjects(String term) throws IOException;

    List<Section> search(String term, String subject) throws IOException;

    // each class has its own page for this, and they take about 2 seconds each
    Seats getSeats(String term, Section section) throws IOException;
}
