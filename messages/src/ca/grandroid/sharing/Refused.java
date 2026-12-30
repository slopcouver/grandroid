package ca.grandroid.sharing;

import java.util.Map;

/** An answer that is not yes: a status, one word for the page, and what it needs to know. */
final class Refused extends Exception {
    final int status;
    final Map<String, Object> body;

    Refused(int status, String word, Object... more) {
        super(status + " " + word, null, false, false);
        this.status = status;
        body = Json.map(more);
        body.put("error", word);
    }
}
