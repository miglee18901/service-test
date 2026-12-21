# Luồng loading khi import Cell theo từng bước

Tài liệu mô tả thứ tự xử lý của code hiện tại, đối chiếu ngày 19/11/2026. Progress vẫn tính theo **số file đã xử lý xong trên tổng số file**. Các bước dưới đây là trình tự mô tả luồng, không phải đơn vị để tăng phần trăm.

```text
FE bật loading → gửi upload → BE kiểm tra và chia nhóm → khởi tạo session
→ gửi tác vụ async → trả 204 → worker xử lý và đếm từng file
→ FE polling → nhận 100% và đóng session → FE tắt loading
```

## Bước 1. FE tạo session và bật loading

FE tạo một `sessionId` riêng cho lượt import, lưu mã này để dùng cho cả upload và polling, rồi bật loading.

Không dùng lại mã của lượt đang chạy vì `startFileProgress()` sử dụng `put`, có thể ghi đè entry cũ. Loading ở giai đoạn này bao gồm thời gian upload; BE chưa có bộ đếm progress cho đến bước 5.

## Bước 2. FE gửi yêu cầu upload

FE gọi `POST /api/cell_info_imports` với multipart:

| Tham số | Nội dung |
| --- | --- |
| `sessionId` | Mã lượt import đã tạo ở bước 1 |
| `files` | Mảng file cần xử lý |
| `insertOption` | Chọn nhánh xử lý dữ liệu |
| `numOfThread` | Số nhóm tác vụ async được yêu cầu |

Tiền tố `/api` lấy từ context path của cấu hình chạy dự án; mapping controller là `/cell_info_imports`.

## Bước 3. Controller lấy thông tin và kiểm tra đầu vào

`CellInfoController.importCellAndExecutes()` lấy principal từ Spring Security và domain từ `OCSUtils`.

Controller trả HTTP 400 nếu:

| Điều kiện | Response body |
| --- | --- |
| `numOfThread < 1` | `Number of thread invalid!` |
| Mảng file không có phần tử | `At least one file is required` |

Các trường hợp này chưa khởi tạo progress và chưa gửi nhóm async. Thiếu principal/domain được xử lý ở cấp từng file tại bước 7.

## Bước 4. Controller đọc file và chia nhóm

Controller tính `workerCount = min(numOfThread, files.length)`, đọc nội dung file thành `byte[]` và chia nhóm theo `fileIndex % workerCount`. Mỗi nhóm lưu danh sách tên file tương ứng với danh sách nội dung.

Ví dụ 10 file chia thành 3 nhóm:

| Nhóm | Thứ tự file trong nhóm |
| --- | --- |
| 1 | 1, 4, 7, 10 |
| 2 | 2, 5, 8 |
| 3 | 3, 6, 9 |

Tất cả bytes được đọc trước khi gửi bất kỳ nhóm nào. Nếu đọc file phát sinh lỗi tại đây, các nhóm chưa được gửi và session progress chưa được tạo.

## Bước 5. BE khởi tạo progress một lần

Controller gọi `CellInfoService.startFileProgress(sessionId, files.length)`. Hàm tạo entry trong `sessionMap<String, ProgressInfo>`:

| Trường | Giá trị khởi tạo | Ý nghĩa |
| --- | --- | --- |
| `executedRecords` | 0 | Số file đã kết thúc xử lý |
| `totalRecords` | Tổng số file | Mẫu số tính progress |
| `active` | true | Cho phép đọc trạng thái |
| `processType` | LOAD | Tác vụ import |
| `aliveStatus` | true | Chưa báo lỗi và chưa đóng session |
| `message` | null | Chưa có thông báo lỗi |

Log lúc này là `Cell import started: ... completedFiles=0/N`.

Các worker dùng chung entry này, không reset khi chuyển file. Hai trường có tên `Records` được tận dụng để đếm file; riêng `CellSessionInfo.totalRecords` trong metadata của một file vẫn đếm số dòng dữ liệu. Không có map progress bổ sung và không còn đếm theo 4 bước cũ.

## Bước 6. Controller gửi các nhóm async và trả 204

Controller gọi `CellInfoServiceAsync.executeLoadCellData()` một lần cho mỗi nhóm rồi trả HTTP 204, không có body và không chờ xử lý file xong.

Mỗi nhóm xử lý tuần tự; các nhóm có thể chạy song song tùy executor. Worker có thể bắt đầu ngay sau khi được gửi, kể cả trước khi FE nhận 204. `numOfThread` là số nhóm được yêu cầu, không đảm bảo đúng số thread đó chạy ngay lập tức.

HTTP 204 chỉ xác nhận controller đã gửi các nhóm cho executor. FE tiếp tục loading và bắt đầu polling bằng đúng `sessionId`.

## Bước 7. Worker xử lý một file

Worker gọi `CellInfoService.executeLoadCellData()` qua service có `@Transactional`. Bên trong loader:

1. Kiểm tra principal/domain. Nếu thiếu thì đánh dấu lỗi, ghi log và return.
2. Ghi file đầu vào, đếm dòng và lưu metadata.
3. Giữ entity do `save(cellSessionInfo)` trả về để cập nhật đúng metadata của file đó.
4. Đọc và lọc dữ liệu; thu thập dòng không hợp lệ. Nếu không có dữ liệu để xử lý thì báo `EMPTY_DATA` và return.
5. Ghi file trung gian, gọi nhánh load dữ liệu.
6. Ghi log dữ liệu không hợp lệ nếu có, cập nhật thời gian kết thúc và lưu lại entity metadata.

Không gọi `findBySessionId()` để lấy một metadata duy nhất: DB thật có thể có nhiều bản ghi cùng session do nhiều file, dẫn đến `NonUniqueResultException`.

Loader không tăng progress theo các thao tác nội bộ. File đang chạy dù đã lọc hay ghi file trung gian xong vẫn chưa được tính hoàn tất.

## Bước 8. Nếu file lỗi, cập nhật aliveStatus và message

Khi gặp trường hợp cần báo lỗi, `terminateSessionInfoStatus()` đặt `active=true`, `aliveStatus=false` và cập nhật message nếu message được truyền khác null.

| Tình huống | aliveStatus | message |
| --- | --- | --- |
| File rỗng | false | EMPTY_DATA |
| Exception vào catch ngoài của loader | false | INTERNAL_SERVER_ERROR |
| Exception thoát ra worker, kể cả lỗi transaction | false | INTERNAL_SERVER_ERROR |
| Thiếu principal/domain | false | Không thêm message; giữ message cũ nếu có |

Hàm này không hủy worker hoặc các nhóm khác và không tự tăng số file xong. File thành công sau đó không xóa lỗi. Nếu nhiều file báo lỗi, message khác null được cập nhật sau cùng sẽ được giữ lại, không phải danh sách tất cả lỗi.

Riêng `catch` bên trong nhánh lưu batch vẫn chỉ ghi log như code cũ. Các dòng không hợp lệ được ghi log dữ liệu cũng không tự làm `aliveStatus=false`. Vì vậy message null không chứng minh mọi bản ghi đã lưu thành công.

## Bước 9. Worker đếm file đã kết thúc trong finally

Sau khi lời gọi loader qua proxy kết thúc hoặc ném exception, worker luôn gọi `completeFile(sessionId, fileName)` trong `finally`:

```java
try {
    cellInfoService.executeLoadCellData(...);
} catch (Exception ex) {
    // Ghi log và báo INTERNAL_SERVER_ERROR.
} finally {
    cellInfoService.completeFile(sessionId, fileName);
}
```

`completeFile()` tăng `executedRecords` một lần, ghi log tên file và `completedFiles=x/N`. File lỗi, rỗng hoặc return sớm vẫn được tính đã kết thúc lượt xử lý. Các file tiếp theo trong nhóm tiếp tục được xử lý sau exception đã bắt.

Nếu đã đếm đủ file, hàm ghi `Cell import finished: ... completedFiles=N/N`. Entry vẫn còn trong map để FE đọc kết quả cuối; worker chưa đóng session tại đây.

Cập nhật bộ đếm, cập nhật lỗi và polling đều đồng bộ trên đối tượng `ProgressInfo` của session, giúp các worker không làm mất lượt tăng hoặc đọc lệch trạng thái.

## Bước 10. FE polling trong lúc worker xử lý

FE gọi `GET /api/progress?sessionId=...`. Controller chuyển tiếp tới `getPercentStatus()`, chỉ đọc `sessionMap`, không truy vấn metadata trong DB.

Bước này lặp lại đồng thời với bước 7–9, không cần chờ tất cả worker xong mới gọi. Mỗi lượt import nên có một vòng polling, chờ request trước kết thúc rồi mới gửi request tiếp.

Khi session còn active, BE tính:

```text
percent = executedRecords × 100 / totalRecords
```

Phép chia lấy phần nguyên; nhân bằng kiểu long và giới hạn kết quả trong 0..100. Tổng bằng 0 trả 0, tránh chia cho 0. Ví dụ 2/3 file trả 66%.

Nếu chưa đủ file, BE giữ entry và trả trạng thái hiện tại. `aliveStatus=true` khi chưa báo lỗi; nó có thể false từ sớm nếu có file lỗi. FE cập nhật thanh tiến độ và lưu thông báo lỗi, tiếp tục theo dõi đến khi đủ file.

## Bước 11. BE trả 100% và đóng session

Trong lần polling thấy `executedRecords >= totalRecords` với tổng lớn hơn 0, `getPercentStatus()`:

1. Đặt `aliveStatus=false`, kể cả khi không có lỗi.
2. Xóa đúng entry đang đọc bằng `sessionMap.remove(sessionId, progress)`.
3. Ghi `Cell import session closed` cùng tổng số file, aliveStatus và message.
4. Trả response cuối với phần trăm 100 và message đã lưu, dù entry đã bị xóa.

Kết quả cuối khi không có lỗi được báo:

```json
{ "aliveStatus": false, "percent": 100, "message": null }
```

Nếu từng báo file rỗng:

```json
{ "aliveStatus": false, "percent": 100, "message": "EMPTY_DATA" }
```

100% nghĩa là tất cả file đã kết thúc lượt xử lý, kể cả file lỗi. `aliveStatus=false` ở đây thể hiện kết thúc session, không tự khẳng định có lỗi. Cần đọc thêm message và log.

## Bước 12. FE lưu kết quả, tắt loading và dừng polling

Khi nhận `percent=100`, FE lưu toàn bộ response cuối, tắt loading, hiển thị kết quả và dừng polling. Không cần gọi thêm để đóng session vì bước 11 đã xóa entry.

Nếu gọi lại sau khi đóng, hoặc gọi session không tồn tại, API trả:

```json
{ "aliveStatus": false, "percent": 0, "message": null }
```

Không dùng riêng `aliveStatus=false` để kết luận tất cả file đã xong, vì lỗi có thể xuất hiện khi progress còn dưới 100%. Response false/0/null không phân biệt được session chưa khởi tạo, đã đóng, bị mất do restart hoặc gọi sai mã; FE cần giữ trạng thái lượt upload và áp dụng timeout/hiển thị lỗi phù hợp.

Nếu GET lỗi mạng, FE xử lý retry polling, không tự gửi lại POST import chỉ vì GET thất bại. Việc BE xóa entry ngay ở lần đọc cuối khiến kết quả cuối không thể lấy lại nếu response đó bị mất trên đường truyền.

## Ví dụ theo dõi trọn một lượt import

Ví dụ 3 file, file thứ hai rỗng:

| Sau bước xử lý | File xong | percent khi polling | aliveStatus | message | Session còn sau polling |
| --- | --- | --- | --- | --- | --- |
| Khởi tạo ở bước 5 | 0/3 | 0 | true | null | Có |
| Đếm file đầu ở bước 9 | 1/3 | 33 | true | null | Có |
| Báo và đếm file rỗng | 2/3 | 66 | false | EMPTY_DATA | Có |
| Polling sau khi đủ file, bước 11 | 3/3 | 100 | false | EMPTY_DATA | Không |
| Gọi lại sau khi đóng | Không có entry | 0 | false | null | Không |

Log tương ứng:

```text
Cell import started: sessionId=import-001 completedFiles=0/3
Cell import file finished: sessionId=import-001 file=a.txt completedFiles=1/3
Cell import file terminated: sessionId=import-001 reason=EMPTY_DATA
Cell import file finished: sessionId=import-001 file=b.txt completedFiles=2/3
Cell import file finished: sessionId=import-001 file=c.txt completedFiles=3/3
Cell import finished: sessionId=import-001 completedFiles=3/3
Cell import session closed: sessionId=import-001 completedFiles=3/3 aliveStatus=false message=EMPTY_DATA
```

## Phạm vi và giới hạn hiện tại

Progress chỉ ở RAM một tiến trình; restart làm mất entry. Khi chạy nhiều instance, upload và polling cần đọc cùng nơi lưu trạng thái. Nếu không có polling đọc thấy hoàn tất, entry vẫn còn vì chưa có TTL tự dọn. Đóng session chỉ xóa progress, không xóa file hoặc metadata.

Nếu executor từ chối gửi nhóm sau bước 5, code chưa có cơ chế bù đếm hoặc hủy các nhóm đã gửi. HTTP lỗi trong trường hợp này không chứng minh mọi tác vụ nền đã dừng.

Các thao tác dữ liệu trong repo dùng `MockCellImportGateway`, không thực sự insert Cell vào MySQL. Mock metadata chỉ giữ bản ghi mới nhất theo session, không thay thế kiểm thử JPA thật. Nhánh fallback vẫn đọc bytes gốc; local-infile dùng file trung gian đã lọc. File/log dựa trên tên file và session nên tên trùng có thể va chạm.

## Các file code tương ứng

| File | Bước liên quan |
| --- | --- |
| [CellInfoController.java](../src/main/java/org/example/controller/CellInfoController.java) | Bước 2–6 và nhận request polling bước 10 |
| [CellInfoServiceAsync.java](../src/main/java/org/example/service/CellInfoServiceAsync.java) | Bước 7–9: vòng lặp file, catch và finally |
| [CellInfoService.java](../src/main/java/org/example/service/CellInfoService.java) | Bước 5, 7–11: sessionMap, xử lý file, lỗi, đếm và đóng session |
| [ProgressInfo.java](../src/main/java/org/example/dao/ProgressInfo.java) | Trạng thái trong session ở bước 5 |
| [PercentStatusDto.java](../src/main/java/org/example/dao/PercentStatusDto.java) | Response bước 10–12 |
| [AsyncConfiguration.java](../src/main/java/org/example/config/AsyncConfiguration.java) | Executor ở bước 6 |
| [CellInfoServiceTest.java](../src/test/java/org/example/service/CellInfoServiceTest.java) | Kiểm thử xử lý file, progress, lỗi và đóng session |
| [CellInfoControllerTest.java](../src/test/java/org/example/controller/CellInfoControllerTest.java) | Kiểm thử upload, chia nhóm và async |

Tham khảo thêm [API, cấu hình và ví dụ curl](cell-import-api.md).
