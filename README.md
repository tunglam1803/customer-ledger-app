<div align="center">

# 📒 Customer Ledger App

**Ứng dụng Android quản lý sổ nợ & bảo hành khách hàng**

![Android](https://img.shields.io/badge/Android-API%2026%2B-brightgreen?logo=android)
![Java](https://img.shields.io/badge/Java-17-orange?logo=java)
![Firebase](https://img.shields.io/badge/Firebase-Firestore-yellow?logo=firebase)
![Supabase](https://img.shields.io/badge/Supabase-Storage-blue?logo=supabase)
![License](https://img.shields.io/badge/License-MIT-blue)

</div>

---

## 📖 Giới thiệu

**Customer Ledger App** là ứng dụng Android giúp cá nhân, hộ kinh doanh và doanh nghiệp nhỏ quản lý công nợ khách hàng một cách đơn giản và hiệu quả.

Dữ liệu được đồng bộ hóa theo thời gian thực lên **Firebase Firestore**, cho phép truy cập ở bất kỳ đâu và bất kỳ lúc nào.

---

## ✨ Tính năng

| Tính năng | Mô tả |
|-----------|-------|
| 👥 **Quản lý khách hàng** | Thêm, sửa, xóa khách hàng; tìm kiếm theo tên/số điện thoại; avatar |
| 💸 **Quản lý khoản nợ** | Ghi nhận nợ, đính kèm ảnh minh chứng, theo dõi hạn thanh toán |
| 💳 **Quản lý thanh toán** | Ghi nhận thanh toán, tự động cập nhật trạng thái nợ (FIFO) |
| 🛡️ **Bảo hành sản phẩm** | Ghi nhận bảo hành, badge trạng thái: Còn hạn / Sắp hết / Hết hạn |
| 🔔 **Nhắc nhở** | Danh sách nợ sắp/đã quá hạn; notification bảo hành sắp hết hạn |
| 📊 **Thống kê** | Tổng nợ, đã thu, còn lại theo từng khách hàng và toàn bộ hệ thống |
| 📤 **Xuất dữ liệu** | Xuất Excel (`.xlsx`) và PDF cho từng khách hàng |

---

## 🏗️ Kiến trúc

```
app/src/main/java/
├── activity/         # LoginActivity, CustomerDetailActivity, SettingsActivity
├── adapters/         # CustomerAdapter, DebtAdapter, PaymentAdapter, WarrantyAdapter, ...
├── fragment/         # HomeFragment, CustomersFragment, CustomerDetailFragment, RemindersFragment, ...
├── helpers/          # FirebaseHelper, PreferencesHelper, WarrantyNotificationHelper
├── models/           # Customer, Debt, Payment, Warranty
├── formatter/        # CurrencyTextWatcher
└── MainActivity.java # TabLayout: Home / Khách Hàng / Nhắc Nhở / Xuất file
```

**Firebase Firestore collections:** `customers` · `debts` · `payments` · `warranties`

---

## 🛠️ Công nghệ sử dụng

- **Android SDK** — minSdk 26, targetSdk 36
- **Java 11**
- **Firebase Authentication** — đăng nhập email/password
- **Firebase Firestore** — đồng bộ dữ liệu thời gian thực
- **Supabase Storage** — lưu trữ ảnh (avatar, ảnh nợ)
- **OkHttp3** — HTTP client
- **Glide** — load và cache ảnh
- **Apache POI** — xuất file Excel
- **Material Design 3** — RecyclerView, ViewPager2, TabLayout, CardView

---

## 🚀 Cài đặt & Chạy

### Yêu cầu
- Android Studio Hedgehog trở lên
- JDK 11+
- Thiết bị/emulator Android API 26+

### Các bước

```bash
# 1. Clone repository
git clone https://github.com/tunglam1803/customer-ledger-app.git

# 2. Mở dự án bằng Android Studio
# 3. Sync Project with Gradle Files
# 4. Run app (Shift + F10)
```

> **Lưu ý:** Dự án cần kết nối Firebase. Đảm bảo file `google-services.json` đã được đặt vào thư mục `app/`.

---

## 📱 Hướng dẫn sử dụng

1. **Đăng nhập** bằng email/password.
2. **Thêm khách hàng** từ tab *Khách Hàng* → nút ➕.
3. **Vào chi tiết khách hàng** để quản lý:
   - Tab **"Lịch sử nợ"** — thêm/sửa/xóa/thanh toán khoản nợ.
   - Tab **"Lịch sử thanh toán"** — xem lịch sử các lần trả.
   - Tab **"Bảo hành"** → nhấn **"Thêm BH"** để ghi nhận bảo hành sản phẩm.
4. **Nhắc nhở** — tab *Nhắc Nhở* hiển thị nợ sắp/đã quá hạn.
5. **Xuất file** — tab *Xuất file* hoặc nút Export trong chi tiết khách hàng.

---

[//]: # (## 🤝 Đóng góp)

[//]: # ()
[//]: # (Mọi đóng góp, báo lỗi hoặc đề xuất tính năng đều được hoan nghênh!)

[//]: # ()
[//]: # (1. Fork repository.)

[//]: # (2. Tạo branch mới: `git checkout -b feature/ten-tinh-nang`.)

[//]: # (3. Commit thay đổi: `git commit -m "feat: mô tả thay đổi"`.)

[//]: # (4. Push và tạo Pull Request.)

---

## 📄 License

Dự án phát hành theo giấy phép [MIT](LICENSE).
