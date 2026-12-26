# Hệ thống Quản lý bán hàng Cửa hàng Đồ thể thao

Dự án `sport-store-management-system` tách biệt Backend REST API và Frontend Angular để quản lý danh mục sản phẩm thể thao, tồn kho, đơn hàng, khách hàng và người dùng.

## Thông tin nhóm

| Vai trò | Họ và tên |
| --- | --- |
| Thành viên 1 | `[Tên thành viên 1]` |
| Thành viên 2 | `[Tên thành viên 2]` |
| Thành viên 3 | `[Tên thành viên 3]` |

## Công nghệ

| Công nghệ | Phiên bản |
| --- | --- |
| Java | 17 |
| Spring Boot | 3.2.12 |
| Salespoint Framework | 8.0.0 |
| Angular | 18.x |
| TypeScript | 5.5.x |
| Bootstrap / Bootstrap Icons | 5.3.x / 1.11.x |
| Cơ sở dữ liệu | MariaDB 10.4.32 trên XAMPP, kết nối qua MySQL Connector/J |
| Maven / npm | 3.9.x / tương thích |

## Cấu trúc thư mục

```text
sport-store-management-system/
├── docs/
├── database/
├── Backend/
│   ├── pom.xml
│   └── src/main/
└── Frontend/
    ├── package.json
    └── src/app/
```

## Chạy với XAMPP

1. Cài JDK 17, Maven và Node.js/npm. Khởi động **MySQL** trong XAMPP Control Panel. Bật **Apache** nếu cần mở phpMyAdmin.
2. Dùng database `sport_store` nếu bảng `users` dùng `id VARCHAR(36)` và có các bảng `products`, `product_variants`, `inventory`. Với database mới, nhập [database/sport_store.sql](database/sport_store.sql) một lần bằng phpMyAdmin. File `database/init.sql` là schema nguyên mẫu dùng ID số.
   Với schema UUID đã tạo từ trước, chọn database `sport_store` trong phpMyAdmin và chạy các script còn thiếu trong [database/migrations](database/migrations) theo thứ tự `add_shoes_category.sql`, `add_catalog_sports.sql`, `add_catalog_brands.sql` và `add_cart_item_selection.sql` trước khi chạy backend mới.
3. Backend mặc định kết nối `localhost:3306/sport_store` bằng tài khoản `root`, mật khẩu để trống. Đặt `DB_USERNAME`, `DB_PASSWORD` hoặc `DB_URL` trong terminal nếu XAMPP dùng cấu hình khác. Hibernate chạy với `ddl-auto=none`.
4. Chạy backend.

```bash
cd Backend
mvn spring-boot:run
```

5. Chạy frontend ở terminal khác.

```bash
cd Frontend
npm install
npm start
```

6. Backend chạy tại `http://localhost:8080` và frontend tại `http://localhost:4200`. Mở `/register` để tạo tài khoản Buyer và `/shop` để xem sản phẩm.

## Khôi phục UUID cho tài khoản

Nếu đã áp dụng bản thử nghiệm đổi `users.id` sang ID số, dừng backend, sao lưu database `sport_store` rồi chạy [script khôi phục UUID](database/migrations/restore_users_uuid.sql). Trong CMD, đứng tại thư mục gốc dự án và chạy lệnh sau nếu XAMPP dùng tài khoản `root` với mật khẩu trống.

```cmd
"C:\xampp\mysql\bin\mysql.exe" --user=root --database=sport_store < database\migrations\restore_users_uuid.sql
```

Script đưa UUID gốc về cột `users.id`, chuyển lại bốn khóa ngoại và bỏ cột `legacy_uuid`. Tài khoản mới chỉ có ID số được cấp UUID. Nếu tài khoản đó đã có đơn online, script dừng trước khi sửa bảng để bảo toàn cơ chế nhận diện yêu cầu đặt đơn gửi lại. Khởi động backend sau khi khôi phục thành công.

## Đăng ký và đăng nhập theo vai trò

| Vai trò | Cách tạo tài khoản | Trang sau khi đăng nhập |
| --- | --- | --- |
| Buyer | Tự đăng ký tại `/register`, sau đó nhập tài khoản tại `/login`. | `/shop` |
| Seller | Admin tạo tại `/admin/users`. | `/seller/pos` |
| Admin | Khởi tạo Admin đầu tiên theo lệnh bên dưới. Admin có thể tạo thêm tài khoản tại `/admin/users`. | `/admin/dashboard` |

`/shop` là trang chủ Buyer. `/seller/pos` mở màn hình tra cứu tồn kho và `/admin/dashboard` mở màn hình quản lý sản phẩm của Admin.

Khi database chưa có Admin, khởi động backend từ thư mục `Backend` bằng PowerShell như sau. Tên đăng nhập mặc định là `admin`. Mật khẩu cần ít nhất 12 ký tự.

```powershell
$env:SPORTSTORE_BOOTSTRAP_ADMIN_ENABLED = 'true'
$env:SPORTSTORE_BOOTSTRAP_ADMIN_EMAIL = Read-Host 'Email quản trị viên'
$adminPassword = Read-Host 'Mật khẩu quản trị viên' -AsSecureString
$env:SPORTSTORE_BOOTSTRAP_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $adminPassword).Password
try {
  mvn.cmd spring-boot:run
} finally {
  Remove-Item Env:SPORTSTORE_BOOTSTRAP_ADMIN_ENABLED, Env:SPORTSTORE_BOOTSTRAP_ADMIN_EMAIL, Env:SPORTSTORE_BOOTSTRAP_ADMIN_PASSWORD -ErrorAction SilentlyContinue
  Remove-Variable adminPassword -ErrorAction SilentlyContinue
}
```

Mở `/login` để đăng nhập và chọn **Tài khoản** để tạo Seller. Biến `SPORTSTORE_BOOTSTRAP_ADMIN_USERNAME` cho phép chọn tên khác khi `admin` đã được sử dụng. Sau lần tạo đầu tiên, dùng lệnh chạy backend thông thường.

## Demo sản phẩm

Trang `/shop` lấy sản phẩm từ XAMPP. Sau khi trỏ backend tới một database thử nghiệm, chạy các lệnh PowerShell sau trong thư mục `Backend` để tạo tài khoản và danh mục mẫu.

```powershell
$env:SPORTSTORE_SEED_DEMO = 'true'
mvn spring-boot:run
```

Xem [hợp đồng API Buyer](docs/buyer-api.md) để kiểm tra luồng đặt đơn.
