package am6.hwmonitor;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Boot extends BroadcastReceiver {
	@Override public void onReceive(Context c, Intent i) {
		if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && Monitor.isOn(c)) Monitor.set(c, true);
	}
}
