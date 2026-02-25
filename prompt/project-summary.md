# Tổng quan dự án: customer-ledger-app

## 1. Mục đích & Chức năng tổng thể
Ứng dụng Android quản lý sổ nợ và bảo hành khách hàng. Người dùng có thể đăng nhập, quản lý danh sách khách hàng, theo dõi các khoản nợ và thanh toán, ghi nhận thông tin bảo hành sản phẩm, nhận nhắc nhở tự động, và xuất dữ liệu ra Excel/PDF. Dữ liệu đồng bộ lên Firebase Firestore theo thời gian thực.

---

## 2. Kiến trúc & Cấu trúc thư mục

```
app/src/main/java/.../
├── activity/
│   ├── LoginActivity.java          # Màn hình đăng nhập (Firebase Auth)
│   ├── CustomerDetailActivity.java # Khung chứa CustomerDetailFragment
│   └── SettingsActivity.java       # Cài đặt ứng dụng
├── adapters/
│   ├── CustomerAdapter.java        # Danh sách khách hàng
│   ├── DebtAdapter.java            # Danh sách khoản nợ
│   ├── PaymentAdapter.java         # Danh sách thanh toán
│   ├── ReminderAdapter.java        # Danh sách nhắc nhở
│   ├── WarrantyAdapter.java        # Danh sách bảo hành (badge màu trạng thái)
│   └── MainPagerAdapter.java       # ViewPager2 tabs chính
├── fragment/
│   ├── HomeFragment.java           # Trang chủ: thống kê tổng nợ/đã trả/còn lại
│   ├── CustomersFragment.java      # Danh sách khách hàng + tìm kiếm
│   ├── CustomerDetailFragment.java # Chi tiết KH: thông tin, nợ, thanh toán, bảo hành
│   ├── RemindersFragment.java      # Các khoản nợ sắp/đã quá hạn
│   ├── ExportFragment.java         # Xuất toàn bộ dữ liệu (Excel/PDF)
│   ├── AddCustomerDialogFragment.java
│   ├── AddDebtDialogFragment.java
│   └── PaymentDialogFragment.java
├── helpers/
│   ├── FirebaseHelper.java         # CRUD: customers, debts, payments, warranties
│   ├── PreferencesHelper.java      # Lưu trạng thái đăng nhập (SharedPreferences)
│   └── WarrantyNotificationHelper.java # Gửi thông báo bảo hành sắp/đã hết hạn
├── models/
│   ├── Customer.java               # id, user_id, name, phone, address, description, avatar, created_at, updated_at
│   ├── Debt.java                   # id, customer_id, user_id, amount, status, description, due_date, imageUrl, created_at, updated_at
│   ├── Payment.java                # id, customerId, user_id, debtId, amount, paidDate, note
│   └── Warranty.java               # id, customer_id, user_id, product_name, description, start_date, end_date, status, created_at, updated_at
├── formatter/
│   └── CurrencyTextWatcher.java    # Format số tiền khi nhập
├── MainActivity.java               # Điều phối TabLayout (Home / Khách Hàng / Nhắc Nhở / Xuất file)
├── MyApp.java                      # Khởi tạo Firebase toàn cục
└── ToastUtils.java                 # Hiển thị Toast helper
```

---

## 3. Các chức năng chính

### a. Đăng nhập & xác thực
- Firebase Authentication (email/password).
- Lưu trạng thái đăng nhập qua `PreferencesHelper` (SharedPreferences).
- Chưa đăng nhập → chuyển về `LoginActivity`.

### b. Quản lý khách hàng
- Thêm/sửa/xóa khách hàng; tìm kiếm theo tên/số điện thoại.
- Avatar upload lên **Supabase Storage**.
- Model `Customer`: id, user_id, name, phone, address, description, avatar, created_at, updated_at.
- Xóa khách hàng sẽ cascade xóa toàn bộ debts, payments, warranties liên quan.

### c. Quản lý khoản nợ
- Thêm/sửa/xóa khoản nợ cho từng khách hàng.
- Đính kèm ảnh minh chứng (upload lên Supabase Storage).
- Trạng thái: `unpaid` / `paid`.
- Model `Debt`: id, customer_id, user_id, amount, status, description, due_date, imageUrl, created_at, updated_at.

### d. Quản lý thanh toán
- Ghi nhận thanh toán theo từng khoản nợ.
- Tự động cập nhật trạng thái nợ sang `paid` khi đã trả đủ (logic FIFO).
- Model `Payment`: id, customerId, user_id, debtId, amount, paidDate, note.

### e. Bảo hành sản phẩm (MỚI)
- Ghi nhận bảo hành theo từng khách hàng: tên sản phẩm, ngày bắt đầu, ngày hết hạn, mô tả.
- Badge trạng thái tự tính theo thời gian thực: **Còn hạn** (xanh) / **Sắp hết hạn ≤7 ngày** (cam) / **Hết hạn** (đỏ).
- Thêm/sửa/xóa bảo hành qua dialog trong tab "Bảo hành" của màn hình chi tiết khách hàng.
- Firestore collection: `warranties`.
- Model `Warranty`: id, customer_id, user_id, product_name, description, start_date, end_date, status, created_at, updated_at.

### f. Nhắc nhở
- `RemindersFragment` liệt kê các khoản nợ sắp đến hạn/quá hạn.
- `WarrantyNotificationHelper` gửi **notification hệ thống** mỗi khi mở app nếu có bảo hành sắp hết hạn (≤7 ngày) hoặc đã hết hạn. Yêu cầu quyền POST_NOTIFICATIONS (Android 13+).

### g. Xuất dữ liệu
- Xuất Excel (Apache POI - `.xlsx`) và PDF (PdfDocument) cho từng khách hàng.
- Lưu vào thư mục Downloads của thiết bị.

### h. Thống kê tổng quan (HomeFragment)
- Tổng nợ, tổng đã thu, còn lại trên toàn bộ khách hàng.
- Danh sách khách hàng nổi bật theo dư nợ.

---

## 4. Firestore Collections

| Collection    | Mô tả |
|---------------|-------|
| `customers`   | Thông tin khách hàng |
| `debts`       | Khoản nợ, filter theo `customer_id` & `user_id` |
| `payments`    | Thanh toán, filter theo `customerId` & `user_id` |
| `warranties`  | Bảo hành, filter theo `customer_id` & `user_id` |

Tất cả collections đều lọc theo `user_id` để đảm bảo dữ liệu độc lập giữa các tài khoản.

---

## 5. Màn hình chi tiết khách hàng (CustomerDetailFragment)

3 tab:
1. **Lịch sử nợ** — danh sách khoản nợ, nhấn để xem/sửa/thanh toán/xóa.
2. **Lịch sử thanh toán** — lịch sử các lần thanh toán.
3. **Bảo hành** — danh sách bảo hành, nút "Thêm BH" xuất hiện khi chọn tab này.

---

## 6. Công nghệ sử dụng
- Android SDK min 26, targetSdk 36, Java 11
- Firebase Authentication, Firebase Firestore
- Supabase Storage (upload ảnh nợ và avatar)
- OkHttp3 (HTTP client cho Supabase)
- Glide (load ảnh)
- Apache POI (xuất Excel)
- Material Design Components, RecyclerView, ViewPager2, TabLayout, CardView

---

## 7. Luồng hoạt động chính
1. Mở app → kiểm tra đăng nhập → nếu chưa: `LoginActivity`.
2. Đăng nhập → `MainActivity` (4 tab: Home / Khách Hàng / Nhắc Nhở / Xuất file).
3. `WarrantyNotificationHelper` chạy ngay sau đăng nhập để kiểm tra và gửi notification bảo hành.
4. Chọn khách hàng → `CustomerDetailActivity` → `CustomerDetailFragment` (3 tab).
5. Các thao tác CRUD đều qua `FirebaseHelper`, dữ liệu đồng bộ Firestore.

---
Tài liệu này phản ánh đúng mã nguồn thực tế tính đến ngày 25/02/2026.
