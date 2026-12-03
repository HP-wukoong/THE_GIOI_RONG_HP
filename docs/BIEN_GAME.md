# Thế Giới Rồng – biến & hàm đã giải mã

| Đường dẫn | Ý nghĩa |
|---|---|
| `jdev.CatMID.a` | MIDlet; `.c` = canvas chính (lớp `b`) |
| `b.t` | trạng thái: 101 = đang chơi, 102 = tạm dừng, 100 = menu |
| `b.j`, `b.k` | kích thước màn (ép 320×240) |
| `b.as` (lớp `d`) | thế giới/màn chơi; `d.u` = nhân vật (lớp `t` kế thừa `o`) |
| `d.x` (lớp `x`) | quản lý vật phẩm; `x.d` = Vector đồ rơi dưới đất `[id, x, y, loại, số lượng]` |
| `d.z` | Vector các thực thể (quái, NPC) |
| `t.s` | tiền vàng (tối đa 999.999) |
| `o.T[3]` / `o.T[5]` | Hp hiện tại / tối đa |
| `o.T[20]` | Mp (tối đa 100, hoặc 200 khi `b.S[0] != 0`) |
| `o.T[7]/[8]/[9]` | Str / Vit / Agi |
| `t.A` | điểm tiềm năng chưa cộng |
| `o.U[5]` | cấp độ (tối đa 99); `t.q[0]/q[1]` EXP hiện tại / cần |
| `t.c[0..3]` | kỹ năng gán phím 1/3/7/9; `t.c[4]`/`c[5]` vật phẩm gán ★/# |
| `t.g[id][2]` | số lượng vật phẩm trong túi |

## Hàm
| Hàm | Ý nghĩa |
|---|---|
| `o.b(int,int)` | thực thể chết → `x.a(o)` rơi đồ, `t.a(exp,bool)` cộng EXP |
| `x.a(o)` | tung xúc xắc rơi đồ theo bảng `o.U[14..19]` (≤25 vàng, ≤40/45/85/95/100 vật phẩm) |
| `t.a(id, loại, sl, hiện)` | nhận đồ (loại 4 = vàng, id = số vàng) |
| `new r(d).b()` | lưu game |
| `b.g()` | kiểm tra chống giả lập của bản crack (đã bỏ) |

## Phím
`-1..-4` lên/xuống/trái/phải (4 hướng) · `-5`/`5` đánh · `1 3 7 9` kỹ năng · `*` `#` vật phẩm nhanh · `0` biến hình · `-6/-7` phím mềm.
Game chỉ nhớ **1 phím** mỗi lúc (nhả phím nào cũng xóa phím đang giữ) → app tự bấm lại hướng đang giữ.
