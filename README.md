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
| MySQL | 8.0 |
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

## Cài đặt

1. Cài đặt JDK 17, Maven, Node.js/npm, Angular CLI và MySQL 8.0.
2. Tạo database `sport_store_db` bằng nội dung trong `database/init.sql`.
3. Cấu hình thông tin đăng nhập MySQL trong `Backend/src/main/resources/application.properties` hoặc biến môi trường.
4. Chạy Backend:

```bash
cd Backend
mvn spring-boot:run
```

5. Chạy Frontend ở terminal khác:

```bash
cd Frontend
npm install
npm start
```

6. Backend chạy tại `http://localhost:8080`; Frontend chạy tại `http://localhost:4200`.

## Demo sản phẩm

Frontend mở trang `/products` với danh sách sản phẩm mẫu, form thêm sản phẩm và gọi API:

- `GET http://localhost:8080/api/products`
- `POST http://localhost:8080/api/products`

Dữ liệu demo Backend được lưu tạm trong bộ nhớ khi ứng dụng đang chạy.
