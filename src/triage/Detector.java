package triage;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/** Rule-based detection: group events by IP, then scan with a sliding window. */
public class Detector {
    static final int FAIL_LIMIT = 5;
    static final int SPRAY_USERS = 3;
    static final Duration WINDOW = Duration.ofMinutes(5);

    public List<Alert> detect(List<Event> events) {
        Map<String, List<Event>> byIp = events.stream()
                .sorted(Comparator.comparing(Event::time))
                .collect(Collectors.groupingBy(Event::ip, LinkedHashMap::new, Collectors.toList()));
        List<Alert> alerts = new ArrayList<>();
        byIp.forEach((ip, list) -> {
            bruteForce(ip, list).ifPresent(alerts::add);
            passwordSpray(ip, list).ifPresent(alerts::add);
        });
        alerts.sort(Comparator.comparing(Alert::severity));
        return alerts;
    }

    private Optional<Alert> bruteForce(String ip, List<Event> list) {
        Deque<Event> fails = new ArrayDeque<>();
        boolean attacked = false;
        for (Event e : list) {
            while (!fails.isEmpty()
                    && Duration.between(fails.peekFirst().time(), e.time()).compareTo(WINDOW) > 0) {
                fails.pollFirst();
            }
            if (e.isFailedLogin()) {
                fails.addLast(e);
                if (fails.size() >= FAIL_LIMIT) attacked = true;
            } else if (e.action().equals("LOGIN") && fails.size() >= FAIL_LIMIT) {
                return Optional.of(new Alert(Alert.Severity.CRITICAL, "Brute force succeeded", ip,
                        "Successful login for " + e.user() + " after " + fails.size() + " failures", ""));
            }
        }
        return attacked
                ? Optional.of(new Alert(Alert.Severity.HIGH, "Brute force attempt", ip,
                        FAIL_LIMIT + " or more failed logins within 5 minutes", ""))
                : Optional.empty();
    }

    private Optional<Alert> passwordSpray(String ip, List<Event> list) {
        Set<String> users = list.stream().filter(Event::isFailedLogin)
                .map(Event::user).collect(Collectors.toCollection(TreeSet::new));
        return users.size() >= SPRAY_USERS
                ? Optional.of(new Alert(Alert.Severity.MEDIUM, "Password spray", ip,
                        "Failed logins against users " + users, ""))
                : Optional.empty();
    }
}
