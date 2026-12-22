package coursewatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ResultsParserTest {
    private String html;

    @BeforeEach
    public void loadPage() throws IOException {
        html = Files.readString(Path.of("src/test/resources/results.html"));
    }

    private List<Section> parse(String page) throws IOException {
        return ResultsParser.parse(Jsoup.parse(page));
    }

    @Test
    public void readsTheRightStatus() throws IOException {
        // the alt text says "Open" for all three of these
        List<Section> sections = parse(html);
        assertEquals(Status.OPEN, sections.get(0).getStatus());
        assertEquals(Status.CLOSED, sections.get(1).getStatus());
        assertEquals(Status.WAITLIST, sections.get(2).getStatus());
    }

    @Test
    public void putsSectionsUnderTheRightCourse() throws IOException {
        List<Section> sections = parse(html);
        assertEquals("CISC 1001", sections.get(0).getCourse());
        assertEquals("CISC 3130", sections.get(1).getCourse());
        assertEquals("Data Structures - Honors", sections.get(2).getTitle());
    }

    @Test
    public void handlesTwoMeetingTimes() throws IOException {
        Section section = parse(html).get(1);
        assertEquals("Tu 11:00AM - 12:15PM, Th 11:00AM - 1:55PM", section.getTimes());
        assertEquals("Alan Sample", section.getProfessor());
    }

    @Test
    public void searchNeedsEveryWord() throws IOException {
        Section section = parse(html).get(1);
        assertTrue(section.matches("3130 sample"));
        assertTrue(section.matches(""));
        assertFalse(section.matches("3130 lovelace"));
    }

    @Test
    public void readsTheSeats() throws IOException {
        String page = Files.readString(Path.of("src/test/resources/seats.html"));
        Seats seats = ResultsParser.parseSeats(Jsoup.parse(page));
        assertEquals("12/40", seats.getSeatsText());
        assertEquals("0/6", seats.getWaitlistText());
    }

    @Test
    public void readsTheLinkToTheClassPage() throws IOException {
        assertEquals("CFSearchToolController?class_number_searched=10002", parse(html).get(1).getLink());
    }

    @Test
    public void noResultsIsNotAnError() throws IOException {
        String page = "<html>The search returns no results that match the criteria specified.</html>";
        assertTrue(parse(page).isEmpty());
    }

    @Test
    public void failsIfItIsNotAResultsPage() {
        assertThrows(IOException.class, () -> parse("<html>Down for maintenance</html>"));
    }

    @Test
    public void failsIfSectionsAreMissing() {
        String page = html.replace("3 class section(s)", "4 class section(s)");
        assertThrows(IOException.class, () -> parse(page));
    }
}
