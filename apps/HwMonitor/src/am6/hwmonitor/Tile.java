package am6.hwmonitor;

import android.service.quicksettings.TileService;

public final class Tile extends TileService {
	@Override public void onStartListening() { show(); }

	@Override public void onClick() {
		Monitor.set(this, !Monitor.isOn(this));
		show();
	}

	private void show() {
		android.service.quicksettings.Tile tile = getQsTile();
		if (tile == null) return;
		tile.setState(Monitor.isOn(this) ? android.service.quicksettings.Tile.STATE_ACTIVE : android.service.quicksettings.Tile.STATE_INACTIVE);
		tile.updateTile();
	}
}
