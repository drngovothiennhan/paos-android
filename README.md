# PAOS (PersonalAIOS) cho Android

Ứng dụng trợ lý cá nhân chạy AI trên máy. Giấy phép Apache-2.0 (xem LICENSE, NOTICE).

## Build
Cần Android SDK (compileSdk 36), JDK 17. Tạo `local.properties` (sdk.dir) và, nếu muốn ký bản phát hành, `keystore.properties` gồm `storePassword`, `keyPassword` cùng khóa ký của bạn (đường dẫn qua biến AITEAM_KEYSTORE). Đừng đưa các tệp này lên kho.

`gradle testDebugUnitTest` để chạy test.

Địa chỉ máy chủ trong mã là máy chủ của tác giả gốc; bản fork nên thay bằng máy chủ của bạn.
