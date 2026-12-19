import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, application = com.daftari.app.DaftariApp.class)
public class Boot3 {
  @Test public void quranDbOpens() throws Exception {
    android.content.Context ctx = RuntimeEnvironment.getApplication();
    try {
      Class<?> c = Class.forName("com.daftari.app.quran.QuranDb");
      Object inst = null;
      for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
        if (m.getName().equals("get") && m.getParameterCount() == 1) {
          m.setAccessible(true); inst = m.invoke(null, ctx);
          System.out.println("RESULT QuranDb.get OK -> " + inst);
          break;
        }
      }
      if (inst == null) System.out.println("RESULT QuranDb.get signature not found");
    } catch (Throwable t) { Throwable x = t.getCause() != null ? t.getCause() : t;
      System.out.println("RESULT QuranDb.get FAILED " + x); }
  }
}
