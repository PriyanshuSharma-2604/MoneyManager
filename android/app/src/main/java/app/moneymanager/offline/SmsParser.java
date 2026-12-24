package app.moneymanager.offline;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a bank SMS into an amount, a direction and a date, or null if it isn't a completed
 * transaction. Pure text in, plain values out: nothing here stores, logs or sends anything.
 * When in doubt it returns null, because a missed suggestion is better than a wrong one.
 */
final class SmsParser {
    static final class Result {
        final boolean credit;
        final String amount;
        final LocalDate date;
        final String note;

        Result(boolean credit, String amount, LocalDate date, String note) {
            this.credit = credit;
            this.amount = amount;
            this.date = date;
            this.note = note;
        }
    }

    private static Pattern p(String s) {
        return Pattern.compile(s, Pattern.CASE_INSENSITIVE);
    }

    /* Registered Indian sender names look like VM-SBIUPI-S. Ordinary phone numbers never match,
       and neither does the -P suffix, which marks promotions. */
    private static final Pattern SENDER =
            p("(?:[A-Z]{2}-)?([A-Z]*SBI[A-Z]*|SBYONO|UNIONB[A-Z]*|UBOI[A-Z]*|HSBC[A-Z]*)(?:-[STG])?");

    private static final Pattern SECRET = p(
            "\\bOTP\\b|one[- ]?time|password|passcode|verification code|\\bCVV\\b|\\bM?PIN\\b");

    /* Banks end many messages with a warning such as "Never share OTP/PIN/CVV". The warning isn't a
       code, so it is set aside before looking for one. A warning with digits in it is kept, in case
       a real code is hiding there. */
    private static final Pattern WARNING = p(
            "\\b(?:never|do not|don'?t|pls do not|please do not|pls don'?t)\\s+share\\b[^.\\d]*(?=\\.|$)");

    private static final Pattern NOT_DONE = p(
            "request|declin|fail|unsuccessful|insufficient|not (?:been )?processed|could not"
                    + "|will be|would be|to be debited|\\bdue\\b|mandate|standing instruction|autopay"
                    + "|credited to (?:the )?beneficiary|credited to the \\w+(?: bank)? a/?c"
                    + "|credited to your .{0,20}credit ?card|retention of funds|cashback offer|eligible|pre-?approved");

    private static final String RS = "(?:Rs|INR|₹)\\s*[.:]?\\s*";
    private static final String NUM = "(\\d[\\d,]*(?:\\.\\d{1,2})?)(?![\\d,]*\\d)";
    private static final String MONEY = RS + NUM;
    private static final String WAS = "\\s+(?:is |was |has been |have been )?";

    private static final List<Pattern> DEBIT = Arrays.asList(
            p("\\bdebited (?:by|for|with) (?:" + RS + ")?" + NUM),
            p(MONEY + WAS + "(?:debited|withdrawn|spent|paid from|w/d)"),
            p("\\bDr\\.? ?" + MONEY),
            p("\\bwithdrawn " + MONEY),
            p("transaction number \\S+ for " + MONEY + " by SBI Debit Card"),
            p("using (?:your )?HSBC (?:Debit|Credit) ?Card .{0,80}?\\bfor " + MONEY),
            p("\\bcredit ?card \\S+ (?:has been |was )?used (?:at .{1,60}? )?for " + MONEY));

    private static final List<Pattern> CREDIT = Arrays.asList(
            p("\\bcredited (?:by|for|with) (?:" + RS + ")?" + NUM),
            p(MONEY + WAS + "(?:credited|deposited)"),
            p("\\bCr\\.? ?" + MONEY));

    private static final List<Pattern> PAYEE = Arrays.asList(
            p("\\b(?:trf|transfer|transferred) (?:to|from) (.{2,60}?)\\s+Ref"),
            p("\\bpaid from .{1,40}? to (.{2,60}?) on \\d"),
            p("\\bused at (.{2,60}?) for "),
            p("\\bA/c \\S+ of (.{2,60}?)\\s*\\."),
            p("\\bby MB \\d+ (.{2,60}?),"),
            p("\\bCard .{1,60}? at (.{2,60}?)\\s*(?:\\.|\\bon \\d|\\bfor\\b|$)"),
            p("\\bdone at (.{2,60}?) on \\d"));

    private static final Pattern DATE = p(
            "\\bon (?:date )?(\\d{1,2})[-/ ]?([A-Z]{3}|\\d{1,2})(?:[-/ ]?(\\d{4}|\\d{2}))?(?!\\d)");
    private static final String MONTHS = "janfebmaraprmayjunjulaugsepoctnovdec";
    private static final BigDecimal MAX = new BigDecimal("1000000000");

    private SmsParser() {}

    static boolean isBank(String sender) {
        return sender != null && SENDER.matcher(sender.trim()).matches();
    }

    static Result parse(String sender, String body, LocalDate received) {
        if (!isBank(sender) || body == null || body.length() > 1000) return null;
        String text = body.replaceAll("\\s+", " ").trim();
        if (SECRET.matcher(WARNING.matcher(text).replaceAll(" ")).find() || NOT_DONE.matcher(text).find()) return null;

        Matcher debit = first(DEBIT, text), credit = first(CREDIT, text);
        if (debit == null && credit == null) return null;
        // If a message mentions both, the first one describes the user's own account.
        boolean in = debit == null || (credit != null && credit.start() < debit.start());
        BigDecimal amount = new BigDecimal((in ? credit : debit).group(1).replace(",", ""));
        if (amount.signum() <= 0 || amount.compareTo(MAX) >= 0) return null;

        Matcher who = first(PAYEE, text);
        String note = who == null ? "" : who.group(1).trim();
        // A long run of digits could be an account or phone number, so don't keep it.
        if (note.matches(".*\\d{5,}.*")) note = "";
        if (note.length() > 40) note = note.substring(0, 40).trim();
        return new Result(in, amount.stripTrailingZeros().toPlainString(), date(text, received), note);
    }

    private static Matcher first(List<Pattern> patterns, String text) {
        Matcher best = null;
        for (Pattern x : patterns) {
            Matcher m = x.matcher(text);
            if (m.find() && (best == null || m.start() < best.start())) best = m;
        }
        return best;
    }

    /** The date in the message if it is from the past week, otherwise the day it arrived. */
    private static LocalDate date(String text, LocalDate received) {
        Matcher m = DATE.matcher(text);
        while (m.find()) {
            try {
                String mon = m.group(2).toLowerCase(Locale.ROOT);
                int month;
                if (Character.isDigit(mon.charAt(0))) month = Integer.parseInt(mon);
                else {
                    int i = MONTHS.indexOf(mon);
                    if (i < 0 || i % 3 != 0) continue;
                    month = i / 3 + 1;
                }
                int day = Integer.parseInt(m.group(1));
                int year = m.group(3) == null ? received.getYear() : Integer.parseInt(m.group(3));
                if (year < 100) year += 2000;
                LocalDate d = LocalDate.of(year, month, day);
                if (m.group(3) == null && d.isAfter(received)) d = d.minusYears(1);
                if (!d.isAfter(received) && !d.isBefore(received.minusDays(7))) return d;
            } catch (RuntimeException notADate) {
                // Keep looking; fall back to the day the message arrived.
            }
        }
        return received;
    }
}
