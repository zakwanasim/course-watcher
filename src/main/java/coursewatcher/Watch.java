package coursewatcher;

// a class the user wants alerts for, and what its status was last time we checked
public class Watch {
    private String term;
    private String subject;
    private String classNumber;
    private String name;
    private Status lastStatus;

    public Watch(String term, String subject, String classNumber, String name, Status lastStatus) {
        this.term = term;
        this.subject = subject;
        this.classNumber = classNumber;
        this.name = name;
        this.lastStatus = lastStatus;
    }

    public String getTerm() {
        return term;
    }

    public String getSubject() {
        return subject;
    }

    public String getClassNumber() {
        return classNumber;
    }

    public String getName() {
        return name;
    }

    public Status getLastStatus() {
        return lastStatus;
    }
}
