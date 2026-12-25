# Sport Store Management System

Ứng dụng quản lý cửa hàng đồ thể thao, gồm REST API viết bằng Spring Boot và giao diện Angular. Backend đọc sản phẩm, người dùng, tồn kho, phiếu nhập và đơn hàng từ MySQL `sport_store`.

> **Trạng thái:** Đây là phiên bản nền tảng phục vụ phát triển Sprint 1. Một số route/giao diện đã có nhưng nghiệp vụ tương ứng chưa hoàn thiện; xem [Tính năng hiện có và giới hạn](#tính-năng-hiện-có-và-giới-hạn).

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 17, Spring Boot 3.2.12, Spring Web, Spring Data JPA, Spring Security |
| Framework bán hàng | Salespoint Framework 8.0.0 |
| Database | MySQL 8 |
| Frontend | Angular 18, TypeScript 5.5, Standalone Components, Signals, RxJS |
| Giao diện | Bootstrap 5.3, Bootstrap Icons |
| Build | Maven, npm |

## Cấu trúc repository

```text
.
├── Backend/
│   ├── pom.xml
│   └── src/main/java/com/sportstore/
│       ├── catalog/       # Sản phẩm, biến thể size và API danh mục
│       ├── config/        # Cấu hình CORS và Spring Security
│       ├── customer/      # Entity, repository, API khách hàng
│       ├── inventory/     # API tồn kho theo biến thể
│       ├── order/         # Khung API/nghiệp vụ đơn hàng
│       └── user/          # Tài khoản và xác thực
├── Frontend/
│   ├── package.json
│   └── src/app/
│       ├── core/          # Guards, models, services
│       ├── features/      # Auth, catalog, customers, inventory, shop, POS
│       └── shared/        # Components dùng chung
└── database/
    └── sport_store.sql
```

## Yêu cầu cài đặt

- JDK 17
- Maven 3.8 trở lên
- Node.js và npm tương thích Angular 18
- MySQL 8

## Cài đặt và chạy local

### 1. Tạo database

Chạy file duy nhất `database/sport_store.sql` bằng MySQL Workbench hoặc MySQL CLI để tạo đầy đủ schema `sport_store` cho cài đặt mới. File bao gồm các bảng nghiệp vụ và bảng nội bộ Salespoint.

```bash
mysql -u root -p < database/sport_store.sql
```

File tạo schema mới, không phải migration và không nên chạy trên database đã có dữ liệu. Database hiện tại đã được chuyển sang ID số tự tăng; không cần chạy lại file này.

### 2. Cấu hình Backend

Backend đọc các biến môi trường:

| Biến | Mặc định | Mô tả |
|---|---|---|
| `DB_USERNAME` | `root` | Tài khoản MySQL |
| `DB_PASSWORD` | rỗng | Mật khẩu MySQL |

Địa chỉ MySQL mặc định là `localhost:3306/sport_store`; API chạy ở cổng `8080`. Có thể cấu hình các biến môi trường trước khi chạy. Ví dụ PowerShell:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "mat-khau-mysql-cua-ban"
```

Không ghi mật khẩu thật vào source code hoặc commit lên Git. Cấu hình hiện tại nằm trong `Backend/src/main/resources/application.properties`; Hibernate không tự sửa schema (`ddl-auto=none`).

### 3. Chạy Backend

Mở terminal tại thư mục repository:

```bash
cd Backend
mvn spring-boot:run
```

API base URL: `http://localhost:8080/api`.

### 4. Chạy Frontend

Mở terminal thứ hai:

```bash
cd Frontend
npm ci
npm start
```

Frontend: `http://localhost:4200`. API URL đang cấu hình trong `Frontend/src/environments/environment.ts` là `http://localhost:8080/api`.

### 5. Build

```bash
# Backend
cd Backend
mvn -DskipTests compile

# Frontend
cd Frontend
npm run build
```

`mvn -DskipTests compile` kiểm tra biên dịch Backend; `npm run build` tạo Angular production bundle.

## Tài khoản và dữ liệu mẫu

Backend không tự tạo tài khoản hoặc sản phẩm mẫu khi khởi động, tránh ghi thêm dữ liệu vào database hiện có. Đăng nhập bằng tài khoản đã lưu trong bảng `users`; quyền admin được quản lý từ trang quản trị.

## Chức năng hiện có và giới hạn

### Backend

- Sản phẩm và biến thể được đọc/ghi trực tiếp từ `products` và `product_variants`; ID là số tự tăng.
- Số lượng tồn kho được đọc/ghi từ `inventory`, không đồng bộ qua bảng tồn kho Salespoint.
- Có API tra cứu/lọc sản phẩm, lấy chi tiết, tạo/cập nhật và ngừng kinh doanh sản phẩm.
- Có API đọc tồn kho toàn bộ hoặc theo sản phẩm, cập nhật tồn kho một biến thể.
- Có API tìm kiếm và tạo hồ sơ khách hàng tại quầy.
- Có API đăng nhập/đăng ký; đăng ký tạo tài khoản Customer và hồ sơ khách hàng.
- Có API quản lý tài khoản, phiếu nhập kho và báo cáo doanh thu cho admin.

### Frontend

| Đường dẫn | Mục đích | Trạng thái |
|---|---|---|
| `/shop` | Danh sách sản phẩm và bộ lọc tên, loại, môn thể thao, thương hiệu, size | Đã kết nối API |
| `/shop/product/:id` | Chi tiết, chọn size và kiểm tra số lượng theo tồn | Đã kết nối API; nút giỏ hàng chưa tạo đơn |
| `/login` | Đăng nhập, điều hướng theo vai trò | Đã kết nối API |
| `/register` | Đăng ký Customer | Đã kết nối API |
| `/admin/products` | Danh sách và quản lý sản phẩm | Đã kết nối API |
| `/admin/products/new` | Tạo sản phẩm | Đã kết nối API |
| `/admin/products/edit/:id` | Sửa sản phẩm | Đã kết nối API |
| `/admin/inventory` | Tồn kho và phiếu nhập | Đã kết nối API |
| `/admin/users` | Tài khoản và báo cáo | Đã kết nối API |
| `/seller/products` | Tra cứu biến thể/tồn kho | Đã kết nối API |
| `/seller/customers` | Tìm và tạo khách hàng tại quầy | Đã kết nối API |
| `/seller/pos` | Route POS | Hiện đang hiển thị component tồn kho |

## REST API

Các endpoint hiện được khai báo dưới `/api`.

| Method | Endpoint | Mô tả |
|---|---|---|
| `POST` | `/auth/login` | Đăng nhập bằng `username`, `password` |
| `POST` | `/auth/register` | Đăng ký Customer: `username`, `password`, `fullName`, `phone`, `email` |
| `GET` | `/products` | Danh sách sản phẩm đang hoạt động |
| `GET` | `/products?name=...&type=...&sport=...&size=...&brand=...` | Lọc sản phẩm; tên tìm gần đúng, các bộ lọc còn lại so khớp không phân biệt hoa thường |
| `GET` | `/products/{id}` | Chi tiết sản phẩm |
| `GET` | `/sports` | Danh mục môn thể thao |
| `POST` | `/products` | Tạo sản phẩm kèm danh sách `variants` |
| `PUT` | `/products/{id}` | Cập nhật thông tin sản phẩm và danh sách biến thể |
| `DELETE` | `/products/{id}` | Ngừng kinh doanh (đặt `active=false`, không xóa dữ liệu) |
| `GET` | `/inventory` | Danh sách biến thể và tồn kho |
| `GET` | `/inventory/product/{productId}` | Biến thể/tồn kho của một sản phẩm |
| `PUT` | `/inventory/{variantId}?stock={number}` | Cập nhật tồn kho; từ chối số âm |
| `GET/POST` | `/inventory-imports` | Xem/tạo phiếu nhập kho (admin) |
| `GET` | `/admin/users` | Danh sách tài khoản (admin) |
| `GET` | `/admin/reports/revenue` | Báo cáo doanh thu (admin) |
| `GET` | `/customers?q={text}` | Tìm khách theo tên hoặc số điện thoại; bỏ `q` để lấy toàn bộ |
| `POST` | `/customers` | Tạo khách tại quầy, mặc định hạng `STANDARD` và `userId=null` |

Ví dụ tạo sản phẩm:

```json
{
  "name": "Áo bóng đá mẫu",
  "type": "CLOTHING",
  "sport": "Bóng đá",
  "brand": "SportX",
  "description": "Áo thể thao",
  "basePrice": 500000,
  "imageUrl": "https://example.com/product.jpg",
  "variants": [
    {
      "sku": "SPORTX-AO-M",
      "sizeLabel": "M",
      "priceOverride": 500000,
      "stock": 10
    },
    {
      "sku": "SPORTX-AO-L",
      "sizeLabel": "L",
      "priceOverride": 500000,
      "stock": 8
    }
  ]
}
```

## Salespoint integration

Backend keeps `products` and `product_variants` as the canonical catalog because the existing Admin, Buyer and Seller flows depend on numeric product/variant IDs, per-size SKU and optional variant pricing. `SalespointCatalogAdapter` synchronizes each active variant to a Salespoint `SportCatalogItem` and stores its Salespoint identifier in `product_variants.salespoint_product_id`.

The `inventory` table remains the stock source of truth. It includes the variant key and low-stock threshold used by current Admin and Seller APIs; Salespoint `UniqueInventory` is not used for stock reads or writes. Orders and user accounts also remain on the application's existing `orders`/`order_items` and `users` models. Salespoint 8.0.0's `OrderManagement` and `UserAccountManagement` are not activated because those would require wider changes to the current JWT security flow, schemas and order lifecycle.

## Database

`database/sport_store.sql` là schema chuẩn: các ID chính và khóa ngoại đều dùng số tự tăng/số nguyên; sản phẩm nằm trong `products`, số lượng tồn trong `inventory`. Hibernate dùng `ddl-auto=none` để không tự thay đổi schema hoặc dữ liệu.

Backend đọc trực tiếp các bảng `users`, `products`, `product_variants`, `inventory`, `inventory_imports`, `orders` và các bảng liên quan; `ProductVariant.stock` chỉ là giá trị API được nạp từ `inventory`.

## Bảo mật và lưu ý

- Frontend có `adminGuard` và `sellerGuard` để giới hạn điều hướng giao diện. Đây **không** phải biện pháp bảo vệ API.
- Backend xác thực JWT và phân quyền các API quản trị theo role; frontend tự gửi token trong request.
- CORS cho phép `http://localhost:4200` và `http://127.0.0.1:4200`.
- Đổi khóa JWT mặc định và cấu hình thông tin MySQL qua biến môi trường trước khi triển khai thật.

## Khắc phục sự cố

- **Không kết nối được MySQL:** kiểm tra MySQL đang chạy, database `sport_store` tồn tại, cổng `3306` đúng và `DB_USERNAME`/`DB_PASSWORD` hợp lệ.
- **Hibernate báo thiếu bảng/cột:** xác nhận database được tạo theo `database/sport_store.sql`.
- **Frontend không gọi được API:** xác nhận Backend đang chạy ở cổng `8080`, URL trong `environment.ts` đúng và origin là `http://localhost:4200`.
- **Cổng đã được sử dụng:** đổi `server.port` trong `application.properties` hoặc giải phóng cổng đang bị chiếm.
