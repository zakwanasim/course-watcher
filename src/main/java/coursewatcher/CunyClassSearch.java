package coursewatcher;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

// searches cuny's public class search page, no login needed
public class CunyClassSearch implements ClassSearch {
    private static final String SITE = "https://globalsearch.cuny.edu/CFGlobalSearchTool/";

    // the site remembers our term with a session, so keep them instead of starting over each time.
    // every thread gets its own because the site mixes up pages if two threads share one
    private Map<String, Connection> sessions = new ConcurrentHashMap<>();
    private Map<String, Map<String, String>> subjectsByTerm = new ConcurrentHashMap<>();

    @Override
    public Map<String, String> getTerms() throws IOException {
        Document page = newSession().newRequest(SITE + "search.jsp").get();
        return readDropdown(page, "term_value");
    }

    @Override
    public Map<String, String> getSubjects(String term) throws IOException {
        getSession(term);
        return subjectsByTerm.get(term);
    }

    @Override
    public List<Section> search(String term, String subject) throws IOException {
        Connection current = getSession(term);
        try {
            return searchOnce(current, term, subject);
        } catch (IOException e) {
            // the session might have expired, so try one more time with a new one
            sessions.remove(getSessionKey(term));
            return searchOnce(getSession(term), term, subject);
        }
    }

    @Override
    public Seats getSeats(String term, Section section) throws IOException {
        Connection current = getSession(term);
        try {
            return getSeatsOnce(current, section);
        } catch (IOException e) {
            sessions.remove(getSessionKey(term));
            return getSeatsOnce(getSession(term), section);
        }
    }

    private Seats getSeatsOnce(Connection current, Section section) throws IOException {
        Document page = current.newRequest(SITE + section.getLink()).get();
        // make sure it's really the page for this class
        String text = page.text().replace('\u00a0', ' ');
        if (!text.contains("Class Number " + section.getClassNumber())) {
            throw new IOException("Got the wrong page for class " + section.getClassNumber());
        }
        return ResultsParser.parseSeats(page);
    }

    private List<Section> searchOnce(Connection current, String term, String subject) throws IOException {
        Map<String, String> subjects = getSubjects(term);
        if (!subjects.containsKey(subject)) {
            throw new IOException("That subject isn't offered this term.");
        }

        // the site won't search with only a subject, it needs the career too.
        // it also shows an error page if any of the empty ones are missing
        Document results = current.newRequest(SITE + "CFSearchToolController")
                .data("selectedSubjectName", subjects.get(subject))
                .data("subject_name", subject)
                .data("selectedCCareerName", "Undergraduate")
                .data("courseCareer", "UGRD")
                .data("selectedCAttrName", "")
                .data("courseAttr", "")
                .data("selectedCAttrVName", "")
                .data("courseAttValue", "")
                .data("selectedReqDName", "")
                .data("reqDesignation", "")
                .data("selectedSessionName", "")
                .data("class_session", "")
                .data("selectedModeInsName", "")
                .data("meetingStart", "LT")
                .data("selectedMeetingStartName", "less than")
                .data("meetingStartText", "")
                .data("AndMeetingStartText", "")
                .data("meetingEnd", "LE")
                .data("selectedMeetingEndName", "less than or equal to")
                .data("meetingEndText", "")
                .data("AndMeetingEndText", "")
                .data("daysOfWeek", "I")
                .data("selectedDaysOfWeekName", "include only these days")
                .data("instructor", "B")
                .data("selectedInstructorName", "begins with")
                .data("instructorName", "")
                .data("search_btn_search", "Search")
                .post();
        return ResultsParser.parse(results);
    }

    private Connection newSession() {
        return Jsoup.newSession()
                .userAgent("Mozilla/5.0 (compatible; class-seat-checker)")
                .timeout(40000)
                .maxBodySize(0); // no limit, some subjects have really long pages
    }

    private String getSessionKey(String term) {
        return term + " " + Thread.currentThread().getName();
    }

    private Connection getSession(String term) throws IOException {
        String key = getSessionKey(term);
        if (sessions.containsKey(key)) {
            return sessions.get(key);
        }

        Connection fresh = newSession();
        Document firstPage = fresh.newRequest(SITE + "search.jsp").get();
        Map<String, String> terms = readDropdown(firstPage, "term_value");
        if (!terms.containsKey(term)) {
            throw new IOException("That term isn't offered anymore.");
        }

        Document searchPage = fresh.newRequest(SITE + "CFSearchToolController")
                .data("selectedInstName", "Brooklyn College | ")
                .data("inst_selection", "BKL01")
                .data("selectedTermName", terms.get(term))
                .data("term_value", term)
                .data("next_btn", "Next")
                .post();
        subjectsByTerm.put(term, readDropdown(searchPage, "subject_name"));
        // it's empty if cuny hasn't posted the classes yet, so look again next time
        if (!subjectsByTerm.get(term).isEmpty()) {
            sessions.put(key, fresh);
        }
        return fresh;
    }

    private Map<String, String> readDropdown(Document page, String dropdownName) throws IOException {
        // LinkedHashMap keeps them in the same order as the site
        Map<String, String> options = new LinkedHashMap<>();
        Element dropdown = page.selectFirst("select[name=" + dropdownName + "]");
        if (dropdown == null) {
            throw new IOException("The class search page looks different than usual.");
        }
        for (Element option : dropdown.select("option")) {
            String code = option.attr("value").trim();
            if (!code.isEmpty()) {
                options.put(code, option.ownText().trim());
            }
        }
        return options;
    }
}
