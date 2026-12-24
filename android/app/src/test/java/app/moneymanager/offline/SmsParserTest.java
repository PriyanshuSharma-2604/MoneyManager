package app.moneymanager.offline;

import static org.junit.Assert.*;

import org.junit.Test;

import java.time.LocalDate;

/** All names, accounts, balances and references here are made up. */
public class SmsParserTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    private static void ok(String sender, String body, boolean credit, String amount, String date, String note) {
        SmsParser.Result r = SmsParser.parse(sender, body, DAY);
        assertNotNull(body, r);
        assertEquals(body, credit, r.credit);
        assertEquals(body, amount, r.amount);
        assertEquals(body, date, r.date.toString());
        assertEquals(body, note, r.note);
    }

    private static void no(String sender, String body) {
        assertNull(body, SmsParser.parse(sender, body, DAY));
    }

    @Test public void sbi() {
        ok("VM-SBIUPI-S", "Dear UPI user A/C X1234 debited by 450.0 on date 07Dec26 trf to TEA STALL Refno 600000000001. If not u? call 1800111109. -SBI", false, "450", "2026-12-07", "TEA STALL");
        ok("AD-SBIUPI", "Dear SBI User, your A/c X1234-credited by Rs.500 on 06Dec26 transfer from A FRIEND Ref No 600000000002 -SBI", true, "500", "2026-12-06", "A FRIEND");
        ok("SBIINB", "Rs.1,00,500.50 debited from A/c X0000 on 07Dec26. Avl Bal Rs.1000. If not done by you, contact customer care.", false, "100500.5", "2026-12-07", "");
        ok("BP-ATMSBI-S", "Dear Customer, transaction number 1234 for Rs.383.00 by SBI Debit Card 0000 done at BOOKSHOP on 05Dec26 at 21:38:26. Your updated available balance is Rs.9999.", false, "383", "2026-12-05", "BOOKSHOP");
        ok("SBICRD", "Rs.90.00 spent on your SBI Credit Card ending 0000 at CORNER CAFE on 06/12/26.", false, "90", "2026-12-06", "CORNER CAFE");
    }

    @Test public void unionBank() {
        ok("VK-UNIONB-S", "A/c *1234 Debited for Rs:100.00 on 07-12-2026 18:28:02 by Mob Bk ref no 600000000003 Avl Bal Rs:12345.67", false, "100", "2026-12-07", "");
        ok("UNIONB", "A/c *1234 Credited for Rs:2500.75 on 07-12-2026 18:28:02 by Mob Bk ref no 600000000004 Avl Bal Rs:12345.67", true, "2500.75", "2026-12-07", "");
        ok("JD-UNIONB-T", "Union Bank of India A/c*1234 Dr Rs166.00 on 07-12-26 21:26 by MB 6000000005 GROCER, Bal Rs137.57", false, "166", "2026-12-07", "GROCER");
    }

    @Test public void hsbc() {
        ok("JD-HSBCIN-S", "HSBC: A/c 000-000***-006 is credited with INR 5000.00 on 06DEC at 06.33.02 with UTR TEST00000000001 as NEFT from TEST A/c ***0000 of Some Person . Your Avl Bal is INR 15000.50.", true, "5000", "2026-12-06", "Some Person");
        ok("VA-HSBCIM-S", "HSBC: INR 1,234.56 is paid from your A/c 000-000***-006 to POWER CO on 07-Dec-26. Your Avl Bal is INR 98,765.44 .", false, "1234.56", "2026-12-07", "POWER CO");
        ok("HSBC", "Thank you for using HSBC Debit Card XXXXX00xx at FURNITURE SHOP . for INR 49.00 on 07-12-26.", false, "49", "2026-12-07", "FURNITURE SHOP");
        ok("HSBC", "HSBC: Thank you for using HSBC Debit Card XXXXX00xx for INR 305.00 on 07-Dec-26 at FURNITURE SHOP .", false, "305", "2026-12-07", "FURNITURE SHOP");
        ok("HSBC", "Your HSBC creditcard xxxxx0000 used at ONLINE STORE for INR 305.00 on 07-12-26.", false, "305", "2026-12-07", "ONLINE STORE");
    }

    @Test public void secretsAreIgnored() {
        no("VM-SBIUPI-S", "OTP for txn of Rs.450.00 debited from A/c X1234 is 123456. Do not share it.");
        no("HSBC", "123456 is your one-time code. INR 450.00 is paid from your A/c to SHOP on 07-Dec-26.");
        no("VK-UNIONB-S", "Your OTP is 123456. Never share OTP/PIN/CVV-Union Bank of India");
        no("VM-SBIUPI-S", "Rs.450 debited from A/c X1234. Never share OTP 123456 with anyone.");
    }

    // The bank's own safety warning is not a code, so it must not hide a real transaction.
    @Test public void safetyWarningsDoNotHideTransactions() {
        ok("VK-UNIONB-S", "A/c *1234 Credited for Rs:10.00 on 07-12-2026 17:04:56 by Mob Bk ref no 600000000005 Avl Bal Rs:1000.00.Never Share OTP/PIN/CVV-Union Bank of India", true, "10", "2026-12-07", "");
        ok("VK-UNIONB-S", "A/c *1234 Debited for Rs:250.00 on 07-12-2026 09:15:00 by Mob Bk ref no 600000000006 Avl Bal Rs:750.00.Never Share OTP/PIN/CVV-Union Bank of India", false, "250", "2026-12-07", "");
        ok("UNIONB", "Never share your PIN. A/c *1234 Debited for Rs:100.00", false, "100", "2026-12-07", "");
        ok("VM-SBIUPI-S", "Dear UPI user A/C X1234 debited by 450.0 on date 07Dec26 trf to TEA STALL Refno 600000000001. Do not share your OTP, PIN or password with anyone. -SBI", false, "450", "2026-12-07", "TEA STALL");
    }

    @Test public void moneyThatDidNotMoveIsIgnored() {
        no("SBIUPI", "SHOP has requested money from you. On approving, Rs.450 will be debited from your A/c X1234 -SBI");
        no("SBIUPI", "Your UPI txn of Rs.450 debited from A/c X1234 has failed. -SBI");
        no("SBICRD", "Dear Cardholder, you have a new bill for Rs. 640.00 due by 25-Dec-2026. - SBI Card");
        no("SBICRD", "Your payment of Rs.1,644.55 has been credited to your SBI Credit Card ending with 0000.");
        no("SBIINB", "Your NEFT of Rs 900.00 with UTR TEST1 has been credited to Beneficiary AC NO. XX0000 on 07Dec26");
        no("HSBC", "HSBC: Dear HSBC Customer, your NEFT transaction with reference number TEST1 for INR 150,000.00 has been credited to the HDFC A/c XXXX0000 of SOME PERSON on 07-12-2026 at 15:36:47 .");
        no("HSBC", "Dear Customer, we observe no salary credits in your HSBC account. Please build the quarterly TRB of INR 150,000 to avoid service charges.");
        no("UNIONB", "Get 10% cashback offer on Union Bank Debit Card. Pay Rs 500 or more. T&C apply.");
        no("UNIONB", "Your balance is Rs:500.00");
    }

    @Test public void onlyBankSenderNamesAreTrusted() {
        String fake = "Dear SBI User, your A/c X1234-credited by Rs.50000 on 07Dec26 transfer from LOTTERY Ref No 1 -SBI";
        no("+919800000000", fake);
        no("9800000000", fake);
        no("VM-LOTERY-S", fake);
        no("VM-SBIUPI-P", fake);
        no("", fake);
        no(null, fake);
    }

    @Test public void oddDatesFallBackToArrivalDay() {
        ok("SBIUPI", "A/C X1234 debited by 10 on date 01Jan20 trf to SHOP Refno 1", false, "10", "2026-12-07", "SHOP");
        ok("SBIUPI", "A/C X1234 debited by 10 on date 99Dec26 trf to SHOP Refno 1", false, "10", "2026-12-07", "SHOP");
    }

    @Test public void numbersInPayeeAreNotKept() {
        ok("SBIUPI", "A/C X1234 debited by 10 on date 07Dec26 trf to 9800000000@upi Refno 1", false, "10", "2026-12-07", "");
    }
}
