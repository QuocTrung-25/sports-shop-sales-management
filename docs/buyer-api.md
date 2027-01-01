# Tích hợp Buyer, Admin và Seller

## Phiên đăng nhập

Gọi `GET /api/auth/csrf` để nhận `headerName` và `token`. Khi dùng cookie phiên, gửi thêm header `X-Auth-Mode: session` lúc đăng ký hoặc đăng nhập. Khi gọi `POST`, `PATCH` hoặc `DELETE` trong tài liệu này, gửi cookie phiên cùng giá trị `token` trong header có tên `headerName`. Sau khi đăng nhập hoặc đăng ký, giữ cookie mới mà máy chủ trả về và lấy CSRF token cho phiên đó. Postman có thể lưu cookie trong cookie jar. Angular dùng `withCredentials` cho các request có phiên.

| API | Dữ liệu gửi | Kết quả |
| --- | --- | --- |
| `POST /api/auth/register` | `username`, `password`, `email`, `fullName`, `phone` | `201` với `username` và `role: "ROLE_CUSTOMER"`. Người dùng đăng nhập qua `/api/auth/login` sau khi tạo tài khoản. Trùng tên đăng nhập, email hoặc số điện thoại trả `409`. Dữ liệu không hợp lệ trả `400`. |
| `POST /api/auth/login` | `username`, `password` | `200` với `username` và `role`. Sai thông tin đăng nhập hoặc tài khoản bị khóa trả `401`. |
| `GET /api/auth/session` | Cookie phiên | `200` với `username` và `role`. Phiên không hợp lệ trả `401`. |
| `GET /api/auth/profile` | Cookie phiên | `200` với tên đăng nhập, họ tên, email, số điện thoại và vai trò của tài khoản hiện tại. |
| `PATCH /api/auth/password` | `currentPassword`, `newPassword`, cookie phiên và CSRF header | `204` sau khi đổi mật khẩu và hủy phiên hiện tại. Mật khẩu hiện tại sai hoặc mật khẩu mới không hợp lệ trả `400`. |
| `POST /api/auth/logout` |  | Hủy phiên và trả `204`. |

Phiên được lưu ở máy chủ. Đăng ký công khai cấp `ROLE_CUSTOMER`. Admin dùng `GET /api/admin/users` để xem tài khoản và `POST /api/admin/users` để tạo tài khoản với `username`, `password`, `email`, `fullName`, `phone` và `role`. Giá trị `role` là `ROLE_ADMIN`, `ROLE_SELLER` hoặc `ROLE_CUSTOMER`.

API giỏ hàng và đơn online yêu cầu `ROLE_CUSTOMER`. Danh sách tồn kho dành cho nhân viên và hồ sơ khách hàng yêu cầu phiên Admin hoặc Seller. API ghi danh mục, điều chỉnh tồn kho và quản lý tài khoản yêu cầu phiên Admin.

## Cửa hàng

| API | Dữ liệu và kết quả |
| --- | --- |
| `GET /api/products` | Lọc theo `name`, `type`, `sport`, `brand`, `size`, `minPrice` và `maxPrice`. Gửi nhiều tham số `brand` để chọn nhiều thương hiệu. Khi kết hợp kích cỡ và giá, một biến thể phải thỏa cả hai điều kiện. |
| `GET /api/products/{id}` | Chi tiết sản phẩm gồm các biến thể, giá và số lượng tồn. |
| `GET /api/inventory/product/{productId}` | Danh sách biến thể và tồn kho của sản phẩm. |

Trang chi tiết Buyer hiện đọc giá và tồn kho từ phản hồi `GET /api/products/{id}`. Giá bán lấy theo `priceOverride` của biến thể hoặc `basePrice` của sản phẩm khi biến thể chưa có giá riêng.

## Giỏ hàng phía máy chủ

| API | Dữ liệu và kết quả |
| --- | --- |
| `GET /api/cart` | `200` với `id`, `items` và `totalAmount`. Tài khoản chưa có giỏ nhận `id: null` và mảng rỗng. |
| `POST /api/cart/items` | Gửi `variantId` dạng số và `quantity`. Cộng số lượng nếu biến thể đã có trong giỏ. Trả `200` và giỏ đã cập nhật. |
| `PATCH /api/cart/items/{id}` | Gửi một trong ba trường `quantity`, `variantId` hoặc `selected` để đổi số lượng, đổi kích cỡ của cùng sản phẩm hoặc tích chọn dòng. `id` là mã dòng giỏ dạng số. Trả `200` và giỏ đã cập nhật. |
| `DELETE /api/cart/items/{id}` | Xóa dòng khỏi giỏ của người đang đăng nhập. Trả `200` và giỏ đã cập nhật. |

Mỗi dòng có `id`, `productId`, `variantId`, `productName`, `imageUrl`, `sizeLabel`, `quantity`, `unitPrice`, `stock`, `lineTotal` và `selected`. Số lượng phải là số nguyên dương. Máy chủ trả `400` khi dữ liệu sai, `404` khi thiếu biến thể hoặc dòng giỏ, và `409` khi biến thể hết hàng, ngừng bán hoặc số lượng vượt tồn kho. Angular tải và lưu giỏ của tài khoản hiện tại qua API. Khi dùng database sẵn có, chạy [migration thêm trạng thái chọn](../database/migrations/add_cart_item_selection.sql) một lần trên schema `sport_store`.

## Tạo đơn online

`POST /api/orders` tạo đơn COD và dùng phiên khách hàng. Nội dung JSON có dạng sau.

```json
{
  "requestId": "e7997286-f982-4202-a383-b7111439ac0c",
  "recipientName": "Nguyễn An",
  "recipientPhone": "0901234567",
  "recipientEmail": "an@example.test",
  "shippingAddress": "10 Nguyễn Trãi, Hà Nội",
  "note": "Gọi trước khi giao",
  "paymentMethod": "COD",
  "items": [{ "variantId": 122, "quantity": 2 }]
}
```

Máy chủ lấy giá, kiểm tra tồn kho theo từng biến thể và lưu thông tin nhận hàng cùng tên, kích cỡ và giá tại thời điểm đặt. Gọi endpoint tạo đơn trực tiếp cho `COD`. Với `TRANSFER`, mở phiên thanh toán SePay trước. Có thể bỏ trống ghi chú. Phản hồi `201` gồm `id` dạng số, `orderCode`, `channel: "ONLINE"`, `status: "PENDING"`, `totalAmount` và `paymentMethod`. Hệ thống bỏ số lượng đã đặt khỏi giỏ trong cùng giao dịch và giữ phần còn lại. Gửi lại cùng `requestId` và dữ liệu trả về đơn trước đó. Sai dữ liệu trả `400`, hết hàng hoặc số lượng vượt tồn trả `409`.

| API | Dữ liệu và kết quả |
| --- | --- |
| `GET /api/orders/me` | `200` với danh sách đơn online của Buyer, mới nhất trước. |
| `GET /api/orders/{id}` | `200` với thông tin nhận hàng, trạng thái, phương thức thanh toán và các dòng có giá tại thời điểm đặt. |
| `PATCH /api/orders/{id}/cancel` | Hủy đơn `PENDING` và trả `200` với trạng thái `CANCELLED`. |
| `POST /api/orders/{id}/payments` | Đổi đơn `PENDING` chưa trả tiền sang COD khi chưa bắt đầu giao dịch. Trả `200` với `orderId`, `paymentMethod` và `paymentStatus`. |

Đơn mới bắt đầu ở `UNPAID`. Backend ghi `PAID` khi xác minh giao dịch SePay hoặc khi Seller xác nhận đã thu tiền COD.

Đặt đơn thành công trừ tồn theo từng biến thể ngay khi đơn ở trạng thái `PENDING`. Việc trừ tồn, lưu đơn và dọn các dòng giỏ đã đặt diễn ra trong cùng một giao dịch. Hủy đơn đang chờ hoàn lại số lượng đã trừ. Đơn cũ chưa trừ tồn sẽ không cộng tồn khi hủy.

Dùng [database/sport_store.sql](../database/sport_store.sql) khi tạo cơ sở dữ liệu mới. Backend đọc và ghi theo schema BIGINT của nhánh `feature/dev`, dùng bảng `products` cho danh mục và `inventory` cho số lượng tồn. Đơn Buyer dùng chung bảng `orders` và `order_items` với `channel = ONLINE`. Với database đã có, áp dụng [migration theo dõi trừ tồn khi đặt đơn](../database/migrations/add_checkout_stock_tracking.sql).

## Cập nhật cơ sở dữ liệu `feature/dev` hiện có

Chạy các migration sau trên schema BIGINT hiện có theo thứ tự trong danh sách.

1. [Email người nhận](../database/migrations/add_order_recipient_email.sql)
2. [Theo dõi trừ tồn khi đặt hàng](../database/migrations/add_checkout_stock_tracking.sql)
3. [Trạng thái thanh toán](../database/migrations/add_order_payment_status.sql)
4. [Mã giao dịch SePay](../database/migrations/add_sepay_payments.sql)
5. [Sản phẩm yêu thích](../database/migrations/add_favorite_products.sql)
6. [Đánh giá sản phẩm](../database/migrations/add_product_reviews.sql)
7. [Tin nhắn hỗ trợ](../database/migrations/add_order_support_messages.sql)
8. [Phiên thanh toán](../database/migrations/add_sepay_checkout_sessions.sql)
9. [Điều kiện hoàn tất đơn online](../database/migrations/guard_online_order_completion.sql)

## Thanh toán SePay Sandbox

Truy cập [Cổng thanh toán SePay](https://my.sepay.vn/pg/payment-methods), chọn **Bắt đầu ngay**, rồi chọn **Bắt đầu với Sandbox** và **Bắt đầu hướng dẫn tích hợp**. Sao chép **Merchant ID** và **Secret Key** Sandbox khi màn hình thông tin tích hợp hiện ra. Secret Key của đơn vị chỉ hiển thị khi được tạo. [Hướng dẫn Sandbox của SePay](https://developer.sepay.vn/vi/cong-thanh-toan/sandbox).

Trong **Cổng thanh toán → Cấu hình → IPN** ở Test mode, chọn Auth Type **Secret Key**, tự đặt một khóa IPN riêng và nhập URL công khai `https://TEN-MIEN-TUNNEL/api/payments/sepay/ipn`. Đường dẫn `/api/payments/sepay/return` trên cùng tên miền nhận trình duyệt quay về sau khi thanh toán. [Cấu hình IPN của SePay](https://developer.sepay.vn/vi/cong-thanh-toan/IPN).

```cmd
cd /d D:\sports-shop-sales-management\Backend
set /p "SEPAY_MERCHANT_ID=Nhap Merchant ID Sandbox: "
set /p "SEPAY_SECRET_KEY=Nhap Secret Key Sandbox: "
set /p "SEPAY_IPN_SECRET=Nhap Secret Key IPN: "
set "SEPAY_RETURN_URL=https://TEN-MIEN-TUNNEL/api/payments/sepay/return"
mvn spring-boot:run
```

Để dùng lại cấu hình khi mở CMD mới, lưu bốn biến trên theo dạng `TÊN_BIẾN=giá_trị` vào `Backend/.env.sepay`. Spring đọc file này khi chạy từ thư mục `Backend` và Git đã bỏ qua file theo mẫu `.env.*`. Đặt `SEPAY_SHOP_ORDERS_URL` nếu frontend chạy ở địa chỉ khác mặc định `http://localhost:4200/account/orders`.

Để backend tự mở tunnel khi chạy `mvn spring-boot:run`, thêm `SEPAY_NGROK_ENABLED=true` vào `Backend/.env.sepay`. Máy cần có ngrok trong PATH, đã cài authtoken và có quyền dùng tên miền trong `SEPAY_RETURN_URL`. Backend tái sử dụng tunnel đang chạy cùng địa chỉ nếu có, và dừng phiên ngrok do backend tự mở khi thoát. [Chính sách tunnel](../Backend/config/ngrok-sepay.yml) công khai hai đường dẫn IPN và quay về. [Tài liệu ngrok](https://ngrok.com/docs/gateway/traffic-policy/getting-started/agent-endpoints).

- Từ giỏ hàng, chọn **VietQR** hoặc **VietQRPay (NAPAS)**. `POST /api/payments/sepay/checkouts` nhận thông tin `order` và mã `paymentMethod`, lưu phiên đối chiếu cùng giá đã chốt rồi trả form đã ký. Phiên này chưa tạo đơn, chưa trừ tồn và chưa xóa giỏ.
- Sau khi SePay xác nhận đã thanh toán, backend tạo một đơn `PENDING / PAID`, trừ tồn nếu đủ hàng và xóa số lượng đã mua khỏi giỏ. Nếu hàng vừa hết, Seller cần bổ sung tồn trước khi xác nhận đơn đã thanh toán.
- Khi khách quay về từ SePay, trang giỏ gọi `POST /api/payments/sepay/checkouts/{invoice}/check`. Nếu đã thanh toán, khách được đưa đến đơn vừa tạo. Các đơn online đã có trước đó vẫn có thể thanh toán từ **Đơn hàng của tôi**.
- Backend đối chiếu hóa đơn và số tiền từ IPN có Secret Key hợp lệ hoặc API tra cứu của SePay. URL quay về dùng để mở lại trang đơn hàng.
- Đơn COD bắt đầu ở `UNPAID`. Seller xác nhận đã thu tiền rồi mới hoàn tất.
