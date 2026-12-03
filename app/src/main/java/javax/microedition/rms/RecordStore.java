package javax.microedition.rms;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.TreeMap;

import vn.hp.tgr.core.Platform;

/** RMS lưu thành file trong thư mục dữ liệu ứng dụng (mỗi store 1 file). */
public class RecordStore {
    private static final HashMap<String, RecordStore> OPEN = new HashMap<>();

    private final String name;
    private final TreeMap<Integer, byte[]> records = new TreeMap<>();
    private int nextId = 1;
    private int openCount;
    private long version;

    private RecordStore(String name) { this.name = name; }

    private static File dir() {
        File d = new File(Platform.get().dataDir(), "rms");
        d.mkdirs();
        return d;
    }

    private static File file(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-') sb.append(c);
            else sb.append('%').append(Integer.toHexString(c));
        }
        return new File(dir(), sb + ".rs");
    }

    public static synchronized RecordStore openRecordStore(String name, boolean create) throws RecordStoreException {
        RecordStore rs = OPEN.get(name);
        if (rs == null) {
            File f = file(name);
            if (!f.exists()) {
                if (!create) throw new RecordStoreNotFoundException(name);
                rs = new RecordStore(name);
                rs.save();
            } else {
                rs = new RecordStore(name);
                rs.load(f);
            }
            OPEN.put(name, rs);
        }
        rs.openCount++;
        return rs;
    }

    public static RecordStore openRecordStore(String name, boolean create, int auth, boolean writable) throws RecordStoreException {
        return openRecordStore(name, create);
    }

    public static synchronized void deleteRecordStore(String name) throws RecordStoreException {
        OPEN.remove(name);
        File f = file(name);
        if (!f.exists()) throw new RecordStoreNotFoundException(name);
        f.delete();
    }

    public static String[] listRecordStores() {
        File[] fs = dir().listFiles();
        if (fs == null || fs.length == 0) return null;
        String[] out = new String[fs.length];
        for (int i = 0; i < fs.length; i++) out[i] = fs[i].getName();
        return out;
    }

    private void load(File f) throws RecordStoreException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
            nextId = in.readInt();
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                int id = in.readInt();
                byte[] b = new byte[in.readInt()];
                in.readFully(b);
                records.put(id, b);
            }
        } catch (IOException e) {
            throw new RecordStoreException(e.toString());
        }
    }

    private synchronized void save() throws RecordStoreException {
        File f = file(name);
        File tmp = new File(f.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(tmp))) {
            out.writeInt(nextId);
            out.writeInt(records.size());
            for (java.util.Map.Entry<Integer, byte[]> e : records.entrySet()) {
                out.writeInt(e.getKey());
                out.writeInt(e.getValue().length);
                out.write(e.getValue());
            }
        } catch (IOException e) {
            throw new RecordStoreFullException(e.toString());
        }
        if (!tmp.renameTo(f)) {
            f.delete();
            tmp.renameTo(f);
        }
        version++;
    }

    public synchronized void closeRecordStore() throws RecordStoreException {
        if (--openCount <= 0) {
            synchronized (RecordStore.class) { OPEN.remove(name); }
        }
    }

    public synchronized int addRecord(byte[] data, int off, int len) throws RecordStoreException {
        byte[] b = new byte[len];
        if (data != null) System.arraycopy(data, off, b, 0, len);
        int id = nextId++;
        records.put(id, b);
        save();
        return id;
    }

    public synchronized void setRecord(int id, byte[] data, int off, int len) throws RecordStoreException {
        if (!records.containsKey(id)) throw new InvalidRecordIDException("" + id);
        byte[] b = new byte[len];
        if (data != null) System.arraycopy(data, off, b, 0, len);
        records.put(id, b);
        save();
    }

    public synchronized void deleteRecord(int id) throws RecordStoreException {
        if (records.remove(id) == null) throw new InvalidRecordIDException("" + id);
        save();
    }

    public synchronized byte[] getRecord(int id) throws RecordStoreException {
        byte[] b = records.get(id);
        if (b == null) throw new InvalidRecordIDException("" + id);
        return b.length == 0 ? null : b.clone();
    }

    public synchronized int getRecord(int id, byte[] buf, int off) throws RecordStoreException {
        byte[] b = records.get(id);
        if (b == null) throw new InvalidRecordIDException("" + id);
        System.arraycopy(b, 0, buf, off, b.length);
        return b.length;
    }

    public synchronized int getRecordSize(int id) throws RecordStoreException {
        byte[] b = records.get(id);
        if (b == null) throw new InvalidRecordIDException("" + id);
        return b.length;
    }

    public synchronized int getNumRecords() { return records.size(); }
    public synchronized int getNextRecordID() { return nextId; }
    public String getName() { return name; }
    public int getSize() { return 1024; }
    public int getSizeAvailable() { return 1 << 20; }
    public int getVersion() { return (int) version; }
    public long getLastModified() { return System.currentTimeMillis(); }
}
