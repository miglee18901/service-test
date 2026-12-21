# Luồng xử lý export Excel Characteristic

## Thay đổi phía server

- Chức năng export dùng hai API. Giao diện gọi một API tương ứng với mẫu Excel người dùng chọn.
  - `GET /api/{charSpecId}/export?offerTemplateVersionId={id}` xuất mẫu 18 cột bỏ cột **Charspec Value**.
  - `GET /api/{charSpecId}/export-with-value?offerTemplateVersionId={id}` xuất mẫu 19 cột có cột **Charspec Value**.

### Các bước xử lý

1. **Kiểm tra đầu vào.** Hệ thống nhận `charSpecId` trên đường dẫn và `offerTemplateVersionId` trên query string. Nếu thiếu `offerTemplateVersionId` hoặc một trong hai ID sai định dạng số, API trả HTTP 400.
2. **Lấy dữ liệu export.** Hệ thống lấy thông tin Characteristic và danh sách Action thuộc `offerTemplateVersionId` trong domain hiện tại. Với mỗi nhóm Block Normal, Dynamic Reserve, Priority Filter và Block Filter, hệ thống lấy các đường dẫn sử dụng Characteristic qua Normalizer hoặc trực tiếp từ Rate Table. Cả tám truy vấn đều dùng cùng danh sách Action của phiên bản.
3. **Ghép dữ liệu thành cây theo Action.** Hệ thống gom các nhánh có chung Action, rồi gom các đối tượng trùng ID dưới cùng cha và cùng cột Excel.
4. **Tạo file Excel theo API được gọi.** Hệ thống chọn bố cục cột theo endpoint, tạo sheet `ListCharacteristic`, ghi tiêu đề và dữ liệu. Xem phần **Chi tiết xử lý file Excel** bên dưới.

   **Luồng 1 – Mẫu bỏ cột Charspec Value**

   - API `/export` gọi `exportObjectsUseCharacteristic`, sau đó ghi file bằng `exportGeoNetZoneDataTest`.
   - File có 18 cột, từ A đến R. **Action** ở cột E, ngay sau **Description**. Bố cục này áp dụng cho cả Characteristic có giá trị và Characteristic có giá trị trống.

   **Luồng 2 – Mẫu có cột Charspec Value**

   - API `/export-with-value` gọi `exportObjectsUseCharacteristicWithValue`, sau đó ghi file bằng `exportGeoNetZoneDataWithCharspecValue`.
   - File có 19 cột, từ A đến S. **Charspec Value** ở cột E, ngay sau **Description**. **Action** ở cột F và các cột sau Action dịch sang phải một vị trí so với mẫu 18 cột.
   - Nếu `charspecValue` có dữ liệu, hệ thống ghi giá trị vào ô E4. Nếu giá trị là `null` hoặc chuỗi rỗng, ô E4 để trống và tiêu đề **Charspec Value** vẫn hiển thị.

5. **Trả kết quả cho giao diện.** Khi ghi file thành công, API trả HTTP 200 và đính kèm `ObjectsUseCharspec.xls`. Giao diện nhận file từ chính lần gọi đó để tải về. Luồng export xử lý đồng bộ trong một lần gọi API.

### Chi tiết xử lý file Excel

#### Luồng 1 – Export không có cột Charspec Value

1. **Tạo workbook.** API `/export` gọi `exportGeoNetZoneDataTest` để tạo file `.xls` bằng Apache POI HSSF. Server tạo sheet `ListCharacteristic` gồm 18 cột, từ A đến R. Tiêu đề **List Characteristic** nằm ở dòng 1 và được gộp qua vùng `A1:R1`.
2. **Tạo tiêu đề cột.** Server ghép dọc qua dòng 2 và 3 cho các cột độc lập. Các nhóm **Dynamic Reserve**, **Priority Filter**, **Block Filter** và **Block Normal** có tên nhóm gộp ngang ở dòng 2 và tên cột con ở dòng 3. Server đặt độ rộng cho từng cột, bật ngắt dòng và cố định ba dòng đầu.

   | Cột | Nội dung |
   | --- | --- |
   | A–D | Name, Default value, Api param name, Description |
   | E | Action |
   | F–H | Dynamic Reserve gồm Rating Filter, Rate Table, Normalizer |
   | I–K | Priority Filter gồm Rating Filter, Rate Table, Normalizer |
   | L–M | Price Component, Block |
   | N–P | Block Filter gồm Rating Filter, Rate Table, Normalizer |
   | Q–R | Block Normal gồm Rate Table, Normalizer |

3. **Ghi thông tin Characteristic.** Server lấy `name`, `descriptionCharspec`, `apiParameterName` và `description` để điền lần lượt vào A4, B4, C4 và D4. Trường nào có giá trị `null` thì ô tương ứng hiển thị trống.
4. **Ghi cây đối tượng.** Server ghi Action đầu tiên vào E4 và ghi từng đối tượng theo dạng `ID_Tên`. Các nhánh cùng cha ở các cột khác nhau bắt đầu trên cùng một dòng. Các đối tượng cùng cha và cùng cột xếp lần lượt từ trên xuống, để trống những vị trí thiếu dữ liệu.
5. **Gộp ô theo cây.** Server gộp dọc ô cha theo số dòng mà nhánh dài nhất chiếm. Ví dụ, nếu Action đầu tiên có nhánh Dynamic Reserve chiếm dòng 4 và 5, còn Block Normal chỉ dùng dòng 4, hệ thống gộp ô Action qua `E4:E5` và bắt đầu Action tiếp theo ở `E6`. Khi toàn bộ cây chiếm nhiều dòng, server gộp dọc riêng từng cột A–D từ dòng 4 đến dòng cuối.
6. **Ghi và trả file.** Nếu danh sách Action rỗng, file vẫn có tiêu đề và thông tin Characteristic ở dòng 4. Server ghi workbook vào bộ nhớ, trả HTTP 200 cùng file đính kèm `ObjectsUseCharspec.xls` với `Content-Type: application/vnd.ms-excel`.

#### Luồng 2 – Export có cột Charspec Value

1. **Tạo workbook.** API `/export-with-value` gọi `exportGeoNetZoneDataWithCharspecValue` để tạo file `.xls` bằng Apache POI HSSF. Server tạo sheet `ListCharacteristic` gồm 19 cột, từ A đến S. Tiêu đề **List Characteristic** nằm ở dòng 1 và được gộp qua vùng `A1:S1`.
2. **Tạo tiêu đề cột.** Server ghép dọc qua dòng 2 và 3 cho các cột độc lập, gồm **Charspec Value** ở `E2:E3` và **Action** ở `F2:F3`. Các nhóm **Dynamic Reserve**, **Priority Filter**, **Block Filter** và **Block Normal** có tên nhóm gộp ngang ở dòng 2 và tên cột con ở dòng 3. Server đặt độ rộng cho từng cột, bật ngắt dòng và cố định ba dòng đầu.

   | Cột | Nội dung |
   | --- | --- |
   | A–D | Name, Default value, Api param name, Description |
   | E | Charspec Value |
   | F | Action |
   | G–I | Dynamic Reserve gồm Rating Filter, Rate Table, Normalizer |
   | J–L | Priority Filter gồm Rating Filter, Rate Table, Normalizer |
   | M–N | Price Component, Block |
   | O–Q | Block Filter gồm Rating Filter, Rate Table, Normalizer |
   | R–S | Block Normal gồm Rate Table, Normalizer |

3. **Ghi thông tin Characteristic và giá trị.** Server lấy `name`, `descriptionCharspec`, `apiParameterName` và `description` để điền lần lượt vào A4, B4, C4 và D4. Server ghi `charspecValue` vào E4. Nếu `charspecValue` là `null` hoặc chuỗi rỗng, ô E4 hiển thị trống và cột E vẫn giữ tiêu đề **Charspec Value**.
4. **Ghi cây đối tượng.** Server ghi Action đầu tiên vào F4 và ghi từng đối tượng theo dạng `ID_Tên`. Các nhánh cùng cha ở các cột khác nhau bắt đầu trên cùng một dòng. Các đối tượng cùng cha và cùng cột xếp lần lượt từ trên xuống, để trống những vị trí thiếu dữ liệu.
5. **Gộp ô theo cây.** Server gộp dọc ô cha theo số dòng mà nhánh dài nhất chiếm. Ví dụ, nếu Action đầu tiên có nhánh Dynamic Reserve chiếm dòng 4 và 5, còn Block Normal chỉ dùng dòng 4, hệ thống gộp ô Action qua `F4:F5` và bắt đầu Action tiếp theo ở `F6`. Khi toàn bộ cây chiếm nhiều dòng, server gộp dọc riêng từng cột A–E từ dòng 4 đến dòng cuối. Cột E vẫn được gộp khi giá trị trống.
6. **Ghi và trả file.** Nếu danh sách Action rỗng, file vẫn có tiêu đề và thông tin Characteristic ở dòng 4, gồm ô Charspec Value. Server ghi workbook vào bộ nhớ, trả HTTP 200 cùng file đính kèm `ObjectsUseCharspec.xls` với `Content-Type: application/vnd.ms-excel`.
