# Service Test

A simple Spring Boot service for managing executions and scheduling them with dynamic cron jobs.

## Features

- Manage cron jobs with validation, search, pagination, and sorting.
- Assign each execution to at most one cron job.
- Enable or disable individual scheduled executions.
- Enable or disable all execution mappings belonging to a cron job.
- Register, cancel, and reschedule tasks dynamically with `TaskScheduler`.
- Restore active cron jobs when the application starts.
- Execute the existing `start(executionInfoId, userDetails)` flow from a scheduled task.
- Use a mock execution API client, so the start flow can be tested without an external service.

## Technology

- Java 8
- Spring Boot 2.7.18
- Spring Web
- Spring Data JPA
- Bean Validation
- MySQL 8
- c3p0 connection pool
- Maven
- JUnit 5 and Mockito

## Database configuration

Create a `.env` file in the project root:

```properties
DB_URL=jdbc:mysql://localhost:3306/service-test?useSSL=false&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Barnaul
DB_USERNAME=root
DB_PASSWORD=your_password
```

The `.env` file is ignored by Git. Do not commit database credentials.

The application uses `spring.jpa.hibernate.ddl-auto=update`, so Hibernate creates or updates the required tables when the application starts.

The scheduling feature uses these tables:

```sql
CREATE TABLE cronjob (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    cron_value VARCHAR(100) NOT NULL,
    CONSTRAINT uk_cronjob_name UNIQUE (name)
);

CREATE TABLE cronjob_execution (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    cronjob_id        BIGINT NOT NULL,
    execution_info_id BIGINT NOT NULL,
    status            TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_ce_cronjob FOREIGN KEY (cronjob_id) REFERENCES cronjob(id),
    CONSTRAINT fk_ce_execution FOREIGN KEY (execution_info_id) REFERENCES execution_info(id),
    CONSTRAINT uk_cronjob_execution UNIQUE (cronjob_id, execution_info_id),
    CONSTRAINT uk_execution_info_cronjob UNIQUE (execution_info_id)
);
```

The unique constraint on `execution_info_id` ensures that one execution belongs to only one cron job.

## Run the application

```bash
mvn spring-boot:run
```

The service starts at `http://localhost:8080`.

## Chạy ứng dụng, MySQL và ELK bằng Docker

Sao chép `.env.docker.example` thành `.env.docker` và điền ba mật khẩu `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD` và `APP_PASSWORD`. Từ thư mục gốc của dự án, chạy:

```sh
docker compose --env-file .env.docker -f compose.elk.yml -f compose.app.yml up -d --build
docker compose --env-file .env.docker -f compose.elk.yml -f compose.app.yml ps
```

- API chạy tại `http://127.0.0.1:8080/api`. Có thể đổi cổng trên máy bằng `APP_PORT`. Đăng nhập bằng `APP_USERNAME` và `APP_PASSWORD` trong `.env.docker`.
- MySQL chỉ mở cổng trong mạng Docker. Ứng dụng dùng tài khoản `DB_USERNAME` và Hibernate tạo schema trên cơ sở dữ liệu mới. Dữ liệu MySQL trên máy chủ hiện tại cần được nhập riêng nếu muốn dùng lại.
- File `config/offer-versions.csv` được gắn vào ứng dụng ở chế độ chỉ đọc. Đặt `EXECUTION_API_URL` nếu API thực thi dùng địa chỉ khác với mặc định `http://host.docker.internal:8081/api/executions`.
- Kibana chạy tại `http://127.0.0.1:5601`. Logstash đọc log từ volume của ứng dụng và từ thư mục log cục bộ.

Dùng hai tệp Compose ở lệnh `down` để dừng toàn bộ hệ thống và giữ lại dữ liệu trong các volume. MySQL dùng thông tin đăng nhập trong `.env.docker` để khởi tạo volume mới. Nếu volume đã tồn tại, đổi mật khẩu trong MySQL trước khi cập nhật cấu hình ứng dụng.

## Xem log với Kibana trên máy phát triển

Từ thư mục gốc của dự án, chạy Elasticsearch, Logstash và Kibana bằng Docker Compose:

```sh
docker compose -f compose.elk.yml up -d
```

Khởi động ứng dụng bằng `mvn spring-boot:run` từ cùng thư mục. Cấu hình mặc định kích hoạt hai profile `dev,elk`. Nếu IDE hoặc biến môi trường ghi đè profile, thêm `elk` vào danh sách đang dùng. Ứng dụng ghi log vào `logs/elk/service-test.log`. Logstash đọc cả các tệp đã xoay vòng, gộp stack trace và gửi sự kiện vào data stream `logs-service_test-local`.

Mở [Kibana Discover](http://127.0.0.1:5601/app/discover). Trên bản cài mới, sau khi có log đầu tiên, tạo data view với index pattern `logs-service_test-local` và trường thời gian `@timestamp`. Lọc theo `log.level : "ERROR"` để xem lỗi hoặc theo `log.logger` để tìm log của một lớp.

Cấu hình một node này dùng cho máy phát triển cá nhân. Kibana chỉ lắng nghe trên loopback, Elasticsearch và Logstash dùng mạng nội bộ của Compose. Stack chạy không có xác thực. Lệnh `docker compose -f compose.elk.yml down` dừng stack và giữ dữ liệu cùng vị trí đọc log trong các volume.

### Lịch sử thay đổi các bảng nghiệp vụ

Khi profile `elk` hoạt động, Hibernate ghi sự kiện `create`, `update` hoặc `delete` sau khi giao dịch commit. Cấu hình áp dụng cho các bảng JPA trong dự án gồm `category`, `cronjob`, `cronjob_execution`, `execution_element`, `execution_info`, `execution_info_history` và `test_case`. Mỗi bản ghi đổi trạng thái trong một cập nhật hàng loạt có sự kiện riêng.

Trong Kibana Discover, chọn **Service Test** và lọc theo `audit.table : "test_case" and audit.record_id : 42` (thay bảng và ID theo bản ghi cần tra). Có thể thêm `audit.action : "update"` để xem riêng các lần sửa. Mở `audit.before` và `audit.after` để xem dữ liệu trước và sau. Quan hệ được ghi theo ID. Trường `audit.actor` xuất hiện khi ứng dụng có danh tính đã xác thực. Trường cấu hình môi trường `envInfo` được loại khỏi audit.

Giao dịch rollback và thao tác cập nhật giữ nguyên giá trị không tạo sự kiện. Phạm vi audit là các thay đổi entity qua Hibernate. SQL trực tiếp, thao tác bulk SQL/JPQL mới và thay đổi do cơ sở dữ liệu tự thực hiện nằm ngoài phạm vi này.

## Cấu hình danh sách Offer Version

### Các tham số cấu hình

Khai báo cấu hình dưới `execution.offer-versions` trong `src/main/resources/application-dev.yml`.

| Tham số | Giá trị mặc định | Ý nghĩa |
| --- | --- | --- |
| `path` | `config/offer-versions.csv` | Đường dẫn đến tệp CSV. Đường dẫn tương đối được tính từ thư mục làm việc của server. |
| `sheet-name` | `Sheet1` | Giữ trong cấu hình cũ để tương thích. Luồng CSV không dùng tham số này. |
| `state-header` | `STATE` | Tên cột chứa mã trạng thái. |
| `offer-version-id-header` | `OFFER_VERSION_ID` | Tên cột chứa ID phiên bản offer. |
| `active-state` | `1` | Mã trạng thái của các ID active dùng cho Action. |
| `test-state` | `4` | Mã trạng thái của các ID dùng để test. |

### Luồng đọc CSV và trả dữ liệu qua API

1. Khi server khởi động, `OfferVersionConfiguration` đọc tệp CSV UTF-8 gồm hai cột. File có thể dùng dấu phẩy hoặc dấu chấm phẩy, và có thể có BOM.
2. Dòng đầu chứa tên hai cột, theo thứ tự bất kỳ. Khi so khớp, hệ thống bỏ qua khác biệt chữ hoa, chữ thường và khoảng trắng ở hai đầu.
3. Luồng đọc bỏ qua dòng trống, trạng thái trống và mã trạng thái khác hai mã đã cấu hình. Mỗi dòng có trạng thái khớp phải có ID là số nguyên trong phạm vi Java `long`. Mỗi danh sách loại bỏ ID trùng và giữ thứ tự xuất hiện lần đầu.
4. API trả về hai danh sách đã nạp vào bộ nhớ. Khởi động lại server để áp dụng thay đổi trong tệp CSV hoặc cấu hình. Nếu thiếu tệp, sai cột hoặc có dữ liệu bắt buộc không hợp lệ, server ghi lỗi và dừng khởi động.

Với profile `dev` mặc định, `GET /api/offer-versions` trả về cả hai danh sách dưới dạng JSON. Nhóm nào không có dòng phù hợp sẽ trả về mảng rỗng. Ví dụ phản hồi như sau.

```json
{
  "activeOfferVersionIds": [7, 8],
  "testOfferVersionIds": []
}
```

Tệp CSV mẫu được chuyển từ dữ liệu trong workbook cũ. Thêm các dòng có `STATE = 4` để bổ sung ID vào danh sách test.

## Run tests

```bash
mvn test
```

## API conventions

- `GET` and `DELETE` endpoints receive the resource ID in the URL.
- Resource IDs are passed in URL path variables for `GET`, `PUT`, `PATCH`, and `DELETE` endpoints.
- Pagination uses Spring parameters such as `page`, `size`, and `sort`.
- Page size must be between 1 and 100.

## Cron job API

### Create a cron job

```http
POST /api/cronjobs
Content-Type: application/json

{
  "name": "Run every five minutes",
  "cronValue": "0 */5 * * * *"
}
```

### Get or delete a cron job

```http
GET /api/cronjobs/1
DELETE /api/cronjobs/1
```

### Search cron jobs

```http
GET /api/cronjobs?name=five&cronValue=%2A%2F5&page=0&size=20&sort=name,asc
```

The optional `name` and `cronValue` filters match substrings without regard to case. When both are provided, a result must match both.

Supported sort properties are `id`, `name`, and `cronValue`.

### Update a cron job

```http
PUT /api/cronjobs/1
Content-Type: application/json

{
  "name": "Run every ten minutes",
  "cronValue": "0 */10 * * * *"
}
```

Changing `cronValue` cancels the old scheduled task and registers it again with the new expression.

### Change all mapping statuses

The client sends only the target status. The server updates all mappings belonging to the cron job, including mappings outside the current page. The operation overwrites their current statuses and returns the mapping list. Reload the current page after success.

```http
PATCH /api/cronjobs/1/executions/status
Content-Type: application/json

{
  "status": true
}
```

## Cron job execution API

### Add an execution to a cron job

```http
POST /api/cronjob-executions
Content-Type: application/json

{
  "cronjobId": 1,
  "executionInfoId": 100,
  "status": true
}
```

### Get or delete a mapping

```http
GET /api/cronjob-executions/10
DELETE /api/cronjob-executions/10
```

### Search mappings

```http
GET /api/cronjob-executions?executionInfoName=nightly&cronjobId=1&status=true&page=0&size=20&sort=executionInfoName,asc&sort=executionInfoId,desc
```

Use `executionInfoId` for an exact execution ID and `executionInfoName` for a case-insensitive substring of the execution name.
Supported sort properties are `id`, `status`, `cronjob.id`, `executionInfoId` (`executionInfo.id`),
and `executionInfoName` (`executionInfo.executionName`).

### Update a mapping

```http
PUT /api/cronjob-executions/10
Content-Type: application/json

{
  "cronjobId": 1,
  "executionInfoId": 100,
  "status": true
}
```

### Change one mapping status

```http
PATCH /api/cronjob-executions/10/status
Content-Type: application/json

{
  "status": true,
  "expectedStatus": false
}
```

Trong PATCH status, `status` là trạng thái hiện tại FE đang hiển thị;
`expectedStatus` là trạng thái mới mong muốn. Nếu trạng thái DB khác
`status` trong request, API trả 409 và FE cần tải lại dữ liệu.

## Execution API

```http
GET /api/execution-info?page=0&size=20
GET /api/executionInfo/execute-vim
POST /api/execution-info/100/start
X-User: operator
```

The start endpoint invokes the same service method used by scheduled executions.

The execute-vim endpoint returns `execute-vim.options` from application configuration. For example: `execute-vim.options=vim-a,vim-b`. If unset, it returns an empty list.

## Mock OCS batch execution

`POST /api/executionInfo/execute-batch` runs the synchronous batch flow reconstructed
from the supplied screenshots. The endpoint does not require an execution database
record. Send `X-User: operator` and `Content-Type: application/json`:

```json
{
  "server": { "id": 1, "name": "Mock OCS", "host": "http://mock-ocs", "tps": 100 },
  "command": {
    "id": 10,
    "name": "Mock command",
    "code": "<request><path>/mock-command</path><method>POST</method><body>${msisdn}</body></request>",
    "successCode": "SUCCESS",
    "listParameter": [{ "name": "msisdn" }]
  },
  "authServer": { "tokenAvailable": true },
  "numOfThread": 2,
  "reason": "Mock batch",
  "listBatchParam": [
    { "paramMap": { "msisdn": "10001" }, "mockSuccess": true },
    { "paramMap": { "msisdn": "10002" }, "mockSuccess": false }
  ]
}
```

The header sets `request.username`. `BatchExecutionService` is the HTTP adapter;
the screenshot method is `OcsToolBatchExecutionService.executeBatch(request)`.
It calls `ThreadExecuteManager.getInstance().addThreads`, which submits
`new MultiRestCallable(threadName, executeObj)` through an `ExecutorCompletionService`.

`ThreadExecuteManager` uses a private constructor, a synchronized `getInstance()`,
a fixed pool of 100 threads, and the four maps from the screenshots.
`addThreads` is synchronized and waits for all submitted tasks before returning.
Set `app.execute-config.max-thread` (default 100) to change the service's
partition calculation, and `app.execute-config.timeout-execute-milli` (default 300000)
for the connection/read timeout values stored in `ExecuteObj`.
The worker uses the screenshot TPS calculation with `ReentrantLock`,
`Condition.awaitNanos`, and shared `TpsEntity.lastCheckTime/aCountSent` per batch.
`server.tps` falls back to 100 when null or non-positive.

`MultiRestCallable` clones command parameters, substitutes `${name}` in the XML,
builds `CommandRequest`, prepares HTTP headers, and calls `executeSingle`.
`ConnectionManager.sentHttp` always returns a mock response and never sends HTTP.
Set `tokenAvailable: false` for token failure; `mockHttpStatus: 401` for an
unauthorized command; `mockException: true` for a simulated transport exception.
`mockSuccess` defaults to true and `mockHttpStatus` defaults to 200.

The response contains `retn`, `description`, `serverName`, `host`,
`startTime`, `endTime`, `processTime`, `totalSent`, `totalSuccess`,
`totalError`, `listSuccessResponse`, `listFailResponse`, and `responseLogFile`.
Success and partial failure both return `retn: "0"` (HTTP 200);
token failure returns `retn: "-2"` (HTTP 401); batch failure returns
`retn: "-1"` (HTTP 500). The numeric constant values are local mock definitions:
their original values were not provided in the screenshots.
Invalid requests return HTTP 400 and a user detected as already running returns HTTP 409.

An empty/null parameter map or a different parameter count is skipped, as in the
screenshots. The example returns `totalSent: 2`, `totalSuccess: 1`,
`totalError: 1`, with `description: BATCH_EXECUTE_NOT_SUCCESS_ALL`.
Logs are written on the application server under `target/batch-logs`;
configure `app.batch-execution.log-directory` to change the location.

See [screenshot correspondence and reconstruction limits](docs/batch-screenshot-parity.md).

## Characteristic objects export API

[Luồng xử lý export Excel Characteristic](docs/characteristic-excel-export-flow.md).

## Cell import API

Tài liệu tiếng Việt: [Luồng loading khi import Cell](docs/cell-import-loading-flow.md).

`POST /api/cell_info_imports` accepts multipart `sessionId`, `files`,
`insertOption` and `numOfThread`. It reads uploads into grouped `List<byte[]>`
in the controller and returns HTTP 204 without waiting for processing. The plain
`@Async` method processes each group sequentially, passing the same session ID
to every file's `@Transactional` service call. The principal comes from the
Spring Security context through the `SecurityUtils` compatibility adapter.
`GET /api/progress?sessionId=...` directly calls `CellInfoService.getPercentStatus`
and returns `{aliveStatus, percent, message}`. Upload progress is the percentage
of finished files: `completedFiles * 100 / totalFiles`. Each finished attempt
uses the existing `sessionMap` / `ProgressInfo` counters (no additional map) and
counts once, including failures and early returns; workers continue to the next
file after errors. INFO logs include session ID, filename and `completedFiles=x/y`,
plus a final total. The first poll after all files finish returns the final result
and removes the session from memory. Save that response and stop polling at 100%;
later polls return 0 without querying metadata. Use a new session ID for each upload.
Import progress only counts files;
the loader no longer resets counters or increments progress at internal stages.
`aliveStatus` and `message` retain failure signaling: empty files report
`false/EMPTY_DATA`, outer or escaping exceptions report `false/INTERNAL_SERVER_ERROR`,
and missing principal/domain reports `false` without adding a message. Later
successful files do not clear reported errors; failed files still count as finished.
At 100%, `aliveStatus` is always `false`, including successful completion; the
final error message is preserved. Missing or closed sessions also return
`aliveStatus=false`, with percent 0 and no message.

The file/filter/log flow follows the supplied screenshots. Cell database
operations remain explicit mocks because the original repositories and loaders
are unavailable. See [screenshot correspondence, examples and reconstruction limits](docs/cell-import-api.md).

## Scheduler behavior

- A cron job is registered only when it has at least one enabled `cronjob_execution` mapping.
- At trigger time, the scheduler reloads enabled mappings from the database and starts each execution.
- If every mapping is disabled, the corresponding scheduled task is cancelled to avoid unnecessary memory usage.
- Enabling a mapping registers its cron job again when necessary.
- Active schedules are reconstructed from the database after an application restart.

An abrupt shutdown cannot roll back work already committed by an external service or a completed database transaction. In-progress local database transactions are normally rolled back when their connection closes, but an execution may remain partially processed if external side effects occurred before shutdown. Production deployments should make the start operation idempotent and persist execution state so interrupted work can be detected and retried safely.
