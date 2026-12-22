package coursewatcher;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TableModelEvent;

// the window. anything that uses the internet runs on a background thread so the
// window doesn't freeze, and invokeLater is used to get back to the window's thread after
public class MainWindow extends JFrame {
    public static final File SHOW_FILE = new File("course-watcher.show");
    private static final int CHECK_MINUTES = 5;
    private static final int RETRY_MINUTES = 2;
    private static final int SEATS_AT_ONCE = 4;
    private static final String DEFAULT_SUBJECT = "CMIS"; // computer science

    private ClassSearch search;
    private WatchStore store;
    private Watcher watcher;
    private DesktopNotifier popups; // null if this computer can't show pop-ups
    // these are separate so loading a list never has to wait for a check to finish
    private ExecutorService listThread = Executors.newSingleThreadExecutor();
    private ScheduledExecutorService checkThread = Executors.newSingleThreadScheduledExecutor();
    private ExecutorService seatThreads = Executors.newFixedThreadPool(SEATS_AT_ONCE);

    private JComboBox<String> termBox = new JComboBox<>();
    private JComboBox<String> subjectBox = new JComboBox<>();
    private JTextField searchField = new JTextField(22);
    private JTabbedPane tabs = new JTabbedPane();
    private JLabel message = new JLabel("Loading...");
    private JButton checkButton = new JButton("Check now");
    private JCheckBox startupBox = new JCheckBox("Start when my PC turns on");
    private Startup startup = new Startup(Startup.getWindowsFolder());
    private ClassTable resultsTable;
    private ClassTable watchingTable;

    // the codes line up with the names in the dropdowns
    private List<String> termCodes = new ArrayList<>();
    private List<String> subjectCodes = new ArrayList<>();

    private List<Section> allSections = new ArrayList<>();
    private Map<String, List<Section>> savedSections = new HashMap<>(); // lists we already loaded
    private List<Section> shownSections = new ArrayList<>(); // same order as the rows in the table
    private List<Watch> watches = new ArrayList<>();
    private Map<String, Seats> seats = new HashMap<>(); // the key is the term and class number
    private String currentTerm = "";
    private String currentSubject = "";
    private Set<String> seatsLoading = new HashSet<>();
    private Set<String> seatsDone = new HashSet<>(); // gets cleared every refresh so they load again
    private Map<String, List<Section>> watchedSections = new HashMap<>(); // the key is the term
    private boolean firstCheck = true;
    private boolean loadFailed = false; // true if the class list didn't load
    private LocalDate termsLoaded = LocalDate.now(); // the day we last got the list of semesters
    private int minutesUntilCheck = 0; // only used by the check thread
    private boolean updating = false; // true while the code is changing things, not the user
    private boolean explainedClosing = false;

    public MainWindow(ClassSearch search, WatchStore store, List<Notifier> notifiers,
                      DesktopNotifier popups, Image icon) {
        this.search = search;
        this.store = store;
        this.popups = popups;
        this.watcher = new Watcher(search, store, notifiers);

        String[] resultColumns = {"Watch", "Status", "Seats", "Waitlist", "Course", "Title", "Section",
                "Days and times", "Professor"};
        int[] resultWidths = {60, 75, 65, 65, 85, 190, 130, 210, 140};
        resultsTable = new ClassTable(resultColumns, resultWidths);

        String[] watchColumns = {"Watch", "Status", "Seats", "Waitlist", "Class", "Number"};
        int[] watchWidths = {60, 75, 65, 65, 500, 80};
        watchingTable = new ClassTable(watchColumns, watchWidths);

        setTitle("Course Watcher");
        setIconImage(icon);
        addEverything();
        addListeners();
        setSize(1100, 640);
        setLocationRelativeTo(null); // center of the screen
    }

    private void addEverything() {
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Course number, title or professor");
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 10));
        top.add(termBox);
        top.add(subjectBox);
        top.add(searchField);

        JPanel findTab = new JPanel(new BorderLayout());
        findTab.add(top, BorderLayout.NORTH);
        findTab.add(new JScrollPane(resultsTable), BorderLayout.CENTER);
        tabs.addTab("Find a class", findTab);
        JLabel hint = new JLabel("Double click a class to see its seat history.");
        hint.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
        JPanel watchingTab = new JPanel(new BorderLayout());
        watchingTab.add(hint, BorderLayout.NORTH);
        watchingTab.add(new JScrollPane(watchingTable), BorderLayout.CENTER);
        tabs.addTab("Watching (0)", watchingTab);

        JButton cunyfirstButton = new JButton("Open CUNYfirst");
        cunyfirstButton.addActionListener(e -> openCunyfirst());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        startupBox.setSelected(startup.isOn());
        startupBox.setVisible(startup.isSupported());
        buttons.add(startupBox);
        buttons.add(checkButton);
        buttons.add(cunyfirstButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(10, 4, 0, 0));
        bottom.add(message, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBorder(BorderFactory.createEmptyBorder(8, 12, 12, 12));
        main.add(tabs, BorderLayout.CENTER);
        main.add(bottom, BorderLayout.SOUTH);
        setContentPane(main);
    }

    private void addListeners() {
        checkButton.addActionListener(e -> checkNow());
        startupBox.addActionListener(e -> changeStartup());

        termBox.addActionListener(e -> {
            if (!updating) {
                loadSubjects();
            }
        });
        subjectBox.addActionListener(e -> {
            if (!updating) {
                loadSections();
            }
        });

        // update the table every time the search text changes
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                showSections();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                showSections();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                showSections();
            }
        });

        // these run when a checkbox is clicked
        resultsTable.getModel().addTableModelListener(e -> {
            if (!updating && e.getType() == TableModelEvent.UPDATE) {
                int row = e.getFirstRow();
                Section section = shownSections.get(row);
                boolean checked = (boolean) resultsTable.getModel().getValueAt(row, 0);
                if (checked) {
                    startWatching(section);
                } else {
                    stopWatching(currentTerm, section.getClassNumber());
                }
            }
        });
        watchingTable.getModel().addTableModelListener(e -> {
            if (!updating && e.getType() == TableModelEvent.UPDATE) {
                Watch watch = watches.get(e.getFirstRow());
                stopWatching(watch.getTerm(), watch.getClassNumber());
            }
        });

        watchingTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = watchingTable.rowAtPoint(e.getPoint());
                int column = watchingTable.columnAtPoint(e.getPoint());
                if (e.getClickCount() == 2 && row != -1 && column != 0) { // column 0 is the checkbox
                    showHistory(watches.get(row));
                }
            }
        });

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeWindow();
            }
        });
    }

    // called once when the app opens
    public void start() {
        loadWatches();
        loadTerms();
        new Timer(300, e -> loadMoreSeats()).start();
        SHOW_FILE.delete(); // in case there's an old one
        new Timer(500, e -> openIfAsked()).start();
        // wait a bit first so the class list can load before the first check
        checkThread.scheduleWithFixedDelay(() -> everyMinute(), 5, 60, TimeUnit.SECONDS);
    }

    private void everyMinute() {
        SwingUtilities.invokeLater(() -> {
            if (loadFailed) {
                loadList();
            } else if (!termsLoaded.equals(LocalDate.now()) && !isVisible()) {
                // look for new semesters once a day, but not while they're using it
                loadTerms();
            }
        });

        minutesUntilCheck--;
        if (minutesUntilCheck <= 0) {
            check();
        }
    }

    // picks up from whichever part didn't load
    private void loadList() {
        loadFailed = false;
        if (termCodes.isEmpty()) {
            loadTerms();
        } else if (subjectCodes.isEmpty()) {
            loadSubjects();
        } else {
            loadSections();
        }
    }

    private void loadTerms() {
        setBoxesEnabled(false);
        listThread.execute(() -> {
            try {
                Map<String, String> terms = search.getTerms();
                SwingUtilities.invokeLater(() -> {
                    termsLoaded = LocalDate.now();
                    removeOldWatches(terms);
                    fillBox(termBox, termCodes, terms, Semester.findCode(terms, LocalDate.now()));
                    loadSubjects();
                });
            } catch (Exception e) {
                showLoadError(e);
            }
        });
    }

    private void removeOldWatches(Map<String, String> terms) {
        try {
            store.removeOldTerms(terms.keySet());
        } catch (SQLException e) {
            showError(e);
        }
        loadWatches();
    }

    private void loadSubjects() {
        String term = termCodes.get(termBox.getSelectedIndex());
        // stay on the same subject if they only changed the term
        String oldSubject = currentSubject.isEmpty() ? DEFAULT_SUBJECT : currentSubject;
        // empty it so the old term's subjects can't get used by accident
        fillBox(subjectBox, subjectCodes, new HashMap<>(), "");
        allSections = new ArrayList<>();
        showSections();
        message.setText("Loading subjects...");
        setBoxesEnabled(false);

        listThread.execute(() -> {
            try {
                Map<String, String> subjects = search.getSubjects(term);
                SwingUtilities.invokeLater(() -> {
                    fillBox(subjectBox, subjectCodes, subjects, oldSubject);
                    if (subjects.isEmpty()) {
                        currentTerm = term;
                        currentSubject = "";
                        setBoxesEnabled(true);
                        message.setText("CUNY hasn't posted any classes for that semester yet.");
                    } else {
                        loadSections();
                    }
                });
            } catch (Exception e) {
                showLoadError(e);
            }
        });
    }

    private void loadSections() {
        String term = termCodes.get(termBox.getSelectedIndex());
        String subject = subjectCodes.get(subjectBox.getSelectedIndex());
        currentTerm = term;
        currentSubject = subject;

        // if they already looked at this one, show it right away
        if (savedSections.containsKey(term + " " + subject)) {
            useSections(term, subject, savedSections.get(term + " " + subject));
            return;
        }

        // clear the old list so it's obvious the new one is still loading
        allSections = new ArrayList<>();
        showSections();
        message.setText("Loading " + subjectBox.getSelectedItem() + "... CUNY takes a few seconds the first time.");
        setBoxesEnabled(false);

        listThread.execute(() -> {
            try {
                List<Section> sections = search.search(term, subject);
                SwingUtilities.invokeLater(() -> {
                    useSections(term, subject, sections);
                });
            } catch (Exception e) {
                showLoadError(e);
            }
        });
    }

    private void useSections(String term, String subject, List<Section> sections) {
        savedSections.put(term + " " + subject, sections);
        allSections = sections;
        showSections();
        setBoxesEnabled(true);
        if (sections.isEmpty()) {
            message.setText("There are no undergrad classes for that subject this semester.");
        } else {
            message.setText("Check the Watch box next to a class to get an alert when a seat opens.");
        }
    }

    // gets the newest statuses without making the user wait
    private void refreshSections() {
        if (currentSubject.isEmpty() || !isVisible()) {
            return;
        }
        String term = currentTerm;
        String subject = currentSubject;
        listThread.execute(() -> {
            try {
                List<Section> sections = search.search(term, subject);
                SwingUtilities.invokeLater(() -> {
                    // they might have picked a different subject while it was loading
                    savedSections.put(term + " " + subject, sections);
                    if (term.equals(currentTerm) && subject.equals(currentSubject)) {
                        allSections = sections;
                        showSections();
                    }
                });
            } catch (Exception e) {
                System.out.println("Couldn't refresh the list: " + e.getMessage());
            }
        });
    }

    // fills the results table with the classes that match the search box
    private void showSections() {
        updating = true;
        resultsTable.clear();
        shownSections.clear();
        for (Section section : allSections) {
            if (section.matches(searchField.getText())) {
                shownSections.add(section);
                resultsTable.addRow(new Object[] {isWatched(currentTerm, section.getClassNumber()), section.getStatus(),
                        getSeatsText(currentTerm, section.getClassNumber()),
                        getWaitlistText(currentTerm, section.getClassNumber()),
                        section.getCourse(), section.getTitle(),
                        section.getSection(), section.getTimes(), section.getProfessor()});
            }
        }
        updating = false;
    }

    // shows dots until the seats for that class are loaded
    private String getSeatsText(String term, String classNumber) {
        Seats found = seats.get(term + " " + classNumber);
        if (found == null) {
            return "...";
        }
        return found.getSeatsText();
    }

    private String getWaitlistText(String term, String classNumber) {
        Seats found = seats.get(term + " " + classNumber);
        if (found == null) {
            return "...";
        }
        return found.getWaitlistText();
    }

    // runs a few times a second and loads seats for watched classes and the rows you can see
    private void loadMoreSeats() {
        // watched ones load even if the window is closed, so the history keeps going
        for (String term : watchedSections.keySet()) {
            for (Section section : watchedSections.get(term)) {
                loadSeats(term, section);
            }
        }

        if (!isVisible()) {
            return;
        }
        Rectangle area = resultsTable.getVisibleRect();
        area.height = area.height * 2; // also do the next page so it's ready when they scroll
        for (int i = 0; i < shownSections.size(); i++) {
            if (area.intersects(resultsTable.getCellRect(i, 0, true))) {
                loadSeats(currentTerm, shownSections.get(i));
            }
        }
    }

    private void loadSeats(String term, Section section) {
        String key = term + " " + section.getClassNumber();
        if (seatsLoading.size() >= SEATS_AT_ONCE || seatsLoading.contains(key) || seatsDone.contains(key)) {
            return;
        }
        seatsLoading.add(key);

        seatThreads.execute(() -> {
            try {
                Seats found = search.getSeats(term, section);
                SwingUtilities.invokeLater(() -> {
                    seats.put(key, found);
                    saveHistory(term, section.getClassNumber());
                    updateTables();
                });
            } catch (Exception e) {
                System.out.println("Couldn't load seats: " + e.getMessage());
            }
            // even if it didn't work, wait for the next refresh to try again
            SwingUtilities.invokeLater(() -> {
                seatsLoading.remove(key);
                seatsDone.add(key);
            });
        });
    }

    private void saveHistory(String term, String classNumber) {
        Seats latest = seats.get(term + " " + classNumber);
        if (latest == null || !isWatched(term, classNumber)) {
            return;
        }
        try {
            store.addHistory(term, classNumber, new SeatRecord(LocalDateTime.now(), latest));
        } catch (SQLException e) {
            System.out.println("Couldn't save the seat history: " + e.getMessage());
        }
    }

    private void showHistory(Watch watch) {
        try {
            List<SeatRecord> history = store.getHistory(watch.getTerm(), watch.getClassNumber());
            if (history.isEmpty()) {
                message.setText("No history for that class yet. Try again in a minute.");
                return;
            }
            new HistoryWindow(this, watch, history).setVisible(true);
        } catch (SQLException e) {
            showError(e);
        }
    }

    private boolean isWatched(String term, String classNumber) {
        for (Watch watch : watches) {
            if (watch.getTerm().equals(term) && watch.getClassNumber().equals(classNumber)) {
                return true;
            }
        }
        return false;
    }

    private void startWatching(Section section) {
        String name = section.getCourse() + " " + section.getSection() + ", " + section.getTimes();
        Watch watch = new Watch(currentTerm, currentSubject, section.getClassNumber(), name, section.getStatus());
        if (section.getStatus() == Status.OPEN) {
            message.setText(section.getCourse() + " is open right now, so you can enroll. You'll get an alert if it fills up and reopens.");
        } else {
            message.setText("Watching " + section.getCourse() + ". You'll get an alert when a seat opens.");
        }

        try {
            store.add(watch);
        } catch (SQLException e) {
            showError(e);
        }
        loadWatches();
        saveHistory(watch.getTerm(), watch.getClassNumber());
    }

    private void stopWatching(String term, String classNumber) {
        message.setText("Stopped watching class " + classNumber + ".");
        try {
            store.remove(term, classNumber);
        } catch (SQLException e) {
            showError(e);
        }
        loadWatches();
    }

    private void loadWatches() {
        try {
            watches = store.getAll();
        } catch (SQLException e) {
            showError(e);
        }
        updateTables();
    }

    private void updateTables() {
        updating = true;
        watchingTable.clear();
        for (Watch watch : watches) {
            watchingTable.addRow(new Object[] {true, watch.getLastStatus(),
                    getSeatsText(watch.getTerm(), watch.getClassNumber()),
                    getWaitlistText(watch.getTerm(), watch.getClassNumber()),
                    watch.getName(), watch.getClassNumber()});
        }
        // only change these columns so the table doesn't scroll back to the top
        for (int i = 0; i < shownSections.size(); i++) {
            Section section = shownSections.get(i);
            resultsTable.getModel().setValueAt(isWatched(currentTerm, section.getClassNumber()), i, 0);
            resultsTable.getModel().setValueAt(getSeatsText(currentTerm, section.getClassNumber()), i, 2);
            resultsTable.getModel().setValueAt(getWaitlistText(currentTerm, section.getClassNumber()), i, 3);
        }
        updating = false;
        tabs.setTitleAt(1, "Watching (" + watches.size() + ")");
    }

    private void checkNow() {
        if (loadFailed) {
            loadList();
        }
        // turn the button off for a minute so nobody can spam cuny's site
        checkButton.setEnabled(false);
        message.setText("Checking...");
        checkThread.execute(() -> check());
        checkThread.schedule(() -> SwingUtilities.invokeLater(() -> checkButton.setEnabled(true)), 1, TimeUnit.MINUTES);
    }

    // runs in the background
    private void check() {
        minutesUntilCheck = CHECK_MINUTES;
        try {
            Set<String> checked = new HashSet<>();
            for (Watch watch : store.getAll()) {
                checked.add(watch.getClassNumber());
            }
            Map<String, List<Section>> found = watcher.checkAll();
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"));
            SwingUtilities.invokeLater(() -> {
                watchedSections = found;
                loadWatches();
                // everything was just loaded if the app only opened a second ago
                if (!firstCheck) {
                    seatsDone.clear();
                    savedSections.clear();
                    refreshSections();
                }
                firstCheck = false;
                String missing = findMissing(checked);
                if (missing.isEmpty()) {
                    message.setText("Updated at " + time + ". Updates by itself every " + CHECK_MINUTES + " minutes.");
                } else {
                    message.setText(missing + " isn't on CUNY's list anymore. It might be canceled.");
                }
            });
        } catch (Exception e) {
            // has to be caught or java stops running the timer
            minutesUntilCheck = RETRY_MINUTES;
            System.out.println(e);
            SwingUtilities.invokeLater(() -> {
                firstCheck = false;
                loadWatches();
                message.setText("Couldn't check everything. It will try again in " + RETRY_MINUTES + " minutes.");
            });
        }
    }

    // the name of a watched class that wasn't in the search results, or "" if they were all there
    private String findMissing(Set<String> checked) {
        for (Watch watch : watches) {
            boolean found = false;
            if (watchedSections.containsKey(watch.getTerm())) {
                for (Section section : watchedSections.get(watch.getTerm())) {
                    if (section.getClassNumber().equals(watch.getClassNumber())) {
                        found = true;
                    }
                }
            }
            if (!found && checked.contains(watch.getClassNumber())) {
                return watch.getName();
            }
        }
        return "";
    }

    private void fillBox(JComboBox<String> box, List<String> codes, Map<String, String> options, String selectedCode) {
        updating = true;
        box.removeAllItems();
        codes.clear();
        for (String code : options.keySet()) {
            codes.add(code);
            box.addItem(options.get(code));
        }
        if (codes.contains(selectedCode)) {
            box.setSelectedIndex(codes.indexOf(selectedCode));
        }
        updating = false;
    }

    private void setBoxesEnabled(boolean enabled) {
        termBox.setEnabled(enabled);
        subjectBox.setEnabled(enabled);
    }

    private void showLoadError(Exception e) {
        System.out.println(e);
        SwingUtilities.invokeLater(() -> {
            message.setText("Couldn't load the classes. Trying again in a minute.");
            loadFailed = true;
            setBoxesEnabled(true);
        });
    }

    private void showError(Exception e) {
        System.out.println(e);
        SwingUtilities.invokeLater(() -> {
            message.setText("Something went wrong. Close the app and open it again.");
            setBoxesEnabled(true);
        });
    }

    private void openCunyfirst() {
        try {
            Desktop.getDesktop().browse(URI.create("https://home.cunyfirst.cuny.edu/"));
        } catch (IOException e) {
            message.setText("Couldn't open your browser. Go to home.cunyfirst.cuny.edu");
        }
    }

    private void changeStartup() {
        try {
            if (startupBox.isSelected()) {
                startup.turnOn();
                message.setText("Course Watcher will start by the clock when you turn on your PC.");
            } else {
                startup.turnOff();
                message.setText("Course Watcher won't start by itself anymore.");
            }
        } catch (IOException e) {
            startupBox.setSelected(startup.isOn());
            message.setText("Couldn't change that setting.");
        }
    }

    // opens the window if someone double clicked the icon while this was already running
    private void openIfAsked() {
        if (SHOW_FILE.exists()) {
            SHOW_FILE.delete();
            reopen();
        }
    }

    public void reopen() {
        setVisible(true);
        setExtendedState(getExtendedState() & ~ICONIFIED); // un-minimize it but keep it maximized if it was
        // windows only puts it in front of everything if we do this
        setAlwaysOnTop(true);
        toFront();
        setAlwaysOnTop(false);
        refreshSections(); // the list doesn't refresh while the window is hidden
    }

    // keeps running by the clock if there's something to watch, otherwise it just quits
    private void closeWindow() {
        if (watches.isEmpty() || popups == null) {
            System.exit(0);
        }
        if (!explainedClosing) {
            popups.send("Still watching your classes", "Right click the icon by the clock to quit.");
            explainedClosing = true;
        }
        setVisible(false);
    }
}
