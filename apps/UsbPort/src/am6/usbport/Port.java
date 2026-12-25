package am6.usbport;

/** The switchable USB port. init passes the property on to the kernel (image/vendor/init.am6.rc). */
final class Port {
	private static final String PROP = "persist.sys.usb_port";

	static boolean isDevice() {
		try {
			return !"host".equals(props().getMethod("get", String.class).invoke(null, PROP));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	static void set(boolean device) {
		try {
			props().getMethod("set", String.class, String.class).invoke(null, PROP, device ? "device" : "host");
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Class<?> props() throws ClassNotFoundException {
		return Class.forName("android.os.SystemProperties");
	}
}
