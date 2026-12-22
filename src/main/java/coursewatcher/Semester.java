package coursewatcher;

import java.time.LocalDate;
import java.util.Map;

// figures out which semester people are signing up for, so it never has to be changed by hand
public class Semester {

    // uses the same names as cuny's site, like "2027 Spring Term"
    public static String getName(LocalDate date) {
        int month = date.getMonthValue();
        if (month <= 3) {
            return date.getYear() + " Spring Term";
        } else if (month <= 9) {
            return date.getYear() + " Fall Term";
        }
        // from october on, people are signing up for next spring
        return (date.getYear() + 1) + " Spring Term";
    }

    // finds the code for that semester, or "" if cuny hasn't added it yet
    public static String findCode(Map<String, String> terms, LocalDate date) {
        String name = getName(date);
        for (String code : terms.keySet()) {
            if (terms.get(code).equals(name)) {
                return code;
            }
        }
        return "";
    }
}
