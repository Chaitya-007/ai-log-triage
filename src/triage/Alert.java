package triage;

public record Alert(Severity severity, String rule, String ip, String detail, String summary) {
    public enum Severity { CRITICAL, HIGH, MEDIUM }

    public Alert withSummary(String text) { return new Alert(severity, rule, ip, detail, text); }

    public String toJson() {
        return "{\"severity\":\"" + severity + "\",\"rule\":\"" + Json.escape(rule)
             + "\",\"ip\":\"" + Json.escape(ip) + "\",\"detail\":\"" + Json.escape(detail)
             + "\",\"summary\":\"" + Json.escape(summary) + "\"}";
    }
}
