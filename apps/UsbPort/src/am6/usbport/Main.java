package am6.usbport;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.os.Bundle;
import android.service.quicksettings.TileService;

public final class Main extends Activity {
	@Override protected void onCreate(Bundle state) {
		super.onCreate(state);
		String[] names = { getString(R.string.device), getString(R.string.host) };
		new AlertDialog.Builder(this).setTitle(R.string.title)
			.setSingleChoiceItems(names, Port.isDevice() ? 0 : 1, (dialog, which) -> {
				Port.set(which == 0);
				TileService.requestListeningState(this, new ComponentName(this, Tile.class));
				dialog.dismiss();
			})
			.setNegativeButton(android.R.string.cancel, null)
			.setOnDismissListener(dialog -> finish())
			.show();
	}
}
