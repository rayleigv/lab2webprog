package lab2;

import com.fastcgi.FCGIInterface;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * FastCGI server: checks whether point (x, y) lies inside the area for radius R.
 * Apache forwards requests to this process; the process stays alive and
 * handles requests one after another in the while-loop below.
 *
 * API (GET only):
 *   /fcgi-bin/server.jar               -> returns all saved results
 *   /fcgi-bin/server.jar?x=..&y=..&r=..  -> checks the point, saves it, returns all saved results
 * Response: {"results":[{...}, {...}]}  (oldest first)   or   {"error":"..."}
 */
public class Main {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    // All previous results, kept in memory between requests.
    // This works because a FastCGI process is started once and keeps running
    // (with plain CGI a new process would start for every request and the list would be lost).
    // Each element is one result already converted to JSON.
    // No synchronization is needed: FCGIaccept() handles requests one at a time.
    private static final List<String> results = new ArrayList<>();

    public static void main(String[] args) {
        FCGIInterface fcgi = new FCGIInterface();

        // FCGIaccept() blocks until Apache sends the next request.
        // Returns a negative number when the server should stop.
        while (fcgi.FCGIaccept() >= 0) {
            long start = System.nanoTime();
            try {
                handleRequest(start);
            } catch (Exception e) {
                // Never let one bad request kill the whole server
                sendError(500, "Internal Server Error", "Внутренняя ошибка сервера.");
            }
        }
    }

    private static void handleRequest(long start) {
        // Request data comes as CGI-style variables (REQUEST_METHOD, QUERY_STRING, ...)
        String method = FCGIInterface.request.params.getProperty("REQUEST_METHOD", "");
        if (!"GET".equalsIgnoreCase(method)) {
            sendError(405, "Method Not Allowed", "Разрешён только метод GET.");
            return;
        }

        String query = FCGIInterface.request.params.getProperty("QUERY_STRING", "");

        // No parameters at all: the page is just asking for the saved results (on page load)
        if (query.isEmpty()) {
            sendResponse(200, "OK", resultsJson());
            return;
        }

        Map<String, List<String>> params = QueryParser.parse(query);

        // 1. Validate input (never trust the client: JS checks can be bypassed)
        Validator.Result result = Validator.validate(params);
        if (!result.isValid()) {
            sendError(400, "Bad Request", result.error());
            return;
        }
        BigDecimal x = result.x();
        BigDecimal y = result.y();
        BigDecimal r = result.r();

        // 2. Check the hit
        boolean hit = AreaChecker.isHit(x, y, r);

        // 3. Time data
        String currentTime = ZonedDateTime.now(ZONE).format(TIME_FORMAT);
        long executionMicros = (System.nanoTime() - start) / 1000;

        // 4. Build JSON for this result (values are validated numbers, so no escaping is needed)
        String json = "{"
                + "\"x\":\"" + x.toPlainString() + "\","
                + "\"y\":\"" + y.toPlainString() + "\","
                + "\"r\":\"" + r.toPlainString() + "\","
                + "\"hit\":" + hit + ","
                + "\"currentTime\":\"" + currentTime + "\","
                + "\"executionTime\":\"" + executionMicros + "\""
                + "}";

        // 5. Save it and send back the whole list
        results.add(json);
        sendResponse(200, "OK", resultsJson());
    }

    /** {"results":[ ...all saved results... ]} */
    private static String resultsJson() {
        return "{\"results\":[" + String.join(",", results) + "]}";
    }

    private static void sendError(int code, String reason, String message) {
        String json = "{\"error\":\"" + escapeJson(message) + "\"}";
        sendResponse(code, reason, json);
    }

    /**
     * Writes a full HTTP response to stdout.
     * The config uses "-nph" (non-parsed headers), so Apache passes our output
     * to the browser as-is: we must write the status line ourselves.
     */
    private static void sendResponse(int code, String reason, String body) {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String response = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: application/json; charset=UTF-8\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Cache-Control: no-store\r\n"          // the browser must always ask the server again
                + "\r\n"
                + body;
        // System.out is redirected to the web server by FCGIInterface
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        System.out.write(bytes, 0, bytes.length);
        System.out.flush();
    }

    private static String escapeJson(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        return sb.toString();
    }
}
