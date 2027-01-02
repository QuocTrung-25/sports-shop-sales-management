# Báo cáo chi tiết hệ thống quản lý cửa hàng đồ thể thao

## 1. Tóm tắt

Đây là hệ thống quản lý và bán hàng đồ thể thao gồm:

- Backend REST API bằng Java 17 và Spring Boot 3.2.12.
- Frontend Angular 18 với Standalone Components và Bootstrap 5.
- Cơ sở dữ liệu MySQL/MariaDB tên `sport_store`.
- Tích hợp Salespoint Framework 8.0.0 cho Catalog và Inventory.
- Ba vai trò chính: `ROLE_ADMIN`, `ROLE_SELLER`, `ROLE_CUSTOMER`.

Hệ thống hỗ trợ quản trị sản phẩm, tồn kho, nhập hàng, nhà cung cấp, tài khoản, đơn hàng, giỏ hàng, đánh giá, yêu thích, tin nhắn hỗ trợ, báo cáo và thanh toán SePay Sandbox.

Các kết luận trong báo cáo được đối chiếu với mã nguồn và script cơ sở dữ liệu. Báo cáo không dùng số liệu mẫu hay số liệu giả để mô tả tình trạng vận hành hiện tại. Khi đề cập dữ liệu trong SQL dump, báo cáo ghi rõ đó là dữ liệu snapshot có trong file đính kèm, không phải dữ liệu thống kê thời điểm thực tế của môi trường triển khai.

## 2. Phạm vi xác minh

Phân tích được thực hiện trên:

- Commit `148bb73f47e057be53ede0d74536a944cd096c71`, nội dung merge `gộp feature/dev bản hoan thanh du an vào main`.
- Nhánh `main` đã được đẩy lên remote `origin/main` và đồng bộ với local `main`.
- Backend tại thư mục `Backend/`.
- Frontend tại thư mục `Frontend/`.
- Schema tại `database/sport_store.sql`.
- SQL dump snapshot do người dùng cung cấp: `sport_store (5).sql`.

Các nguồn chính:

| Chủ đề | File nguồn |
|---|---|
| Công nghệ và hướng dẫn chạy | [README.md](../README.md) |
| Dependency Backend | [Backend/pom.xml](../Backend/pom.xml) |
| Định tuyến Angular | [Frontend/src/app/app.routes.ts](../Frontend/src/app/app.routes.ts) |
| Cấu hình Backend | [Backend/src/main/resources/application.properties](../Backend/src/main/resources/application.properties) |
| Phân quyền API | [Backend/src/main/java/com/sportstore/config/SecurityConfig.java](../Backend/src/main/java/com/sportstore/config/SecurityConfig.java) |
| Schema chính | [database/sport_store.sql](../database/sport_store.sql) |
| Tài liệu API Buyer | [docs/buyer-api.md](buyer-api.md) |

## 3. Kiến trúc

```mermaid
flowchart LR
    Browser[Trình duyệt Angular] -->|HTTP/HTTPS| API[Spring Boot REST API]
    API -->|JPA/JDBC| DB[(MySQL sport_store)]
    API -->|Salespoint Catalog/Inventory| SP[Salespoint Framework 8]
    API -->|Sandbox IPN/checkout| SePay[SePay Sandbox]
    SP --> DB
```

### 3.1 Backend

- Java 17.
- Spring Boot 3.2.12.
- Spring Web cho REST API.
- Spring Data JPA cho truy cập dữ liệu.
- Spring Security cho đăng nhập, session, JWT và phân quyền.
- Salespoint Framework 8.0.0.
- BCrypt để mã hóa mật khẩu.
- Maven làm công cụ build.

### 3.2 Frontend

- Angular 18.
- TypeScript 5.5.
- Standalone Components.
- Reactive Forms.
- Signals/RxJS.
- Bootstrap 5.3 và Bootstrap Icons.
- Angular Router và route guards.
- npm làm công cụ quản lý dependency/build.

### 3.3 Cơ sở dữ liệu

- MySQL 8 được ghi trong tài liệu.
- SQL dump snapshot do MariaDB 10.4.32 tạo.
- Hibernate cấu hình `ddl-auto=none`.
- Schema được cập nhật bằng SQL, không để Hibernate tự tạo hoặc sửa bảng.
- API chạy mặc định ở cổng `8080`.
- Frontend chạy mặc định ở cổng `4200`.

## 4. Vai trò và phân quyền

Vai trò được lưu trong `users.role` bằng enum:

- `ROLE_CUSTOMER`: mua hàng online, giỏ hàng, yêu thích, đánh giá và hỗ trợ đơn.
- `ROLE_SELLER`: quản lý gian hàng, sản phẩm của mình, khách hàng tại quầy, tồn kho và đơn liên quan.
- `ROLE_ADMIN`: quản lý toàn bộ danh mục, tài khoản, nhà cung cấp, nhập kho, tồn kho và báo cáo.

Backend có hai cơ chế xác thực:

1. Phiên trình duyệt bằng HTTP session và CSRF.
2. Bearer JWT cho các client API.

`SecurityConfig`:

- Cho phép công khai đăng nhập, đăng ký, CSRF, danh mục sản phẩm, môn thể thao, thương hiệu và hình ảnh.
- Yêu cầu Customer cho giỏ hàng, yêu thích, đơn online và thanh toán của khách.
- Yêu cầu Admin/Seller cho các API nhân viên và Seller.
- Yêu cầu quyền cụ thể cho quản lý tài khoản, nhập kho, báo cáo, sản phẩm Admin và tồn kho Admin.

Frontend có guard điều hướng. Guard là kiểm tra trải nghiệm giao diện, không thay thế kiểm tra quyền của backend.

## 5. Cấu trúc dữ liệu

SQL dump được cung cấp chứa 25 bảng. Các bảng được nhóm theo nghiệp vụ như sau.

### 5.1 Tài khoản và khách hàng

| Bảng | Vai trò |
|---|---|
| `users` | Tài khoản, vai trò, trạng thái hoạt động và thông tin liên hệ |
| `customers` | Hồ sơ khách hàng, hạng thành viên và tổng chi tiêu |

Quan hệ:

- `users 1-1 customers` bằng `customers.user_id`.
- `customers.user_id` có thể `NULL`.
- `users.role` quyết định quyền truy cập.

### 5.2 Danh mục và sản phẩm

| Bảng | Vai trò |
|---|---|
| `sports` | Môn thể thao |
| `brands` | Thương hiệu |
| `categories` | Danh mục chữ |
| `products` | Sản phẩm nghiệp vụ |
| `product_variants` | Kích cỡ, SKU và giá riêng |

Quan hệ chính:

- `sports 1-n products`.
- `brands 1-n products` bằng tên thương hiệu.
- `users 1-n products.seller_id`.
- `products 1-n product_variants`.
- Một variant chỉ thuộc một product.

Danh mục nghiệp vụ hiện dùng `products` và `product_variants`. Đúng nguyên tắc snapshot: ID số được dùng cho API ứng dụng.

### 5.3 Tồn kho và nhập hàng

| Bảng | Vai trò |
|---|---|
| `inventory` | Tồn kho hiện tại theo biến thể |
| `suppliers` | Nhà cung cấp |
| `supplier_products` | Liên kết nhà cung cấp và sản phẩm |
| `inventory_imports` | Phiếu nhập |
| `inventory_import_items` | Chi tiết từng dòng nhập |

Quan hệ chính:

- `product_variants 1-1 inventory`.
- `suppliers 1-n supplier_products n-1 products`.
- `inventory_imports 1-n inventory_import_items`.
- `users 1-n inventory_imports.created_by`.
- `suppliers 1-n inventory_imports.supplier_id`.
- `product_variants 1-n inventory_import_items`.

Nghiệp vụ nhập hàng hỗ trợ hai dòng:

- `EXISTING`: nhập thêm cho biến thể đã tồn tại.
- `NEW`: tạo sản phẩm/biến thể mới cùng lúc nhập hàng.

Phiếu nhập có `idempotency_key` duy nhất để chống xử lý lặp. Backend kiểm tra khóa trước khi tạo phiếu.

### 5.4 Giỏ hàng và đơn hàng

| Bảng | Vai trò |
|---|---|
| `carts` | Giỏ hàng theo tài khoản |
| `cart_items` | Dòng giỏ theo biến thể |
| `orders` | Đơn online hoặc POS |
| `order_items` | Dòng đơn và snapshot giá/tên/kích cỡ |

Quan hệ chính:

- `users 1-1 carts`.
- `carts 1-n cart_items`.
- `product_variants 1-n cart_items`.
- `customers 1-n orders`.
- `users/seller 1-n orders.seller_id`.
- `orders 1-n order_items`.
- `product_variants 1-n order_items`.

`order_items` lưu snapshot sản phẩm để dữ liệu đơn cũ không thay đổi khi giá hoặc tên sản phẩm sau này bị sửa.

Kênh đơn: `ONLINE` hoặc `POS`.

Trạng thái đơn:

- `PENDING`
- `CONFIRMED`
- `COMPLETED`
- `CANCELLED`

Trạng thái thanh toán:

- `UNPAID`
- `PAID`

Phương thức thanh toán:

- `COD`
- `CASH`
- `TRANSFER`

### 5.5 Tương tác Buyer

| Bảng | Vai trò |
|---|---|
| `favorite_products` | Sản phẩm yêu thích |
| `product_reviews` | Đánh giá sản phẩm |
| `order_support_messages` | Tin nhắn hỗ trợ đơn hàng |
| `sepay_checkout_sessions` | Phiên thanh toán SePay |

Quan hệ đáng chú ý:

- `favorite_products` là bảng trung gian Many-to-Many `users-products`.
- `product_reviews` gắn user, order và product.
- `order_support_messages` gắn order và sender.
- `sepay_checkout_sessions.buyer_id` tham chiếu người mua.

### 5.6 Tích hợp Salespoint

Bốn bảng giữ cấu trúc cần thiết cho Salespoint Framework:

- `product`
- `product_categories`
- `unique_inventory_item`
- `multi_inventory_item`

Các bảng này không thay thế catalog và inventory nghiệp vụ. Backend giữ:

- `products` và `product_variants` làm catalog cho API ứng dụng.
- `inventory` làm nguồn tồn kho chính của ứng dụng.
- Đồng bộ biến thể sang Salespoint `SportCatalogItem`.
- Đồng bộ tồn kho sang Salespoint `UniqueInventory`.

Salespoint `OrderManagement` và `UserAccountManagement` không được kích hoạt để thay thế mô hình đơn hàng/JWT hiện tại.

## 6. Các nhóm chức năng

### 6.1 Xác thực và tài khoản

Chức năng hiện có:

- Đăng ký tài khoản Customer.
- Đăng nhập bằng username/password.
- Kiểm tra phiên đăng nhập.
- Xem và cập nhật hồ sơ.
- Đổi mật khẩu.
- Đăng xuất.
- Admin xem danh sách tài khoản.
- Admin tạo tài khoản Admin/Seller/Customer.
- Admin khóa/mở tài khoản.

Chống trùng đăng ký được xử lý cho username, email và số điện thoại theo repository/service.

### 6.2 Danh mục và sản phẩm

- Tra cứu danh sách sản phẩm đang hoạt động.
- Lọc theo tên, loại, môn thể thao, thương hiệu, kích cỡ và khoảng giá.
- Lấy chi tiết sản phẩm.
- Lấy danh mục môn thể thao và thương hiệu.
- Admin tạo, sửa, ngừng kinh doanh sản phẩm.
- Seller tạo, sửa, ngừng kinh doanh sản phẩm của gian hàng.
- Tải ảnh JPEG/PNG/WebP/GIF tối đa 5 MB.
- Đồng bộ biến thể và tồn kho sang Salespoint.

Quy tắc giá đã hiện thực trong service:

- Admin tạo sản phẩm ở kênh `ONLINE`.
- Giá cơ bản được xem là giá nhập.
- Admin tính giá online bằng giá cơ bản cộng 2%.
- Sản phẩm Seller tính giá online bằng giá riêng cộng 5%; nếu không có giá riêng thì lấy giá cơ bản cộng 5%.
- Giá riêng của Seller phải lớn hơn giá cơ bản.
- Seller mới phải có ít nhất một biến thể.
- Variant mới của Seller phải có tồn kho ban đầu lớn hơn 0.

### 6.3 Tồn kho

- Xem tồn kho theo variant.
- Cập nhật tồn kho.
- Từ chối số lượng âm.
- Cảnh báo tồn kho dưới ngưỡng.
- Đồng bộ thay đổi với Salespoint.
- Trừ tồn khi đặt đơn.
- Hoàn tồn khi hủy đơn đã trừ tại checkout.

### 6.4 Nhà cung cấp và nhập hàng

- Xem/thêm nhà cung cấp.
- Liên kết nhà cung cấp với sản phẩm.
- Xem SKU/kích cỡ của nhà cung cấp.
- Lập phiếu nhập với sản phẩm có sẵn.
- Lập phiếu nhập kèm tạo sản phẩm/biến thể mới.
- Ghi đơn giá, số lượng, tổng chi phí và người lập.
- Chống nhập lặp bằng `Idempotency-Key`.

### 6.5 Giỏ hàng và mua hàng

- Tạo giỏ riêng cho tài khoản.
- Thêm biến thể vào giỏ.
- Tăng số lượng nếu biến thể đã có trong giỏ.
- Đổi số lượng hoặc kích cỡ.
- Chọn/bỏ chọn dòng mua.
- Xóa dòng khỏi giỏ.
- Kiểm tra tồn kho, trạng thái hoạt động và kênh bán.

Đơn online:

- Chỉ chứa sản phẩm của cùng một Seller.
- Chỉ chấp nhận kênh `ONLINE` hoặc `BOTH`.
- Trừ tồn ngay khi đơn bắt đầu ở trạng thái `PENDING`.
- Lưu giá, tên sản phẩm và kích cỡ tại thời điểm đặt.
- Hỗ trợ `COD` và `TRANSFER`.
- Hỗ trợ mã `requestId` để tránh tạo trùng đơn.
- Hủy đơn PENDING chưa thanh toán và đã trừ tồn sẽ hoàn lại số lượng.

### 6.6 POS và Seller

- Bán hàng tại quầy.
- Tạo khách hàng tại quầy.
- Tìm khách theo tên/số điện thoại.
- Xem lịch sử đơn POS/online của Seller.
- Xem chi tiết đơn.
- Xác nhận, từ chối, hủy, hoàn tất đơn.
- Thu tiền COD.
- Gửi tin nhắn hỗ trợ theo đơn.

### 6.7 Buyer

- Xem trang cửa hàng.
- Xem chi tiết và size guide.
- Quản lý giỏ hàng.
- Quản lý sản phẩm yêu thích.
- Xem đơn đã mua.
- Hủy đơn PENDING đủ điều kiện.
- Gửi đánh giá sau khi hoàn tất đơn.
- Trao đổi tin nhắn hỗ trợ theo từng đơn.

### 6.8 Báo cáo và dashboard

Kỳ báo cáo hỗ trợ:

- `WEEK`
- `MONTH`
- `YEAR`
- `CUSTOM`

Báo cáo tính:

- Doanh thu của đơn `COMPLETED`.
- Doanh thu theo kênh Online/POS.
- Chi phí nhập trong kỳ.
- Lợi nhuận tổng bằng doanh thu trừ chi phí nhập.
- Số đơn hoàn tất.
- Giá trị trung bình mỗi đơn.
- Top 5 sản phẩm theo số lượng.
- Biểu đồ theo ngày, 10 ngày, tuần hoặc tháng tùy kỳ.

Hạch toán phân bổ:

- POS của Seller không tính doanh thu Admin.
- Doanh thu đơn Seller Online bị trừ 5% phí cho Admin.
- Đơn sản phẩm Admin được tính theo doanh thu Admin.

Các kết quả dashboard/báo cáo chỉ nên được hiểu là kết quả tính từ dữ liệu database thực tế tại thời điểm truy vấn. Không có cơ sở để gọi một con số cụ thể là doanh thu thực tế nếu không có kết quả truy vấn live từ database đích.

## 7. Giao diện Angular

| Nhóm | Đường dẫn | Chức năng |
|---|---|---|
| Cửa hàng | `/shop`, `/shop/products`, `/shop/product/:id` | Trang chủ, danh mục và chi tiết |
| Giỏ hàng | `/shop/cart` | Giỏ hàng Buyer |
| Yêu thích | `/shop/favorites` | Danh sách yêu thích |
| Tài khoản | `/account/orders`, `/account/profile`, `/account/password` | Đơn, hồ sơ, đổi mật khẩu |
| Admin | `/admin/dashboard` | Dashboard/KPI |
| Admin | `/admin/products`, `/admin/products/edit/:id` | Quản lý sản phẩm |
| Admin | `/admin/inventory` | Tồn kho/cảnh báo |
| Admin | `/admin/imports` | Phiếu nhập |
| Admin | `/admin/suppliers` | Nhà cung cấp |
| Admin | `/admin/users` | Tài khoản |
| Admin | `/admin/reports` | Báo cáo doanh thu |
| Admin | `/admin/orders`, `/admin/unassigned-orders` | Danh sách và xử lý đơn |
| Admin | `/admin/messages` | Hỗ trợ đơn hàng |
| Seller | `/seller/dashboard` | Dashboard Seller |
| Seller | `/seller/products` | Sản phẩm gian hàng |
| Seller | `/seller/pos` | Bán tại quầy |
| Seller | `/seller/customers` | Khách hàng tại quầy |
| Seller | `/seller/sales-history` | Lịch sử bán |
| Seller | `/seller/orders` | Đơn Seller |
| Seller | `/seller/order-support` | Hỗ trợ đơn |

Route Seller/Admin được bảo vệ bằng guard phía frontend. Quyền nghiệp vụ cuối cùng vẫn do Spring Security kiểm tra.

## 8. REST API chính

### 8.1 Xác thực

- `GET /api/auth/csrf`
- `GET /api/auth/session`
- `GET /api/auth/profile`
- `PATCH /api/auth/profile`
- `PATCH /api/auth/password`
- `POST /api/auth/login`
- `POST /api/auth/register`
- `POST /api/auth/logout`

### 8.2 Sản phẩm

- `GET /api/products`
- `GET /api/products/{id}`
- `GET /api/sports`
- `GET /api/brands`
- `POST /api/products`
- `PUT /api/products/{id}`
- `DELETE /api/products/{id}`
- `GET/POST /api/seller/products`
- `PUT/DELETE /api/seller/products/{id}`

### 8.3 Giỏ hàng và đơn Buyer

- `GET/POST/PATCH/DELETE /api/cart/**`
- `GET/POST /api/favorites/**`
- `GET /api/orders/me`
- `GET /api/orders/{id}`
- `POST /api/orders`
- `PATCH /api/orders/{id}/cancel`
- `POST /api/orders/{id}/payments`

### 8.4 Tồn kho và nhập hàng

- `GET /api/inventory`
- `GET /api/inventory/product/{productId}`
- `GET /api/inventory/{variantId}`
- `PUT /api/inventory/{variantId}`
- `GET/POST /api/inventory-imports`
- `GET /api/admin/inventory/low-stock`
- `GET/POST /api/admin/imports`
- `GET/POST /api/admin/suppliers`
- `GET/POST /api/admin/suppliers/{supplierId}/products`

### 8.5 Admin và Seller

- `GET/POST /api/admin/users`
- `PATCH /api/admin/users/{id}/status`
- `GET /api/admin/dashboard/summary`
- `GET /api/admin/dashboard/pending-orders`
- `GET /api/admin/reports/revenue`
- `GET/POST /api/customers`
- `GET /api/customers/{customerId}/orders`
- `GET/POST/PATCH các endpoint `/api/seller/orders/**``

### 8.6 Tương tác đơn hàng

- Tin nhắn: `/api/orders/{id}/messages`, `/api/seller/order-support/**`
- Đánh giá: `/api/orders/{id}/reviews`, `/api/orders/{id}/review-products`
- SePay: `/api/payments/sepay/**`
- Xác nhận, từ chối, hủy, hoàn tất đơn có endpoint theo role Admin/Seller.

## 9. Thanh toán SePay

Hệ thống có integration SePay Sandbox:

- Tạo phiên thanh toán từ giỏ hàng.
- Lưu snapshot số tiền và dữ liệu đơn.
- Kiểm tra trạng thái thanh toán.
- Tiếp nhận IPN.
- Xử lý đường dẫn return.
- Tạo đơn sau khi thanh toán được xác minh.
- Trừ tồn trong transaction của đơn.

Secret, Merchant ID và IPN secret được đọc từ biến môi trường hoặc file `.env.sepay`, không được commit lên Git.

Trạng thái thanh toán trong database:

- COD ban đầu `UNPAID`.
- Seller xác nhận thu tiền COD mới chuyển `PAID`.
- SePay xác minh giao dịch mới tạo đơn online `PENDING/PAID`.

Không thể xác nhận rằng SePay hoạt động với tài khoản thật nếu chưa cấu hình thông tin Sandbox/production và chạy kiểm thử end-to-end. Tài liệu cho biết cách cấu hình, nhưng báo cáo không coi thông tin ví dụ trong tài liệu là thông tin thật.

## 10. Xác thực build và test

### 10.1 Frontend

Lệnh đã chạy:

```powershell
cd Frontend
npm run build
```

Kết quả:

- Angular build thành công.
- Có warning bundle vượt budget khoảng 485.85 kB.
- Có warning CSS `.form-floating>~label` vì selector không được trình xử lý CSS của build hỗ trợ.

### 10.2 Backend

Lệnh đã chạy:

```powershell
cd Backend
mvn test
```

Kết quả tổng hợp:

- `AdminIntegrationTest`: 11 test, 11 lỗi.
- `SepaySellerAssignmentTest`: 2 test, 0 lỗi.
- `SalespointAndErrorHandlingTest`: 2 test, 0 lỗi.
- Tổng theo Surefire: 15 test, 11 lỗi, 0 thất bại assertion, 0 bỏ qua.

Nguyên nhân trực tiếp của lỗi trong `AdminIntegrationTest`:

- Fixture `ensureBaseProduct()` chưa đặt `imageUrl`.
- Catalog hiện yêu cầu `imageUrl` bắt buộc.
- Một lỗi setup trong fixture khiến 11 test của lớp này không chạy được đến nghiệp vụ.

Do đó, không thể ghi báo cáo là "Backend test đều pass". Báo cáo ghi rõ trạng thái test hiện tại chưa green.

### 10.3 Minh bạch về kiểm thử

Các kết quả trên chỉ chứng minh mức độ kiểm tra đã chạy tại môi trường hiện tại. Chúng không thay thế:

- Kiểm thử trên MySQL thật.
- Kiểm thử SePay bằng phiên Sandbox có cấu hình hợp lệ.
- Kiểm thử bảo mật bằng tài khoản thật.
- Kiểm thử tải hoặc hiệu năng.
- Kiểm thử trình duyệt end-to-end trên toàn bộ flow.

## 11. Dữ liệu SQL snapshot

Dựa trên SQL dump được cung cấp, snapshot có:

| Nhóm bảng | Số dòng trong snapshot |
|---|---:|
| `users` | 19 |
| `customers` | 13 |
| `sports` | 7 |
| `brands` | 10 |
| `categories` | 5 |
| `suppliers` | 4 |
| `products` | 22 |
| `product_variants` | 36 |
| `inventory` | 36 |
| `inventory_imports` | 16 |
| `inventory_import_items` | 22 |
| `carts` | 12 |
| `cart_items` | 23 |
| `supplier_products` | 14 |
| `orders` | 38 |
| `order_items` | 63 |
| `favorite_products` | 16 |
| `product_reviews` | 15 |
| `order_support_messages` | 12 |
| `sepay_checkout_sessions` | 8 |
| `sport_products` | 4 |
| `product` (Salespoint catalog) | 36 |
| `unique_inventory_item` | 36 |
| `multi_inventory_item` | 0 |
| `product_categories` | 60 |

Snapshot này là dữ liệu có sẵn trong file SQL, không được báo cáo dùng để suy ra dữ liệu người dùng đang vận hành trên database live. Không có dữ liệu email, mật khẩu hoặc secret thật được công bố trong báo cáo.

Các chỉ số có thể thay đổi ngay sau khi người dùng tạo mới hoặc sửa dữ liệu trong database. Do đó, số lượng dòng không được coi là dashboard doanh thu hoặc chỉ tiêu vận hành.

## 12. Lưu ý bảo mật

- Không commit mật khẩu MySQL hoặc khóa SePay.
- File `.env.sepay` được bỏ qua bởi Git.
- Frontend guard không thay thế backend authorization.
- Bearer/JWT phải dùng khóa JWT an toàn khi triển khai thật.
- CSRF được bật cho browser session.
- CORS mặc định chỉ cho phép origin Angular local.
- Endpoint upload giới hạn kích thước request/file 5 MB.
- Cập nhật tài khoản cần kiểm tra trạng thái `is_active` và `enabled`.
- Không được dùng dữ liệu SQL snapshot làm dữ liệu production.

## 13. Hạn chế đã biết

Hạn chế không suy đoán được xác nhận từ mã hoặc kết quả kiểm tra:

1. Backend test chưa green do fixture thiếu `imageUrl`.
2. Angular build chưa đạt tối ưu bundle budget.
3. Build hiện chưa có kết quả SePay end-to-end với thông tin thật.
4. Không có bằng chứng kiểm tra tải/hiệu năng.
5. Không có bằng chứng bảo mật penetration test.
6. Không được coi dữ liệu SQL snapshot là dữ liệu live.
7. MySQL live không được truy vấn trong báo cáo này, vì không xác nhận backend đang kết nối database hoặc database đang chạy.

## 14. Cách kiểm chứng lại

### 14.1 Kiểm tra schema

```sql
USE sport_store;

SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'sport_store'
  AND TABLE_TYPE = 'BASE TABLE';

SELECT TABLE_NAME, CONSTRAINT_NAME, REFERENCED_TABLE_NAME
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = 'sport_store'
  AND REFERENCED_TABLE_NAME IS NOT NULL;
```

### 14.2 Kiểm tra đồng bộ tồn kho

```sql
SELECT
    i.variant_id,
    i.quantity AS app_quantity,
    u.quantity_amount AS salespoint_quantity
FROM inventory i
JOIN product_variants v ON v.id = i.variant_id
LEFT JOIN unique_inventory_item u
    ON u.product_product_id = v.salespoint_product_id;
```

### 14.3 Kiểm tra test

```powershell
cd Backend
mvn test

cd ..\Frontend
npm run build
```

### 14.4 Kiểm tra repository

```powershell
git --no-pager status
git --no-pager log -1 --decorate
git rev-list --left-right --count origin/main...main
```

Khi các dữ liệu trên thay đổi, báo cáo cần được tạo lại thay vì giữ nguyên con số cũ.
