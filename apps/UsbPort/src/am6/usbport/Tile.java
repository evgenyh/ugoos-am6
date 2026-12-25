package am6.usbport;

import android.service.quicksettings.TileService;

public final class Tile extends TileService {
	@Override public void onStartListening() { show(); }

	@Override public void onClick() {
		Port.set(!Port.isDevice());
		show();
	}

	private void show() {
		android.service.quicksettings.Tile tile = getQsTile();
		if (tile == null) return;
		boolean device = Port.isDevice();
		tile.setState(device ? android.service.quicksettings.Tile.STATE_ACTIVE : android.service.quicksettings.Tile.STATE_INACTIVE);
		tile.setSubtitle(getString(device ? R.string.device : R.string.host));
		tile.updateTile();
	}
}
