package app.moneymanager.offline;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

/** Called by Android when an SMS arrives. Anything that isn't a bank transaction is dropped here. */
public class SmsReceiver extends BroadcastReceiver {
    static final String CHANNEL = "transactions";

    @Override
    public void onReceive(Context c, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction()) || !Pending.enabled(c)) return;
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) return;
        String sender = parts[0].getDisplayOriginatingAddress();
        if (!SmsParser.isBank(sender)) return;

        StringBuilder body = new StringBuilder();
        for (SmsMessage m : parts) if (m != null && m.getDisplayMessageBody() != null) body.append(m.getDisplayMessageBody());
        SmsParser.Result r = SmsParser.parse(sender, body.toString(), LocalDate.now());
        if (r == null) return;
        int id = Pending.add(c, r, body.toString().hashCode());
        if (id == 0) return;
        notify(c, id, r);
        MainActivity.pendingChanged();
    }

    private static void notify(Context c, int id, SmsParser.Result r) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "New transactions", NotificationManager.IMPORTANCE_HIGH));

        PendingIntent open = PendingIntent.getActivity(c, id,
                new Intent(c, MainActivity.class).putExtra("suggestion", id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification plain = base(c, open).setContentTitle("New transaction").setContentText("Tap to review it").build();

        // Locked phone: never put the amount on screen. Unlocked: show it, with the plain
        // version standing in if the phone is later locked and set to hide private content.
        if (c.getSystemService(KeyguardManager.class).isDeviceLocked()) {
            nm.notify(id, plain);
            return;
        }
        NumberFormat f = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        BigDecimal a = new BigDecimal(r.amount);
        f.setMinimumFractionDigits(a.scale() > 0 ? 2 : 0);
        nm.notify(id, base(c, open)
                .setContentTitle(f.format(a) + (r.credit ? " credited" : " debited"))
                .setContentText((r.note.isEmpty() ? "" : r.note + " · ") + "Tap to pick a category")
                .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(plain).build());
    }

    private static Notification.Builder base(Context c, PendingIntent open) {
        return new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notify)
                .setColor(c.getColor(R.color.accent)).setContentIntent(open).setAutoCancel(true);
    }
}
