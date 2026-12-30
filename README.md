# Sport Store Management System

Ứng dụng quản lý cửa hàng đồ thể thao, gồm REST API viết bằng Spring Boot và giao diện Angular. Backend đọc sản phẩm, người dùng, tồn kho, phiếu nhập và đơn hàng từ MySQL `sport_store`.

> **Nhánh tích hợp:** Seller đăng sản phẩm, quản lý tồn và đơn của gian hàng; Admin xem, kiểm tra, sửa và ngừng kinh doanh sản phẩm.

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
├── database/
│   ├── migrations/
│   └── sport_store.sql
└── Backend/uploads/images/  # Nơi lưu ảnh sản phẩm đã tải lên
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

File tạo schema mới, không phải migration và không nên chạy trên database đã có dữ liệu. Với database ID số hiện có, chỉ chạy các migration chưa được áp dụng: `add_product_seller_owner.sql`, `add_product_sales_channel.sql`, `add_order_item_base_price_snapshot.sql` và `add_inventory_suppliers.sql`. Migration nhà cung cấp tạo bảng quan hệ sản phẩm, giữ lịch sử tên nhà cung cấp và nối lại sản phẩm từ các phiếu nhập cũ. Migration giá nhập chụp giá vốn trên các đơn mới; đơn cũ không được cập nhật hồi tố. Sản phẩm hiện có mặc định được bán online và tại quầy; seller có thể chọn một kênh hoặc cả hai khi tạo/cập nhật sản phẩm. Các ảnh tải lên được lưu trong `Backend/uploads/images` (có thể đổi bằng `UPLOAD_IMAGE_DIR`). Xem [các migration cho giỏ hàng, đơn mua và SePay](docs/buyer-api.md#cập-nhật-cơ-sở-dữ-liệu-featuredev-hiện-có) khi nâng cấp database đã dùng với `feature/dev`.

Database UUID của nhánh Buyer cũ cần giữ ở schema riêng. Để chạy bản tích hợp song song, tạo schema ID số dưới tên khác (đổi tên trong các dòng `CREATE DATABASE` và `USE` của bản sao script), rồi trỏ `DB_URL` tới schema đó.

### 2. Cấu hình Backend

Backend đọc các biến môi trường:

| Biến | Mặc định | Mô tả |
|---|---|---|
| `DB_USERNAME` | `root` | Tài khoản MySQL |
| `DB_PASSWORD` | rỗng | Mật khẩu MySQL |
| `DB_URL` | `jdbc:mysql://localhost:3306/sport_store?useSSL=false&serverTimezone=UTC` | Địa chỉ schema tích hợp |

Địa chỉ MySQL mặc định là `localhost:3306/sport_store`; API chạy ở cổng `8080`. Hibernate đặt `ddl-auto=none`; cần chạy SQL trước khi khởi động, và backend không tự thay đổi schema. Có thể cấu hình các biến môi trường trước khi chạy. Ví dụ PowerShell:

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
- Sản phẩm seller tạo lưu chủ sở hữu trong `products.seller_id`; admin có thể xem, sửa và ngừng kinh doanh sản phẩm.
- `products.sales_channel` giới hạn mỗi sản phẩm ở kênh Online, POS hoặc cả hai; backend kiểm tra kênh khi tìm sản phẩm và tạo đơn.
- Sản phẩm seller cần ít nhất một biến thể có tồn ban đầu lớn hơn 0; nếu nhập giá riêng thì giá đó phải lớn hơn giá cơ bản.
- Giá cơ bản là giá nhập; seller dùng giá riêng làm giá tại quầy và giá online tự cộng 5%. Giá sản phẩm admin tự cộng 2% từ giá nhập.
- Báo cáo admin tính toàn bộ doanh thu sản phẩm admin và 5% phí trên đơn online seller; đơn POS seller không được tính là doanh thu admin. Seller nhận doanh thu online sau khi trừ 5% và doanh thu POS đầy đủ.
- Giá nhập được chụp lại trên từng dòng đơn mới để biểu đồ seller tính lãi theo giá tại thời điểm bán; các đơn cũ không có ảnh chụp giá vốn sẽ được đánh dấu chưa đầy đủ.
- Seller chỉ xem/sửa/ngừng bán sản phẩm của mình, quản lý tồn kho của sản phẩm mình bán và xử lý đơn/khách hàng thuộc gian hàng.
- Đơn online chỉ chứa sản phẩm của một seller để đảm bảo phân quyền seller và hạch toán người bán nhất quán.
- Tồn kho lưu trong `inventory` và đồng bộ với `unique_inventory_item` của Salespoint Framework.
- Tạo/cập nhật sản phẩm đồng bộ biến thể với Salespoint catalog và tạo tồn kho Salespoint tương ứng.
- API tải ảnh JPEG/PNG/WebP/GIF lưu dưới `Backend/uploads/images` và trả đường dẫn ảnh để hiển thị trên giao diện.
- Báo cáo doanh thu hỗ trợ tuần/tháng/năm/khoảng ngày tùy chọn, chỉ tính đơn `COMPLETED`, tách `ONLINE`/`POS`, tính chi phí nhập, lợi nhuận, số đơn và giá trị đơn trung bình; biểu đồ tháng gom theo các khoảng ngày 1–10, 11–20 và 21–cuối tháng.
- Báo cáo hiển thị tối đa 5 sản phẩm bán chạy; danh sách sản phẩm hỗ trợ `sort=best_selling` và trả số lượng đã bán theo kỳ.
- Dashboard admin tổng hợp doanh thu/lợi nhuận toàn thời gian và hiển thị 5 đơn ONLINE `PENDING` mới nhất; API dashboard và danh sách đơn chờ đều yêu cầu ADMIN.
- Có API tra cứu/lọc sản phẩm và lấy chi tiết; seller tạo sản phẩm mới, admin/seller sửa hoặc ngừng kinh doanh theo quyền sở hữu.
- Có API tìm kiếm và tạo hồ sơ khách hàng tại quầy.
- Có API đăng nhập/đăng ký; đăng ký tạo tài khoản Customer và hồ sơ khách hàng.
- Có API quản lý tài khoản và báo cáo doanh thu cho admin.

### Frontend

| Đường dẫn | Mục đích | Trạng thái |
|---|---|---|
| `/shop` | Danh sách sản phẩm và bộ lọc tên, loại, môn thể thao, thương hiệu, size | Đã kết nối API |
| `/shop/product/:id` | Chi tiết, chọn size lấy từ các biến thể trong database và kiểm tra số lượng theo tồn | Đã kết nối API |
| `/login` | Đăng nhập, điều hướng theo vai trò | Đã kết nối API |
| `/register` | Đăng ký Customer | Đã kết nối API |
| `/admin/dashboard` | KPI, biểu đồ kinh doanh | Đã kết nối API |
| `/admin/orders` | Danh sách đơn ONLINE đang chờ xử lý | Đã kết nối API |
| `/admin/products` | Danh sách sản phẩm, giá nhập và giá online tính tự động | Đã kết nối API |
| `/admin/inventory` | Quản lý tồn kho và cảnh báo sắp hết hàng | Đã kết nối API |
| `/admin/imports` | Chọn nhà cung cấp, sản phẩm và biến thể từ dữ liệu đã lưu; lập phiếu nhập | Đã kết nối API |
| `/admin/suppliers` | Thêm nhà cung cấp, liên kết sản phẩm và xem các SKU/kích cỡ họ cung cấp | Đã kết nối API |
| `/admin/products/edit/:id` | Sửa sản phẩm | Đã kết nối API |
| `/admin/users` | Quản lý tài khoản | Đã kết nối API |
| `/admin/reports` | Doanh thu, chi phí nhập, lợi nhuận và top sản phẩm theo kỳ | Đã kết nối API |
| `/seller/products` | Danh sách sản phẩm của mình, tồn kho, thêm/sửa/ngừng bán và tải ảnh | Đã kết nối API |
| `/seller/customers` | Tìm và tạo khách hàng tại quầy | Đã kết nối API |
| `/seller/pos` | Bán hàng tại quầy từ danh sách sản phẩm của seller | Đã kết nối API |
| `/seller/sales-history` | Lọc lịch sử đơn online/tại quầy, người mua và chi tiết sản phẩm/giá | Đã kết nối API |
| `/contact` (buyer) | Danh sách đơn đã mua, lọc và nhắn tin với seller theo từng đơn | Đã kết nối API |

## REST API

Các endpoint hiện được khai báo dưới `/api`.

| Method | Endpoint | Mô tả |
|---|---|---|
| `POST` | `/auth/login` | Đăng nhập bằng `username`, `password` |
| `POST` | `/auth/register` | Đăng ký Customer: `username`, `password`, `fullName`, `phone`, `email` |
| `GET` | `/products` | Danh sách sản phẩm đang hoạt động |
| `GET` | `/products?name=...&type=...&sport=...&size=...&brand=...` | Lọc sản phẩm; tên tìm gần đúng, các bộ lọc còn lại so khớp không phân biệt hoa thường |
| `GET` | `/products?sort=best_selling&period=WEEK\|MONTH\|YEAR\|CUSTOM&from=YYYY-MM-DD&to=YYYY-MM-DD` | Sắp xếp theo số lượng bán; `from`/`to` bắt buộc cho `CUSTOM` |
| `GET` | `/products/{id}` | Chi tiết sản phẩm |
| `GET` | `/sports` | Danh mục môn thể thao |
| `POST` | `/products` | Tạo sản phẩm kèm danh sách `variants` |
| `PUT` | `/products/{id}` | Cập nhật thông tin sản phẩm và danh sách biến thể |
| `DELETE` | `/products/{id}` | Ngừng kinh doanh (đặt `active=false`, không xóa dữ liệu) |
| `GET` | `/inventory` | Danh sách biến thể và tồn kho |
| `GET` | `/inventory/product/{productId}` | Biến thể/tồn kho của một sản phẩm |
| `PUT` | `/inventory/{variantId}?stock={number}` | Cập nhật tồn kho; từ chối số âm |
| `GET/POST` | `/inventory-imports` | Xem phiếu nhập và giữ tương thích với API tạo phiếu cũ (admin) |
| `POST` | `/admin/imports` | Tạo phiếu nhập với các dòng `EXISTING` hoặc `NEW`; gửi `Idempotency-Key` để chống lặp |
| `GET` | `/admin/imports/suppliers` | Danh sách nhà cung cấp đã dùng, đã trim và sắp xếp (admin) |
| `GET/POST` | `/admin/suppliers` | Liệt kê và thêm nhà cung cấp (admin) |
| `GET` | `/admin/suppliers/products` | Danh sách sản phẩm đang kinh doanh để liên kết (admin) |
| `GET/POST` | `/admin/suppliers/{supplierId}/products` | Xem/liên kết sản phẩm và các biến thể của nhà cung cấp (admin) |
| `GET` | `/admin/users` | Danh sách tài khoản (admin) |
| `PATCH` | `/admin/users/{id}/status` | Khóa/mở tài khoản, đồng bộ `is_active` và `enabled` |
| `GET` | `/admin/inventory/low-stock` | Danh sách tồn kho dưới ngưỡng (admin) |
| `GET` | `/admin/dashboard/summary` | KPI tổng doanh thu, số đơn hoàn tất, chi phí nhập, lợi nhuận ước tính và 5 đơn ONLINE chờ mới nhất (admin) |
| `GET` | `/admin/dashboard/pending-orders` | Danh sách đơn ONLINE `PENDING` để xem trên trang đơn hàng (admin) |
| `GET` | `/admin/reports/revenue?period=WEEK\|MONTH\|YEAR\|CUSTOM&from=YYYY-MM-DD&to=YYYY-MM-DD` | Mặc định `MONTH`; trả doanh thu theo kênh, chi phí nhập, lợi nhuận, số đơn, trung bình đơn, biểu đồ và top 5 (admin; `from`/`to` bắt buộc cho `CUSTOM`) |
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

### Kiểm thử phân hệ Admin

Từ thư mục gốc:

```powershell
Set-Location Backend
mvn test
Set-Location ..\Frontend
npm run build
```

Integration test dùng H2 để kiểm tra phân quyền admin, sản phẩm/Salespoint, nhập kho lặp cùng `Idempotency-Key`, khóa/mở tài khoản và tổng hợp doanh thu.

Để kiểm tra thủ công trên MySQL sau khi nhập một phiếu:

```sql
SELECT i.variant_id, i.quantity, u.quantity_amount AS salespoint_quantity
FROM inventory i
JOIN product_variants v ON v.id = i.variant_id
JOIN unique_inventory_item u ON u.product_product_id = v.salespoint_product_id;

SELECT variant_id, quantity
FROM inventory
WHERE quantity < 0;
```

Gửi cùng một `POST /api/inventory-imports` hai lần với chung header `Idempotency-Key`: lần đầu trả `201`, lần sau trả `409`; tồn kho chỉ tăng một lần.

## Bảo mật và lưu ý

- Frontend có `adminGuard` và `sellerGuard` để giới hạn điều hướng giao diện. Đây **không** phải biện pháp bảo vệ API.
- Angular xác thực bằng cookie phiên và CSRF; các client API dùng Bearer JWT vẫn được hỗ trợ. Xem [tài liệu Buyer](docs/buyer-api.md) để thử giỏ và đặt hàng.
- CORS cho phép `http://localhost:4200` và `http://127.0.0.1:4200`.
- Đổi khóa JWT mặc định và cấu hình thông tin MySQL qua biến môi trường trước khi triển khai thật.

## Khắc phục sự cố

- **Không kết nối được MySQL:** kiểm tra MySQL đang chạy, database `sport_store` tồn tại, cổng `3306` đúng và `DB_USERNAME`/`DB_PASSWORD` hợp lệ.
- **Hibernate báo thiếu bảng/cột:** xác nhận database được tạo theo `database/sport_store.sql`.
- **Frontend không gọi được API:** xác nhận Backend đang chạy ở cổng `8080`, URL trong `environment.ts` đúng và origin là `http://localhost:4200`.
- **Cổng đã được sử dụng:** đổi `server.port` trong `application.properties` hoặc giải phóng cổng đang bị chiếm.
