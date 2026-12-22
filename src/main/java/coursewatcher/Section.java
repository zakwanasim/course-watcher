package coursewatcher;

// one section of a class, like CISC 3130 with a certain professor and time
public class Section {
    private String classNumber;
    private String course;
    private String title;
    private String section;
    private String times;
    private String professor;
    private Status status;
    private String link; // the page with the seat numbers

    public Section(String classNumber, String course, String title, String section,
                   String times, String professor, Status status, String link) {
        this.classNumber = classNumber;
        this.course = course;
        this.title = title;
        this.section = section;
        this.times = times;
        this.professor = professor;
        this.status = status;
        this.link = link;
    }

    public String getClassNumber() {
        return classNumber;
    }

    public String getCourse() {
        return course;
    }

    public String getTitle() {
        return title;
    }

    public String getSection() {
        return section;
    }

    public String getTimes() {
        return times;
    }

    public String getProfessor() {
        return professor;
    }

    public Status getStatus() {
        return status;
    }

    public String getLink() {
        return link;
    }

    // true if every word in the search is somewhere in this section
    public boolean matches(String searchText) {
        String everything = classNumber + " " + course + " " + title + " " + section + " " + times + " " + professor;
        everything = everything.toLowerCase();

        String[] words = searchText.toLowerCase().trim().split(" +");
        for (String word : words) {
            if (!everything.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
