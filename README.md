# ColorOS 17 · Slate Glass Icon Pack & Studio (v3.5.0 · 100% Exact Device Sync)

Phiên bản **v3.5** khớp chính xác **100% (157/157 ứng dụng)** từ mã `ComponentInfo` thực tế trên máy của bạn và khắc phục dứt điểm lỗi icon Điện thoại / Danh bạ:

- **Khắc phục triệt để lỗi icon Điện thoại & Danh bạ:**
  - Tách chính xác `com.android.contacts/com.android.contacts.PeopleActivityAlias` sang biểu tượng **Danh bạ** (`ic_app_contacts`), không còn bị nhầm sang biểu tượng Điện thoại.
  - Phủ đủ 20 nhánh Activity của **Điện thoại** (`DialtactsActivityAlias`, `DialtactsActivity`, `oplus.dialer`, `android.dialer`, `google.dialer`) cùng bản vá trong `InstalledAppsRepository.kt` để không ghi đè các app chung gói `com.android.contacts`.
- **158 biểu tượng độc bản nén WebP (0 trùng lặp):** Bao phủ 100% mọi ứng dụng trong tất cả các thư mục trên máy bạn (*VNeTraffic, eTax Mobile, iHanoi, SmartThings, MyTV, Excel, Breeno, Timestamp Camera, Photoshop, Photoshop Express, Adobe Express, The Coach, Truecaller, OSee, Money Lover, Smartcheck, 1688, SPX Express, AppGallery, Arc Search, Zoom, Booking, Imou Life, Im Cam, Bebird, G-DRAGON, EarFun, LotusLamp X, 6 ứng dụng Bệnh viện/Y tế, Muse, Drivvo, KLINGAI, Flow, Meta AI, Dola, Vinamilk, Breeno Memory, AEON Vietnam, VNPAY, My VNPT, EPoint, Authenticator, Viettel Tammi, Pinterest, Grab Driver, Huawei Sức khỏe, Alibaba, Aliexpress, Bookas, YT Studio, Google One, TCB OneU, Sổ tay, KIDS CLUB, Soluna, Tasker, APKMirror, Clone Phone, 9 tựa game...*).
- **Cài đè giữ nguyên dữ liệu:** Cùng `applicationId = com.example.coloros17icon.obsidian` và khóa ký `app/coloros17-icon-signing.jks`.
