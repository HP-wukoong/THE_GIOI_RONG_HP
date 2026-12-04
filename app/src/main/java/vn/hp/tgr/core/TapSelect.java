package vn.hp.tgr.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;

/**
 * Chạm vào chữ trên màn game -> chuỗi phím tương ứng.
 * Game gốc chỉ điều khiển bằng phím nên app tự "bấm hộ":
 *  - chạm "Đồng Ý / Chọn / Có..." -> phím mềm trái; "Quay Lại / Hủy / Không..." -> phím mềm phải
 *  - chạm 1 mục trong danh sách -> di con trỏ tới mục đó rồi chọn
 *  - chạm vào lời thoại -> qua câu tiếp
 */
public final class TapSelect {
    private static final String[] LEFT = {"đồng ý", "chọn", "có", "ok", "tiếp tục", "xác nhận", "mua", "bán",
            "dùng", "sử dụng", "trang bị", "nhận", "vào", "bắt đầu", "lưu"};
    private static final String[] RIGHT = {"quay lại", "hủy", "huỷ", "không", "thoát", "trở về", "đóng",
            "qua nhanh", "bỏ qua", "trở lại"};

    private static final java.util.HashSet<Integer> SEL_COLORS = new java.util.HashSet<>();

    private TapSelect() { }

    private static String norm(String s) { return s.trim().toLowerCase(Locale.ROOT); }

    private static boolean in(String[] set, String s) {
        for (String k : set) if (s.equals(k)) return true;
        return false;
    }

    /** gx, gy: toạ độ trên màn game. Trả null nếu không chạm vào chữ nào. */
    public static int[] resolve(int gx, int gy) {
        ArrayList<TextMap.Item> items = mergeLines(TextMap.visible());
        TextMap.Item hit = null;
        int best = Integer.MAX_VALUE;
        for (TextMap.Item it : items) {
            int pad = 7;
            if (gx < it.x - pad || gx > it.x + it.w + pad || gy < it.y - pad || gy > it.y + it.h + pad) continue;
            int d = Math.abs(gx - it.cx()) + 3 * Math.abs(gy - it.cy());
            if (d < best) { best = d; hit = it; }
        }
        if (hit == null) return null;
        String t = norm(hit.text);
        if (in(LEFT, t)) return new int[]{-6};
        if (in(RIGHT, t)) return new int[]{-7};

        int W = EventLoop.W, H = EventLoop.H;
        if (hit.y > H * 0.82f && t.length() <= 14) return new int[]{hit.cx() < W / 2 ? -6 : -7};

        // dòng chữ dài = lời thoại / mô tả -> qua tiếp
        if (hit.w > W * 0.45f) return new int[]{-5};

        // danh sách dọc: các dòng thẳng cột với dòng được chạm
        ArrayList<TextMap.Item> col = new ArrayList<>();
        for (TextMap.Item it : items) {
            if (it.w > W * 0.45f) continue;
            if (Math.abs(it.x - hit.x) <= 3 || Math.abs(it.cx() - hit.cx()) <= 4) col.add(it);
        }
        int[] seq = listMove(col, hit, true);
        if (seq != null) return seq;
        // danh sách ngang
        ArrayList<TextMap.Item> row = new ArrayList<>();
        for (TextMap.Item it : items) if (it.w <= W * 0.45f && Math.abs(it.cy() - hit.cy()) <= 3) row.add(it);
        seq = listMove(row, hit, false);
        if (seq != null) return seq;
        // lời thoại / thông báo: qua tiếp
        return new int[]{-5};
    }

    public static ArrayList<TextMap.Item> lines() { return mergeLines(TextMap.visible()); }

    /** Game vẽ lời thoại từng chữ một: ghép các chữ sát nhau trên cùng dòng thành 1 dòng. */
    static ArrayList<TextMap.Item> mergeLines(ArrayList<TextMap.Item> in) {
        ArrayList<TextMap.Item> src = new ArrayList<>(in);
        src.sort((a, b) -> a.y != b.y ? Integer.compare(a.y, b.y) : Integer.compare(a.x, b.x));
        ArrayList<TextMap.Item> out = new ArrayList<>();
        TextMap.Item cur = null;
        StringBuilder sb = new StringBuilder();
        for (TextMap.Item it : src) {
            if (cur != null && Math.abs(it.y - cur.y) <= 1 && it.x >= cur.x && it.x <= cur.x + cur.w + 6) {
                if (it.x < cur.x + cur.w - 2) continue; // bóng chữ vẽ chồng: bỏ qua
                if (it.x > cur.x + cur.w + 2) sb.append(' ');
                sb.append(it.text);
                int nx = Math.min(cur.x, it.x), nw = Math.max(cur.x + cur.w, it.x + it.w) - nx;
                cur = new TextMap.Item(sb.toString(), nx, cur.y, nw, Math.max(cur.h, it.h), cur.color);
            } else {
                if (cur != null) out.add(cur);
                cur = it;
                sb.setLength(0);
                sb.append(it.text);
            }
        }
        if (cur != null) out.add(cur);
        return out;
    }

    private static int[] listMove(ArrayList<TextMap.Item> list, TextMap.Item hit, boolean vertical) {
        if (list.size() < 2) return null;
        list.sort(Comparator.comparingInt(it -> vertical ? it.y : it.x));
        // mục đang chọn = dòng duy nhất có màu khác các dòng còn lại
        HashMap<Integer, Integer> freq = new HashMap<>();
        for (TextMap.Item it : list) freq.merge(it.color, 1, Integer::sum);
        TextMap.Item sel = null;
        if (freq.size() == 2) {
            for (TextMap.Item it : list) {
                if (freq.get(it.color) == 1) {
                    if (sel != null) { sel = null; break; } // cả 2 màu đều chỉ 1 dòng -> không rõ
                    sel = it;
                }
            }
            if (list.size() == 2) {
                // 2 dòng 2 màu: dựa vào màu "đang chọn" đã học được từ các danh sách dài hơn
                sel = null;
                for (TextMap.Item it : list) if (SEL_COLORS.contains(it.color)) sel = it;
            } else if (sel != null) {
                SEL_COLORS.add(sel.color);
            }
        }
        if (sel == null) return null;
        int d = list.indexOf(hit) - list.indexOf(sel);
        int[] out = new int[Math.abs(d) + 1];
        int key = vertical ? (d > 0 ? -2 : -1) : (d > 0 ? -4 : -3);
        for (int i = 0; i < Math.abs(d); i++) out[i] = key;
        out[out.length - 1] = -5;
        return out;
    }
}
