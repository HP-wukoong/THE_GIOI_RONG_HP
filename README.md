# Thế Giới Rồng · HP (offline cho Android)

Dựng lại game J2ME **Thế Giới Rồng – Tình Yêu Và Thù Hận** (In-Fusio, 320×240) thành ứng dụng Android chạy offline, điều khiển cảm ứng, tối ưu cho **vivo X200 Pro mini**.

**Chủ sở hữu bản dựng:** Nguyễn Hồ Hoài Phúc (HP-wukoong)

## Tính năng
- Chạy mã game gốc qua lớp giả lập MIDP 2.0 riêng (cùng nền với Ninja School 3 HP).
- Màn ngang toàn màn hình; khung hình: vừa khung / kéo giãn / phóng to phủ kín.
- Nút cảm ứng kiểu game online: cần di chuyển 4 hướng, kiếm (đánh), đánh liên tục, 4 kỹ năng (phím 1/3/7/9), 2 vật phẩm nhanh ★/# có số lượng, biến hình rồng, Menu/Quay lại, ⚙.
- Chỉnh nút tự do: kéo, 2 ngón phóng to/thu nhỏ, độ mờ, gán chức năng, thêm/nhân bản/xóa, về mặc định.
- Bảng ⚙ HP: tỉ lệ & số món quái rơi, vàng ×, số lượng vật phẩm ×, EXP ×, chỉnh vàng/Hp/Str/Vit/Agi, điểm tiềm năng, bất tử, Mp đầy, khóa tiền, tốc độ game, lưu ngay.
- Chạm thẳng vào chữ trên màn để chọn: lời thoại, Đồng Ý / Quay Lại, mục trong danh sách.
- Bỏ hộp thoại "mua qua SMS" của bản crack (Cheat Game, hồi sinh, mở rương... nhận ngay, miễn phí).
- Bỏ kiểm tra chống giả lập của bản crack, đổi logo/chữ WapTai·OPENITVN sang "Hoài Phúc".

## Cấu trúc
```
game_goc/TheGioiRong_320x240.jar   JAR gốc
tools/patch_classes.py             vá bytecode (hook rơi đồ/nhặt đồ/EXP, nhịp khung, bỏ chống giả lập)
tools/brand.py                     logo "Hoài Phúc" thay infun.png (WapTai)
tools/prepare.sh                   -> app/libs/game.jar + app/src/main/assets/game
tools/desktop/DesktopRun.java      chạy game không màn hình trên máy tính để kiểm thử
docs/BIEN_GAME.md                  biến/hàm game gốc đã giải mã
```

## Build
Push lên `main` → GitHub Actions build APK + Release `v1.0.<số>`; ký bằng khóa cố định trong `keystore/` (repo private).

> Game gốc thuộc In-Fusio. Bản này chỉ để chơi offline cá nhân.
