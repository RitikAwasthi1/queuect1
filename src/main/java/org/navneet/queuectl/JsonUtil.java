package org.navneet.queuectl;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal parser for flat JSON objects of the form:
 *   {"id":"job1","command":"echo hi","max_retries":3}
 *
 * All values are returned as raw strings (numbers included) since callers
 * know which fields they expect to be numeric and can parse accordingly.
 * This is intentionally small and dependency-free: the CLI only ever needs
 * to read a handful of known top-level string/number fields.
 */
public class JsonUtil {

    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> result = new LinkedHashMap<>();

        if (json == null) {
            throw new IllegalArgumentException("payload was empty");
        }

        String s = json.trim();
        if (!s.startsWith("{") || !s.endsWith("}")) {
            throw new IllegalArgumentException(
                    "expected a JSON object, e.g. {\"command\":\"echo hi\"}");
        }
        s = s.substring(1, s.length() - 1);

        int i = 0;
        int n = s.length();

        while (i < n) {
            while (i < n && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) i++;
            if (i >= n) break;

            if (s.charAt(i) != '"') {
                throw new IllegalArgumentException("expected a quoted key near position " + i);
            }

            int[] cursor = new int[1];
            String key = readQuotedString(s, i, cursor);
            i = cursor[0];

            while (i < n && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= n || s.charAt(i) != ':') {
                throw new IllegalArgumentException("expected ':' after key '" + key + "'");
            }
            i++;
            while (i < n && Character.isWhitespace(s.charAt(i))) i++;

            String value;
            if (i < n && s.charAt(i) == '"') {
                value = readQuotedString(s, i, cursor);
                i = cursor[0];
            } else {
                int start = i;
                while (i < n && s.charAt(i) != ',' && s.charAt(i) != '}') i++;
                value = s.substring(start, i).trim();
            }

            result.put(key, value);
        }

        return result;
    }

    private static String readQuotedString(String s, int start, int[] endIndexOut) {
        if (s.charAt(start) != '"') {
            throw new IllegalArgumentException("expected opening quote near position " + start);
        }

        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        int n = s.length();

        while (i < n) {
            char c = s.charAt(i);

            if (c == '\\' && i + 1 < n) {
                char next = s.charAt(i + 1);
                switch (next) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case '/' -> sb.append('/');
                    default -> sb.append(next);
                }
                i += 2;
            } else if (c == '"') {
                endIndexOut[0] = i + 1;
                return sb.toString();
            } else {
                sb.append(c);
                i++;
            }
        }

        throw new IllegalArgumentException("unterminated string starting near position " + start);
    }
}
