import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Robolectric;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, application = com.daftari.app.DaftariApp.class)
public class BootTest {
  @Test public void t1_applicationOnCreate() {
    System.out.println("RESULT app=" + RuntimeEnvironment.getApplication().getClass().getName() + " (onCreate finished)");
  }
  @Test public void t2_mainActivityOnCreate() {
    Object a = Robolectric.buildActivity(com.daftari.app.MainActivity.class).setup().get();
    System.out.println("RESULT activity=" + a.getClass().getName() + " (setup finished)");
  }
}
