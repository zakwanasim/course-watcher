package coursewatcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

// turns the results page into a list of sections
public class ResultsParser {

    public static List<Section> parse(Document page) throws IOException {
        // some subjects only have grad classes
        if (page.text().contains("The search returns no results")) {
            return new ArrayList<>();
        }

        int expected = readTotal(page.text());
        List<Section> sections = new ArrayList<>();
        String course = "";
        String title = "";

        // the page has a heading for each course and then a row for each section under it
        for (Element element : page.select("div.testing_msg > span, td[data-label=Class]")) {
            if (element.tagName().equals("span")) {
                // looks like "CISC. 3130 - Data Structures"
                String heading = cleanUp(element.text());
                int dash = heading.indexOf(" - ");
                if (dash != -1) {
                    course = heading.substring(0, dash).replace(".", "");
                    title = heading.substring(dash + 3);
                }
            } else {
                Element row = element.parent();
                sections.add(new Section(getCell(row, "Class"), course, title, getCell(row, "Section"),
                        getCell(row, "DaysAndTimes"), getCell(row, "Instructor"), getStatus(row),
                        row.select("td[data-label=Class] a").attr("href")));
            }
        }

        // if these don't match then cuny probably changed the page
        if (sections.size() != expected) {
            throw new IOException("The page has " + expected + " sections but only " + sections.size() + " were read.");
        }
        return sections;
    }

    // reads the seat numbers from a class's own page
    public static Seats parseSeats(Document page) throws IOException {
        Element label = page.selectFirst("label:containsOwn(Class Capacity)");
        if (label == null) {
            throw new IOException("Couldn't find the seat numbers.");
        }

        // the numbers are always in this order: capacity, waitlist capacity, enrolled, waiting, open seats
        List<Element> numbers = label.closest("table").select("span");
        if (numbers.size() < 4) {
            throw new IOException("Some of the seat numbers are missing.");
        }
        int capacity = readNumber(numbers.get(0));
        int waitlistCapacity = readNumber(numbers.get(1));
        int enrolled = readNumber(numbers.get(2));
        int waiting = readNumber(numbers.get(3));
        return new Seats(enrolled, capacity, waiting, waitlistCapacity);
    }

    private static int readNumber(Element element) throws IOException {
        try {
            return Integer.parseInt(cleanUp(element.text()));
        } catch (NumberFormatException e) {
            throw new IOException("One of the seat numbers isn't a number.");
        }
    }

    // finds the number in "104 class section(s) found"
    private static int readTotal(String pageText) throws IOException {
        int end = pageText.indexOf(" class section(s) found");
        if (end == -1) {
            throw new IOException("This isn't a results page. The site might be down.");
        }
        int start = pageText.lastIndexOf(" ", end - 1) + 1;
        return Integer.parseInt(pageText.substring(start, end));
    }

    private static Status getStatus(Element row) throws IOException {
        Element icon = row.selectFirst("td[data-label=Status] img");
        if (icon == null) {
            throw new IOException("A class is missing its status.");
        }

        // don't use the alt text here, it says "Open" for every class even the closed ones
        String status = icon.attr("title").trim();
        if (status.equalsIgnoreCase("Open")) {
            return Status.OPEN;
        } else if (status.equalsIgnoreCase("Closed")) {
            return Status.CLOSED;
        } else if (status.toLowerCase().startsWith("wait")) {
            return Status.WAITLIST;
        }
        throw new IOException("Unknown class status: " + status);
    }

    // some classes have two lines in a cell, like a different time for each day
    private static String getCell(Element row, String label) {
        Element cell = row.selectFirst("td[data-label=" + label + "]");
        if (cell == null) {
            return "";
        }

        List<String> lines = new ArrayList<>();
        for (String part : cell.html().split("<br>")) {
            String line = cleanUp(Jsoup.parse(part).text());
            // the professor's name is repeated for each day, we only need it once
            if (!line.isEmpty() && !lines.contains(line)) {
                lines.add(line);
            }
        }
        return String.join(", ", lines);
    }

    // the page uses special spaces (nbsp) that trim() doesn't remove
    private static String cleanUp(String text) {
        return text.replace('\u00a0', ' ').replaceAll(" +", " ").trim();
    }
}
