import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.Robolectric;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, application = com.daftari.app.DaftariApp.class)
public class Boot2 {
  @Test public void mainActivityOnCreate() {
    System.out.println("STEP activity build");
    Object a = Robolectric.buildActivity(com.daftari.app.MainActivity.class).setup().get();
    System.out.println("RESULT activity=" + a.getClass().getName() + " (onCreate+start+resume finished)");
  }
}
