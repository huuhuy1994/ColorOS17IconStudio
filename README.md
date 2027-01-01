# ColorOS 17 Icon Studio

Gói icon và xưởng dựng icon kính theo ngôn ngữ thiết kế ColorOS 17: kính màu phát sáng, biểu tượng hai lớp, viền contour glow, bo góc liên tục G2.

## Có gì trong ứng dụng

- **616 icon vẽ sẵn**, 3.836 màn hình khởi động của hơn 900 gói ứng dụng, lịch động đủ 31 ngày. Icon ứng dụng thị trường là hình chức năng tự vẽ, không chép logo. 12 icon thương hiệu dùng tệp logo gốc, nguồn và quy định của từng hãng ghi trong [`tools/iconforge/logos/NGUON.md`](tools/iconforge/logos/NGUON.md); logo là nhãn hiệu của từng hãng.
- **Gói icon cho cả máy**: dựng icon cho mọi ứng dụng đang cài, đóng thành APK và ký ngay trên máy (`PersonalPackBuilder`). Ứng dụng tải về dùng logo thật lấy từ máy; ứng dụng hệ thống và ứng dụng không đọc được logo dùng icon vẽ sẵn.
- **Studio** với 6 kiểu kính, 8 thông số tinh chỉnh, tùy chỉnh riêng từng ứng dụng, xem thử so sánh trước và sau.
- **Widget** icon 1×1 không tem (đồng hồ có kim chạy, lịch tự đổi ngày), thư mục 2×2, thanh 2×1.
- Xuất PNG, xuất ZIP kèm `appfilter.xml`, sao lưu và khôi phục toàn bộ cấu hình, đọc bản sao lưu của ColorOS17 Keyboard.

## Áp dụng trên ColorOS 17

1. Nhấn giữ vùng trống trên màn hình chính, chọn Hình nền và kiểu.
2. Vuốt hết sang phải tới mục Biểu tượng.
3. Chọn gói “ColorOS 17 · Máy của tôi” hoặc “ColorOS 17 Icon Studio”.

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `app` | Ứng dụng chính |
| `packtemplate` | APK mẫu rỗng, được nhúng vào ứng dụng để tạo gói cá nhân |
| `tools/iconforge` | Mã nguồn vẽ icon bằng Python |

Sửa hoặc thêm icon: ứng dụng thị trường khai báo bằng một dòng `add2(...)` trong `tools/iconforge/market.py` (kèm tên gói); icon hệ thống nằm trong `catalog.py`. Tên màn hình khởi động nằm trong `components.json`, tổng hợp từ bảng appfilter công khai của [Lawnicons](https://github.com/LawnchairLauncher/lawnicons), [Arcticons](https://github.com/Arcticons-Team/Arcticons) và [Delta Icons](https://github.com/Delta-Icons/android). Trường `real` trong `catalog.json` (hàm `uses_real_logo` của `export_android.py`) quyết định ứng dụng nào mặc định dùng logo thật. Hình trắng nằm dưới lớp khác thì thêm lớp `C(...)` trước lớp đó để có khe hở; nền vàng dùng hình màu `BROWN`. Sau đó chạy:

```
pip install resvg-py opencv-python-headless numpy potracer
cd tools/iconforge && python3 export_android.py
```

Máy cần có phông Inter. Lệnh này sinh lại ảnh, `appfilter.xml`, `drawable.xml` và `catalog.json`. Đừng sửa tay các file đó.

## Build, phát hành và tự cập nhật

Ứng dụng tự cập nhật, không cần tải và cài lại:

1. Mỗi thay đổi mã trên `main` được GitHub Actions kiểm thử, ký và đăng thành một bản phát hành mới, kèm `update.json` (mã phiên bản, dung lượng, SHA-256). Chỉ sửa tệp `.md` thì không phát hành.
2. Ứng dụng đọc `update.json` khoảng 6 giờ một lần, tự tải bản mới, đối chiếu SHA-256 và chữ ký rồi cài khi bạn không dùng tới. Dữ liệu giữ nguyên.
3. Điều kiện: đã bật “Cho phép cài ứng dụng từ nguồn này” cho ứng dụng (hỏi một lần khi mở), và mọi bản đều ký cùng một khóa.

Muốn tắt hoặc cập nhật ngay: ô “Tự cập nhật” trong phần cài đặt của ứng dụng. Mã nằm ở `AutoUpdate.java`, kịch bản phát hành ở `tools/phat-hanh.sh`.
