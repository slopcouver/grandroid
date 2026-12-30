package ca.grandroid.hy300.home;


import java.io.File;
import java.util.Calendar;
import java.util.GregorianCalendar;

/**
 * The real home screen, pressed with the arrows and OK, one picture after each press. It starts HomeActivity through HomeScreenTest, which
 * pretends the Wi-Fi, the clock and which apps are there. DemoHome <layoutlib data> <out>/screens   (<out>/assets must be home/assets)
 */
public class DemoHome {
    public static void main(String[] a) {
        try {
            // HomeScreenTest starts the activity itself at the top of run(), then goes on with its checks. The first check after that opens YouTube:
            // here it is stopped there, and the screen is ours.
            HomeScreenTest.vpn = true; HomeScreenTest.bt = true;
            HomeScreenTest.missing.clear(); HomeScreenTest.missing.add(HomeActivity.SHARING);
            HomeScreenTest.internetTime = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 19, 51).getTimeInMillis();
            try { HomeScreenTest.run(a); } catch (AssertionError e) { if (!e.getMessage().contains("7:30")) throw e; }      // it looks for its own time and doesn't find it
            HomeScreenTest.hang(); HomeScreenTest.restart(HomeScreenTest.GOOD); HomeScreenTest.key(HomeScreenTest.HOME); HomeScreenTest.eq("lake", HomeScreenTest.hangs());      // with no photos: our own drawn lake
            pictures(); System.exit(0);
        } catch (Throwable t) { t.printStackTrace(); System.exit(1); }
    }
    static void is(String s) { if (!HomeScreenTest.lit().equals(s)) throw new AssertionError("chosen: " + HomeScreenTest.lit() + ", not " + s); }
    static void pictures() throws Exception {
        is("YouTube"); HomeScreenTest.shot("youtube");
        HomeScreenTest.key(HomeScreenTest.R); is("Games"); HomeScreenTest.shot("games");
        HomeScreenTest.key(HomeScreenTest.R); is("Fireplace"); HomeScreenTest.shot("fireplace");
        HomeScreenTest.key(HomeScreenTest.U); is("More"); HomeScreenTest.shot("more");
        HomeScreenTest.key(HomeScreenTest.L); is("AirPlay"); HomeScreenTest.shot("airplay");
        HomeScreenTest.key(HomeScreenTest.OK); HomeScreenTest.has("Use the same Wi-Fi"); HomeScreenTest.shot("airplay-page");
        HomeScreenTest.key(HomeScreenTest.BACK); is("AirPlay"); HomeScreenTest.shot("airplay-again");
        HomeScreenTest.key(HomeScreenTest.D); System.out.println("down from AirPlay: " + HomeScreenTest.lit()); HomeScreenTest.shot("back-1");
        HomeScreenTest.key(HomeScreenTest.L); System.out.println("then left: " + HomeScreenTest.lit()); HomeScreenTest.shot("back-2");
        HomeScreenTest.key(HomeScreenTest.L); System.out.println("then left: " + HomeScreenTest.lit()); HomeScreenTest.shot("back-3");
        // With the Messages app: nothing new, then somebody has sent something. Nothing else on the screen changes by itself.
        HomeScreenTest.missing.clear(); HomeScreenTest.unread = 0; HomeScreenTest.restart(HomeScreenTest.GOOD); HomeScreenTest.key(HomeScreenTest.HOME);
        is("YouTube"); HomeScreenTest.shot("m-none");
        HomeScreenTest.unread = 1; HomeScreenTest.saysSo(1); is("YouTube"); HomeScreenTest.has("Messages\n1 new"); HomeScreenTest.shot("m-new");
        HomeScreenTest.key(HomeScreenTest.R); is("Messages 1 new"); HomeScreenTest.shot("m-new-chosen");
    }
}
