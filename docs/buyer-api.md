# Tích hợp Buyer, Admin và Seller

## Phiên đăng nhập

Gọi `GET /api/auth/csrf` để nhận `headerName` và `token`. Khi gọi `POST`, `PATCH` hoặc `DELETE` trong tài liệu này, gửi cookie phiên cùng giá trị `token` trong header có tên `headerName`. Sau khi đăng nhập hoặc đăng ký, giữ cookie mới mà máy chủ trả về và lấy CSRF token cho phiên đó. Postman có thể lưu cookie trong cookie jar. Angular dùng `withCredentials` cho các request có phiên.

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
| `POST /api/cart/items` | Gửi `variantId` dạng UUID và `quantity`. Cộng số lượng nếu biến thể đã có trong giỏ. Trả `200` và giỏ đã cập nhật. |
| `PATCH /api/cart/items/{id}` | Gửi một trong ba trường `quantity`, `variantId` hoặc `selected` để đổi số lượng, đổi kích cỡ của cùng sản phẩm hoặc tích chọn dòng. `id` là mã dòng giỏ dạng số. Trả `200` và giỏ đã cập nhật. |
| `DELETE /api/cart/items/{id}` | Xóa dòng khỏi giỏ của người đang đăng nhập. Trả `200` và giỏ đã cập nhật. |

Mỗi dòng có `id`, `productId`, `variantId`, `productName`, `imageUrl`, `sizeLabel`, `quantity`, `unitPrice`, `stock`, `lineTotal` và `selected`. Số lượng phải là số nguyên dương. Máy chủ trả `400` khi dữ liệu sai, `404` khi thiếu biến thể hoặc dòng giỏ, và `409` khi biến thể hết hàng, ngừng bán hoặc số lượng vượt tồn kho. Angular tải và lưu giỏ của tài khoản hiện tại qua API. Khi dùng database sẵn có, chạy [migration thêm trạng thái chọn](../database/migrations/add_cart_item_selection.sql) một lần trên schema `sport_store`.

## Tạo đơn online

`POST /api/orders` dùng phiên khách hàng. Nội dung JSON có dạng sau.

```json
{
  "requestId": "e7997286-f982-4202-a383-b7111439ac0c",
  "recipientName": "Nguyễn An",
  "recipientPhone": "0901234567",
  "shippingAddress": "10 Nguyễn Trãi, Hà Nội",
  "note": "Gọi trước khi giao",
  "paymentMethod": "COD",
  "items": [{ "variantId": "5ffe26cc-994b-467d-b8f7-40f4fc9000f8", "quantity": 2 }]
}
```

Máy chủ lấy giá, kiểm tra tồn kho theo từng biến thể và lưu thông tin nhận hàng cùng tên, kích cỡ và giá tại thời điểm đặt. Khách chọn `COD` hoặc `TRANSFER`, có thể bỏ trống ghi chú. Phản hồi `201` gồm `id` dạng UUID, `orderCode`, `channel: "ONLINE"`, `status: "PENDING"`, `totalAmount` và `paymentMethod`. Hệ thống bỏ số lượng đã đặt khỏi giỏ trong cùng giao dịch và giữ phần còn lại. Gửi lại cùng `requestId` và dữ liệu trả về đơn trước đó. Sai dữ liệu trả `400`, hết hàng hoặc số lượng vượt tồn trả `409`.

| API | Dữ liệu và kết quả |
| --- | --- |
| `GET /api/orders/me` | `200` với danh sách đơn online của Buyer, mới nhất trước. |
| `GET /api/orders/{id}` | `200` với thông tin nhận hàng, trạng thái, phương thức thanh toán và các dòng có giá tại thời điểm đặt. |
| `PATCH /api/orders/{id}/cancel` | Hủy đơn `PENDING` và trả `200` với trạng thái `CANCELLED`. |
| `POST /api/orders/{id}/payments` | Gửi `{"method":"COD"}` hoặc `{"method":"TRANSFER"}` cho đơn `PENDING`. Trả `200` với `orderId`, `paymentMethod` và `paymentStatus`. |

Mã `{id}` là UUID trong phản hồi tạo đơn. Nếu đơn thuộc tài khoản khác, API trả `404`. Hủy hoặc đổi phương thức của đơn đã rời `PENDING` trả `409`. COD trả trạng thái thanh toán `PENDING`, chuyển khoản trả `SIMULATED` và đơn đã hủy có trạng thái thanh toán `CANCELLED`. Thanh toán chỉ nhận tên phương thức.

Đơn `PENDING` chưa giữ hoặc trừ tồn kho. Phần Seller cần kiểm tra lại tồn kho và thực hiện việc trừ tồn cùng với chuyển trạng thái sang `CONFIRMED` trong một giao dịch. Hai thao tác nên thành công hoặc thất bại cùng nhau để xác nhận lại không trừ kho hai lần. Hủy đơn đang chờ không cần hoàn kho.

Dùng [database/sport_store.sql](../database/sport_store.sql) khi tạo cơ sở dữ liệu mới. Backend đọc và ghi theo schema UUID của XAMPP, dùng bảng `products` cho danh mục và `inventory` cho số lượng tồn. Đơn Buyer dùng chung bảng `orders` và `order_items` với `channel = ONLINE`.
