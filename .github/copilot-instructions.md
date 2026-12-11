# Quy tắc phát triển

- Backend sử dụng Java 17, Spring Boot 3.2.x, Salespoint Framework 8.x và cung cấp REST API.
- Frontend sử dụng Angular, TypeScript, Standalone Components, Reactive Forms, Signals/RxJS và Bootstrap 5.
- Giữ kiến trúc theo các package Backend và thư mục feature/core/shared của Frontend.
- Tuân thủ các quy tắc đặt tên, dependency injection và xử lý lỗi của Spring.
- Chỉ triển khai business logic khi được yêu cầu rõ ràng; không tự ý mở rộng phạm vi.
- Không tự động tạo Unit Test hoặc Integration Test khi chưa được yêu cầu.
- Không thêm dependency hoặc thay đổi phiên bản nếu không cần thiết.
- Giữ cấu hình nhạy cảm ngoài source code và sử dụng biến môi trường hoặc file `.env` được bỏ qua bởi Git.
