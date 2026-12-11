# Mayday

## Thông tin cơ bản
Website hiện đang được host tại địa chỉ [https://mayday.leafer.dev](https://mayday.leafer.dev)


## Lưu ý cho nhóm phát triển:

### Cách thức chạy server back-end từ codebase

Sau khi clone repo hoặc pull từ main, tại thư mục `main/java/resources/` thêm các file sau:
- `database.properties` chứa thông tin kết nối đến database (tham khảo các dòng được comment trong `application.properties`. Nội dung mẫu:
 
```
spring.datasource.url=jdbc:postgresql://localhost:5432/mayday_dev
spring.datasource.username=spring
spring.datasource.password=spring
```

Ngoài ra có thể sử dụng database in-memory là H2. Khi này cần chỉnh sửa thuộc tính sau trong `application.properties` để Spring tạo database:


```
spring.jpa.hibernate.ddl-auto=create # hoặc create-drop
```

Ưu tiên dùng các cơ sở dữ liệu riêng trong môi trường phát triển, tránh kết nối với database chung/remote.

- `mayday.pub` và `mayday.key` là cặp khóa RSA dùng trong việc ký và xác minh JWT. Cặp khóa này có thể được tạo sử dụng lệnh genpkey của [OpenSSL](https://docs.openssl.org/master/man1/openssl-genpkey/)

```bash 
openssl genpkey -algorithm rsa -out mayday.key -outpubkey mayday.pub
```


Sau khi thêm các file cần thiết, thực thi lệnh `./gradlew bootRun` hoặc `.\gradle.bat bootRun`, server sẽ chạy ở cổng 8080
