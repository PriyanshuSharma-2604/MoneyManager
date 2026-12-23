package app.moneymanager.offline;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Suggestions waiting for the user, kept in the app's private storage. Only the amount, direction,
 * date and payee are stored, never the message, account digits, balance or reference number.
 */
final class Pending {
    private static final int LIMIT = 500, SEEN = 30;

    private Pending() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("sms", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).getBoolean("on", false);
    }

    static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).commit();
    }

    static synchronized JSONArray all(Context c) {
        return read(c, "items");
    }

    /** Returns the new suggestion's id, or 0 if this exact message was already handled. */
    static synchronized int add(Context c, SmsParser.Result r, int fingerprint) {
        JSONArray seen = read(c, "seen"), items = read(c, "items");
        for (int i = 0; i < seen.length(); i++) if (seen.optInt(i) == fingerprint) return 0;
        seen.put(fingerprint);
        while (seen.length() > SEEN) seen.remove(0);
        int id = prefs(c).getInt("next", 1);
        try {
            items.put(new JSONObject().put("id", id).put("t", r.credit ? "i" : "e")
                    .put("a", Double.parseDouble(r.amount)).put("d", r.date.toString()).put("n", r.note));
        } catch (JSONException e) {
            return 0;
        }
        while (items.length() > LIMIT) items.remove(0);
        // commit, not apply: the process may be stopped as soon as the receiver returns.
        prefs(c).edit().putString("items", items.toString()).putString("seen", seen.toString())
                .putInt("next", id + 1).commit();
        return id;
    }

    static synchronized void remove(Context c, int id) {
        JSONArray items = read(c, "items"), keep = new JSONArray();
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o != null && o.optInt("id") != id) keep.put(o);
        }
        prefs(c).edit().putString("items", keep.toString()).commit();
    }

    private static JSONArray read(Context c, String key) {
        try {
            return new JSONArray(prefs(c).getString(key, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}
