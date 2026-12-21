package triage;
import java.time.Instant;

/** One log line: time,user,ip,action,outcome */
public record Event(Instant time, String user, String ip, String action, String outcome) {
    public static Event parse(String line) {
        String[] p = line.split(",");
        if (p.length != 5) throw new IllegalArgumentException("Bad line: " + line);
        return new Event(Instant.parse(p[0].trim()), p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim());
    }
    public boolean isFailedLogin() { return action.equals("LOGIN") && outcome.equals("FAIL"); }
}
