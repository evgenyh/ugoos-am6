package am6.hwmonitor;

import android.app.Activity;
import android.os.Bundle;

public final class Toggle extends Activity {
	@Override protected void onCreate(Bundle state) {
		super.onCreate(state);
		Monitor.set(this, !Monitor.isOn(this));
		finish();
	}
}
