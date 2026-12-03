package javax.bluetooth;

public class LocalDevice {
    private static final LocalDevice D = new LocalDevice();
    public static LocalDevice getLocalDevice() { return D; }
    public String getBluetoothAddress() { return "00HP00NS3000"; }
    public String getFriendlyName() { return "HP"; }
}
