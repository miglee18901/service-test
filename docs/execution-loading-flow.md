# Luồng loading từ 0% đến 100% của executeSingle và executeBatch

Tài liệu mô tả code hiện tại, gồm cách backend tính tiến độ và cách frontend nên đọc tiến độ. Phần hướng dẫn frontend là đề xuất tích hợp; repository hiện không có thư mục frontend để đối chiếu cách hiển thị thực tế.

## 1. Nguyên tắc chung

Hai luồng dùng chung `BatchProgressTracker<T>` và `ExecutionProgressManager`. Mỗi lần chạy được nhận diện bằng `runId` trong request. Manager lưu tracker trong bộ nhớ bằng `ConcurrentHashMap`; bộ đếm `processed` là `AtomicInteger` để các worker batch cùng cập nhật.

| Thuộc tính | Ý nghĩa |
| --- | --- |
| `total` | Single: 4 bước; batch: số phần tử của `listBatchParam` |
| `processed` | Số lần đã gọi `increment(runId)` |
| `completed` | Đã gọi `tracker.complete(result)` hay chưa |
| `result` | Response cuối của lần thực thi |

Công thức trong `BatchProgressTracker.toProgressResponse()`:

```text
Nếu completed = false:
    pct = total > 0 ? processed * 100.0 / total : 0.0
    percent = min(99.9, round(pct * 10.0) / 10.0)
    status = RUNNING
    result = null

Nếu completed = true:
    percent = 100.0
    status = COMPLETED
    result = response cuối
```

Tiến độ được làm tròn một chữ số thập phân. Đây là tiến độ theo bước hoặc số lượng phần tử, không phải phần trăm thời gian đã trôi qua. Không có timer tự động tăng phần trăm. Một bước gọi HTTP lâu có thể khiến loading đứng yên.

**100% nghĩa là đã kết thúc xử lý, kể cả kết thúc bằng lỗi.** Cần đọc `result`, response POST và các trường kết quả nghiệp vụ để xác định thành công.

## 2. executeSingle: 0 → 25 → 50 → 75 → 99,9 → 100%

Đường gọi: `ExecutionInfoController.executeSingle` → `BatchExecutionService.executeSingle` → `OcsToolSingleExecutionService.executeSingle`.

| Mốc | Vị trí cập nhật | Ý nghĩa chính xác |
| --- | --- | --- |
| 0% | Tạo tracker với `total = 4`, đăng ký theo `runId` | Bắt đầu theo dõi; `processed = 0` |
| 25% | Sau khi validate request thành công | `processed = 1` |
| 50% | Sau `buildCommandRequest(request)` | `processed = 2`; đã thử parse tham số/XML. Hàm build có thể trả `null`, nên mốc này chưa bảo đảm command hợp lệ |
| 75% | Sau `checkToken(authServer)` | `processed = 3`; đã kiểm tra token, kể cả khi kết quả là thất bại |
| 99,9% | Trong hàm executeSingle nội bộ, sau khi chuẩn bị URI, RestTemplate, headers, entity; trước `sentHttp` | `processed = 4`, tính ra 100% nhưng bị chặn ở 99,9% khi vẫn RUNNING |
| 100% | Hàm xử lý trả result, hàm ngoài gọi `tracker.complete(result)` | Đã xử lý response, điền thông tin thời gian/server và kết thúc |

### Bước 1. Nhận request và khởi tạo loading — 0%

Frontend tạo `runId` riêng cho lần chạy, hiển thị 0% và gửi `POST /executionInfo/execute-single`. Controller chuyển request xuống service. Nếu request hoặc runId thiếu, service trả `RUN_ID_REQUIRED` và không tạo tracker.

Với runId hợp lệ, service tạo `BatchProgressTracker<>(4)` rồi đăng ký vào manager. Lúc này `processed = 0`, `completed = false`, API progress trả `0.0 / RUNNING`.

### Bước 2. Validate request — 25%

`executeSingleTracked` gọi `validator.validate(request)`. Nếu không có violation, service gọi `increment(runId)` lần thứ nhất:

```text
processed = 1 → 1 × 100 / 4 = 25%
```

Nếu validate thất bại, service trả response lỗi về hàm ngoài để complete; không đi qua các bước tiếp theo.

### Bước 3. Build command — 50%

Service kiểm tra command rồi gọi `buildCommandRequest`: thay tham số vào code và chuyển XML thành `CommandRequest`. Sau khi hàm build trả về, service increment lần thứ hai:

```text
processed = 2 → 2 × 100 / 4 = 50%
```

Hàm build bắt RuntimeException và có thể trả null. Do đó 50% chỉ xác nhận đã thực hiện bước build; việc kiểm tra kết quả build diễn ra trong hàm gửi lệnh ở bước sau.

### Bước 4. Kiểm tra token — 75%

Service gọi `checkToken(authServer)` rồi increment lần thứ ba:

```text
processed = 3 → 3 × 100 / 4 = 75%
```

Token hợp lệ thì chuyển sang chuẩn bị HTTP. Token không hợp lệ thì tạo response `GET_TOKEN_FAIL`, điền thông tin cuối và chuyển đến bước complete.

### Bước 5. Chuẩn bị và gửi HTTP — 99,9%

Hàm executeSingle nội bộ kiểm tra command, tạo URI an toàn, RestTemplate, headers và HTTP entity. Sau khi chuẩn bị entity, service increment lần thứ tư, trước khi gọi `sentHttp`:

```text
processed = 4 → 4 × 100 / 4 = 100%
completed = false → percent bị chặn tại 99,9%
```

Trong thời gian chờ HTTP và đánh giá response, loading vẫn là 99,9%. Nếu nhận 401, code có thể kiểm tra lại token và thử gọi HTTP thêm một lần; loading vẫn giữ giới hạn này.

### Bước 6. Hoàn tất response — 100%

Sau khi hàm gửi lệnh trả về, service điền `serverAddress`, `requestTime`, `responseTime`, `processTime`. Hàm ngoài gọi `tracker.complete(result)` rồi trả response POST.

API progress từ thời điểm này trả `100.0 / COMPLETED` cùng result. Frontend nhận kết quả cuối thì kết thúc loading và hiển thị kết quả nghiệp vụ. Nếu đọc COMPLETED qua GET, tracker sẽ bị xóa sau lần đọc đó.

Luồng bình thường:

```text
Đăng ký tracker (0%)
  → validate (25%)
  → build command (50%)
  → check token (75%)
  → chuẩn bị HTTP (99,9%)
  → chờ HTTP và đánh giá response (vẫn 99,9%)
  → điền response cuối → complete (100%)
```

Các nhánh cần lưu ý:

- Thiếu request/runId: trả lỗi `RUN_ID_REQUIRED` trước khi tạo tracker; progress sẽ không có bản ghi tương ứng.
- Validate lỗi: tracker đã được tạo, sau đó complete với response lỗi; có thể nhảy thẳng từ 0% lên 100%.
- Token lỗi: đi đến 75% rồi complete với `GET_TOKEN_FAIL`.
- Command build ra `null` hoặc URI không hợp lệ: có thể đi đến 75% rồi complete với lỗi, không qua mốc 99,9%.
- HTTP 401: thử lấy lại token và gọi lại tối đa một lần. Lần gọi lại có thể increment thêm; percent vẫn bị chặn ở 99,9%, không lùi về 75%.
- Hàm ngoài hiện gọi `complete` sau `executeSingleTracked`, không đặt trong `finally`. Nếu có exception thoát ra ngoài các khối catch hiện có, tracker có thể còn RUNNING. Đây là giới hạn của code hiện tại.

Lưu ý: `executeSingle` private trong `MultiRestCallable` phục vụ từng item batch; nó khác luồng single API ở trên và không sử dụng 4 mốc này.

## 3. executeBatch: tiến độ theo bộ tham số

Đường gọi: `ExecutionInfoController.executeBatch` → `BatchExecutionService.executeBatch` → `OcsToolBatchExecutionService.executeBatch` → `ThreadExecuteManager.addThreads` → các `MultiRestCallable.call`.

### Bước 1. Nhận request — frontend hiển thị 0%

Frontend tạo runId, đặt loading 0%, gửi `POST /executionInfo/execute-batch` và bắt đầu polling song song. Adapter gán username từ header `X-User` vào request.

Backend chưa tạo tracker tại bước này; GET progress có thể trả NOT_FOUND.

### Bước 2. Kiểm tra điều kiện và token — chưa tăng tiến độ

Service kiểm tra request, username, runId, các điều kiện validate và user có đang chạy batch hay không. Sau đó service kiểm tra token.

Nếu validation hoặc điều kiện chạy thất bại, adapter trả lỗi 400/409. Nếu token thất bại, luồng trả response lỗi và adapter đặt HTTP status 401. Các trường hợp này xảy ra trước lúc đăng ký tracker; frontend kết thúc loading dựa trên response POST.

### Bước 3. Đăng ký tracker — backend bắt đầu tại 0%

Sau khi kiểm tra token thành công, service tạo tracker:

```java
new BatchProgressTracker<>(batchItems.size());
```

Tracker được đăng ký bằng `runId.trim()`, với `total` là số item đầu vào và `processed = 0`. GET progress lúc này trả `0.0 / RUNNING`.

### Bước 4. Chia việc và khởi chạy worker — chưa increment

Service tính số thread dựa trên số tham số, số thread yêu cầu và giới hạn cấu hình; sau đó chia danh sách thành từng phần. Mỗi `ExecuteObj` được gắn cùng `progressRunId` để các worker cập nhật đúng tracker.

`ThreadExecuteManager.addThreads` submit các `MultiRestCallable` vào executor. Việc tạo hoặc submit worker không làm tăng processed. Khi các worker bắt đầu xử lý item, chúng mới có thể tăng tiến độ.

### Bước 5. Xử lý từng item — tăng theo số item đã xử lý

Với mỗi bộ tham số, worker thực hiện tuần tự:

1. Kiểm tra `paramMap`; nếu rỗng/null hoặc sai số lượng tham số thì bỏ qua, không increment.
2. Build `CommandRequest` bằng cách thay tham số và parse XML.
3. Gọi hàm executeSingle private của worker để gửi HTTP và đánh giá kết quả.
4. Điền thông tin response và thực hiện điều tiết TPS nếu đi đến đoạn này.
5. Trong finally của item, dọn mock context, thêm response vào danh sách thành công/lỗi, cập nhật bộ đếm của worker và gọi `increment(progressRunId)`.

Sau mỗi lần increment, GET progress tính lại:

```text
percent = min(99.9, round(processed × 100.0 / total × 10.0) / 10.0)
```

Ví dụ total = 10: item đầu tiên đi qua finally làm loading lên 10%; năm item đi qua finally làm loading lên 50%. Item lỗi vẫn được tính nếu đã vào khối try/finally này.

### Bước 6. Chờ và gom kết quả worker — tối đa 99,9%

Manager dùng `CompletionService.take()` và `Future.get()` để chờ và lấy kết quả từng worker, rồi gom danh sách thành công/lỗi và các tổng số vào batch response.

Trong lúc manager chờ, các worker còn lại tiếp tục increment. Nếu cả 10/10 item đã increment nhưng service chưa complete, loading là 99,9%. Nếu có item bị bỏ qua, loading có thể thấp hơn mức này.

### Bước 7. Đánh giá kết quả và ghi log — chưa complete

Sau khi `addThreads` trả về, service kiểm tra response và tổng số đã gửi. Với luồng đi đến bước ghi log, service xác định mô tả kết quả và gọi `writeLogToTextFile`.

Bước gom kết quả/ghi log không có increment riêng. Loading giữ giá trị hiện tại, tối đa 99,9%. Các nhánh trả lỗi sớm trong try vẫn đi qua finally ở bước kế tiếp.

### Bước 8. Complete batch — 100%

Trong finally của `OcsToolBatchExecutionService`, service gọi `tracker.complete(response)` rồi xóa các map tracking thực thi theo executeKey và serverId.

Từ lúc complete, GET progress trả `100.0 / COMPLETED` và result, dù batch thành công toàn bộ, thành công một phần hoặc thất bại. Tracker progress còn trong manager đến khi được GET đọc ở trạng thái COMPLETED.

### Bước 9. Frontend kết thúc loading

Frontend nhận COMPLETED qua GET hoặc nhận response cuối từ POST thì lưu kết quả và dừng vòng polling theo hướng dẫn ở phần 5. Kết quả lỗi cần được hiển thị dựa trên response, không dựa vào riêng con số 100%.

Ví dụ có 10 bộ tham số, tất cả đi qua khối xử lý item:

| Số item đã increment | Percent | Status |
| --- | --- | --- |
| 0/10 | 0% | RUNNING |
| 1/10 | 10% | RUNNING |
| 5/10 | 50% | RUNNING |
| 9/10 | 90% | RUNNING |
| 10/10 | 99,9% | RUNNING |
| Đã complete | 100% | COMPLETED |

Worker chạy đồng thời nên thứ tự item hoàn thành không nhất thiết trùng thứ tự đầu vào. Polling có thể thấy 10% rồi 50%, bỏ qua các giá trị trung gian. TPS hoặc HTTP chậm cũng làm tiến độ giữ nguyên lâu hơn.

### Những trường hợp làm phần trăm khác kỳ vọng

- Item thành công hoặc thất bại đều tăng một đơn vị nếu đã vào khối try/finally xử lý item. `processed` không phải `totalSuccess` hay `totalSent`.
- `paramMap` null/rỗng hoặc số tham số khác `listParameter.size()` bị `continue` trước khối try/finally, nên không increment. Các item này vẫn nằm trong mẫu số `total`.
- Ví dụ 10 item, 2 item bị bỏ qua: có thể chỉ lên 80% rồi nhảy đến 100% khi service complete.
- Với lỗi/return sớm bên trong try của batch, finally vẫn complete. Vì vậy có thể đạt 100% dù chưa xử lý đủ item hoặc batch thất bại.
- Validation, xung đột user và token lỗi xảy ra trước khi đăng ký tracker: không có tiến độ cho lần chạy đó. Response POST là nguồn báo lỗi cần xử lý.
- 99,9% có thể là khoảng thời gian chờ gom kết quả hoặc ghi log; chỉ complete mới cho phép 100%.

## 4. API đọc progress và vòng đời kết quả

Các đường dẫn dưới đây là mapping của controller. Khi chạy profile dev có context path `/api`, cần thêm tiền tố `/api`.

| Luồng | Thực thi | Đọc tiến độ |
| --- | --- | --- |
| Single | `POST /executionInfo/execute-single` | `GET /executionInfo/execute-single/progress?runId=...` |
| Batch | `POST /executionInfo/execute-batch` | `GET /executionInfo/execute-batch/progress?runId=...` |

Response đang chạy:

```json
{"percent": 75.0, "status": "RUNNING", "result": null}
```

Response hoàn tất có `percent: 100.0`, `status: "COMPLETED"`, `result` là `SingleExecutionResponse` hoặc `BatchExecutionResponse` thực tế. Khi không tìm thấy tracker:

```json
{"percent": 0.0, "status": "NOT_FOUND", "result": null}
```

Cả hai progress API gọi chung `OcsToolBatchExecutionService.getProgress`. Khi tracker đã complete, hàm lấy snapshot COMPLETED rồi **xóa tracker khỏi manager ngay trong lần đọc đó**. Lần GET tiếp theo thông thường trả NOT_FOUND. Vì vậy frontend cần lưu result và dừng polling ngay khi nhận COMPLETED. Nhiều nơi cùng poll một runId có thể khiến một nơi đọc xong và nơi khác không còn thấy kết quả.

Batch controller còn nhận `key` hoặc suy ra `username_commandId`, nhưng tracker thực tế được đăng ký theo `runId`. Các giá trị fallback chỉ tìm thấy tracker nếu trùng khóa đã đăng ký; tích hợp mới nên truyền đúng runId.

Tracker chỉ nằm trong RAM của một tiến trình, không có TTL dọn tự động. Restart làm mất progress; triển khai nhiều instance cần bảo đảm POST và GET đọc cùng bộ nhớ hoặc thay bằng kho trạng thái dùng chung. `runId` trùng sẽ ghi đè tracker do manager dùng `put`, nên mỗi lần chạy cần một runId riêng cho cả single và batch.

## 5. Cách frontend nên điều khiển loading

Đây là đề xuất sử dụng API hiện tại, không phải phần frontend đã được triển khai trong repository.

1. Khi người dùng bấm thực thi, tạo runId duy nhất, đặt loading tại 0%, gửi runId trong body POST.
2. Gửi POST và chạy polling GET song song, ví dụ mỗi 500–1.000 ms. POST hiện chờ xử lý xong mới trả response; nếu chờ POST xong rồi mới bắt đầu polling thì gần như chỉ thấy 100%.
3. Khi nhận RUNNING, hiển thị percent backend trả về. Không tự tăng tới 100% theo thời gian. Không bảo đảm người dùng sẽ nhìn thấy đủ mọi mốc vì tốc độ xử lý có thể nhanh hơn chu kỳ polling.
4. Nếu NOT_FOUND xuất hiện khi POST còn đang chạy, giữ trạng thái chờ ở giá trị hiện có: tracker có thể chưa được đăng ký, đặc biệt batch còn đang check token. Không hiểu NOT_FOUND là hoàn tất hoặc tự reset từ tiến độ cao về 0%.
5. Khi GET trả COMPLETED, lưu result, hiển thị 100%, dừng polling và hiển thị kết quả thành công/lỗi theo nghiệp vụ.
6. Nếu POST trả kết quả cuối trước GET, dùng response POST để kết thúc loading và hiển thị kết quả. Có thể thực hiện một GET cuối để tiêu thụ tracker đã hoàn tất; không chờ vô hạn một bản ghi đã bị nơi khác đọc mất hoặc chưa từng được tạo.
7. POST lỗi sớm thì dừng loading và báo lỗi; không bắt buộc ép thanh lên 100%. Lỗi mạng/timeout không tự chứng minh backend đã dừng: hiển thị trạng thái chưa xác định và có giới hạn chờ/retry phù hợp.

## 6. Các file đối chiếu

- [BatchProgressTracker.java](../src/main/java/org/example/service/BatchProgressTracker.java): công thức percent, RUNNING/COMPLETED, complete.
- [ExecutionProgressManager.java](../src/main/java/org/example/service/ExecutionProgressManager.java): lưu tracker theo runId, increment, remove.
- [OcsToolSingleExecutionService.java](../src/main/java/org/example/service/OcsToolSingleExecutionService.java): bốn mốc single và retry HTTP 401.
- [OcsToolBatchExecutionService.java](../src/main/java/org/example/service/OcsToolBatchExecutionService.java): thời điểm tạo/complete tracker, đọc và xóa progress.
- [ThreadExecuteManager.java](../src/main/java/org/example/service/ThreadExecuteManager.java): submit, chờ và gom kết quả worker.
- [MultiRestCallable.java](../src/main/java/org/example/task/MultiRestCallable.java): skip item, TPS và increment trong finally.
- [ExecutionInfoApi.java](../src/main/java/org/example/controller/ExecutionInfoApi.java), [ExecutionInfoController.java](../src/main/java/org/example/controller/ExecutionInfoController.java): endpoint và lựa chọn khóa progress.
