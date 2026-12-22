package coursewatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class SemesterTest {
    @Test
    public void picksTheSemesterPeopleAreSigningUpFor() {
        assertEquals("2027 Spring Term", Semester.getName(LocalDate.of(2026, 12, 21)));
        assertEquals("2027 Spring Term", Semester.getName(LocalDate.of(2027, 1, 20)));
        assertEquals("2027 Fall Term", Semester.getName(LocalDate.of(2027, 5, 1)));
        assertEquals("2028 Spring Term", Semester.getName(LocalDate.of(2027, 10, 1)));
    }

    @Test
    public void findsTheCodeInCunysList() {
        Map<String, String> terms = new HashMap<>();
        terms.put("1269", "2026 Fall Term");
        terms.put("1272", "2027 Spring Term");
        assertEquals("1272", Semester.findCode(terms, LocalDate.of(2026, 12, 21)));
        assertEquals("", Semester.findCode(terms, LocalDate.of(2027, 5, 1)));
    }
}
