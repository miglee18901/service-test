# API export characteristic: đối chiếu code trong ảnh

Luồng export ghép bốn projection có gốc Action. Xem [phạm vi query và ánh xạ cột](characteristic-export-query-audit.md).

Controller và thân hàm `exportObjectsUseCharacteristic()` được chép theo ba ảnh
đầu. 11 ảnh bổ sung cung cấp các hằng, `buildTreeRecursiveOnly` và thân hàm Excel;
5 ảnh tiếp theo cung cấp `createTreeExcel` và `mergeEmptyCells`.
Luồng export giữ cây Action từ findTreeData và ba query Action được yêu cầu;
các nhóm độc lập còn lại giữ trong comment.
Các phần ảnh không có source vẫn là mock, được ghi rõ bên dưới.

## API

```http
GET /api/42/export?offerTemplateVersionId=99
```

Mapping trong ảnh là `/{charSpecId}/export`. `/api` là context path của dự án;
ảnh không có class-level RequestMapping nên chưa thêm prefix nào khác.

Controller giữ `ResponseEntity<Resource>`, `@PathVariable Long charSpecId`,
`@RequestParam(value = "offerTemplateVersionId")`, `throws IOException`, biến
`filename`, `InputStreamResource` và tên field service như ảnh.

```text
Content-Type: application/vnd.ms-excel
Content-Disposition: attachment; filename=ObjectsUseCharspec.xls
```

Giá trị filename là mock vì ảnh không có định nghĩa `FILE_EXPORT`/`EXTENSION`.
Thiếu query hoặc ID không chuyển thành Long trả HTTP 400 do Spring MVC xử lý.
IOException được truyền ra theo chữ ký trong ảnh. Đây là API đồng bộ, không sử
dụng session/progress của Cell import.

```bash
curl 'http://localhost:8080/api/42/export?offerTemplateVersionId=99' \
  -o ObjectsUseCharspec.xls
```

## Luồng export hiện tại

Service đọc metadata characteristic và bốn projection từ các query Action. Mỗi projection chỉ rõ loại node và cột Excel theo từng cấp. Các nhánh cùng Action được ghép chung trước khi truyền kết quả vào Excel. Các query PC-only, Block-only và Rate/filter độc lập nằm trong comment.

Vị trí cột được lưu riêng theo từng đối tượng node trong lần export. DTO dùng chung `Tree` giữ cấu trúc cha–con và thông tin nghiệp vụ.

## Bộ dữ liệu mock tương tự ảnh Excel

`findTreeData` hiện trả 12 đường dẫn, gom thành 11 Action, theo chuỗi
Action -> Price Component -> Block -> Rate Table -> Normalize. Tên/ID mô phỏng
ảnh Excel người dùng cung cấp, chẳng hạn:

```text
2043_PCRK.MK100.MIFT09
  -> 3964_price component nhieu block 6
  -> 6389_Block multi 1
  -> 4995_Rate Table test 11
  -> 1870_Charspecis1
```

Action `2971_new action` có hai PC là `3948_Price component test group` và
`3980_new PC` để kiểm tra cây phân nhánh và merge parent. Các Action khác có thể
dùng cùng PC/Block/Rate nhưng vẫn thuộc đúng nhánh cha. Repository còn fixture PC-only
và Block-only có nhãn MOCK nhưng không gọi/export hai fixture này trong luồng hiện tại.

Fixture mặc định có 13 Action. Action 2043 có đủ bốn nhánh, trong đó nhánh Dynamic có hai Rate Table và ba Normalizer để minh họa gộp ô. Action 3001 chỉ có đường Dynamic. Action 3002 chỉ có đường Block Filter, trong đó Rate Table đi qua filter. Các dòng mock giữ đúng số cột và thứ tự cặp ID/tên theo từng SELECT.

File mẫu có thể tạo từ chính response API khi chạy test với thuộc tính
`-Dexport.sample.path=<đường dẫn tuyệt đối tới file .xls>`; test đọc lại XLS và
kiểm tra chuỗi dữ liệu, nhánh Action 2971, vùng merge, ba query được giữ và việc
không gọi các nhóm độc lập đã tắt.
Hai helper chính đã được thay theo ảnh mới; giá trị mảng cột/ROW_INDEX và các
helper hỗ trợ vẫn cần source gốc để xác nhận toàn bộ bố cục OCS.

Các biến/query đã tắt vẫn nằm trong comment; luồng hiện tại không thực thi chúng.
Các nhãn IDE như `level:`, `type:` và `strings:` chỉ là inlay
hint, không phải Java source nên không đưa vào lời gọi.

## Dựng cây theo các ảnh bổ sung

`public buildTree(rows, level, type)` chuyển nguyên đối số vào
`buildTreeRecursiveOnly`. Hàm đệ quy thực hiện:

1. Tạo danh sách kết quả; rows null/rỗng thì trả danh sách rỗng.
2. Đọc `idColumn = ID_COLUMNS[level]`. Nếu cột vượt độ dài dòng đầu, dừng cấp này.
3. Gom các dòng theo ID bằng `LinkedHashMap`, giữ thứ tự ID xuất hiện đầu tiên.
4. Với mỗi nhóm, tạo `Tree dto = new CategoryDTO()`, đổi Number ID sang Long
   (null vẫn null), gán posIndex bằng độ dài dòng đầu và name từ dòng đầu của nhóm.
5. Gán treeType theo bảng dưới.
6. Nếu còn cấp trong ID_COLUMNS, đệ quy riêng nhóm hiện tại với level+1/type+2,
   đặt danh sách con vào templates và thêm node vào kết quả.

| type | treeType |
| --- | --- |
| 1 | action |
| 3 | PC |
| 5 | Block |
| 7 | Rating filter |
| 9 | Rate table |
| 11 | Normalize |

Như ảnh, null ID vẫn tạo một nhóm; không tự bỏ nhóm này. Comment kiểm tra
nameColumn vẫn là comment. Không tự thêm bước lọc hoặc sắp xếp cây khác.

## Bố cục Excel theo các ảnh bổ sung

Các hằng đã thay bằng giá trị có trong ảnh:

```java
SHEETNewTast = "ListCharacteristic";
HEADERNewTasts = {"ID", "Name", "Default Value", "API Param Name", "Description",
                 "Action", "Price Component", "Block", "Rate table", "Normalize"};
TITLENewTast = "List Characteristic ";
```

Thân `exportGeoNetZoneDataTest` giữ trình tự:

1. Tạo HSSFWorkbook, output stream và sheet; tạo font header Times New Roman
   11pt, bold, trắng; header nền PALE_BLUE, căn giữa, wrap và viền mảnh.
2. Tạo title tại dòng 0, gộp cột 0..17. Giữ nguyên việc gán font header cho
   title và lời gọi căn dọc trên headerStyle như ảnh, không tự đổi màu title.
3. Ghi dữ liệu characteristic ở dòng Excel 4, ngay dưới header, theo thứ tự
   Name, Default value, Api param name và Description. Default value lấy từ
   `descriptionCharspec` theo DTO hiện tại. Giá trị null hiển thị trống.
4. Tạo header hai tầng tại dòng 1/2, cao 25/22pt. Nhãn và vùng gộp theo bảng dưới.
5. Tạo contentStyle Times New Roman 13pt, căn trái, giữa theo chiều dọc, wrap,
   viền mảnh; ghi subheader và style các ô ở vùng merge dọc.
6. Freeze ba dòng đầu và đặt đúng 18 chiều rộng cột trong ảnh.
7. Bắt đầu data tại dòng Excel 4. Với các node có cột đích, các nhánh cùng cha ở cột khác nhau bắt đầu cùng dòng. Các node cùng cột xếp lần lượt theo chiều dọc. Vùng gộp của cha kết thúc ở dòng cuối của nhánh dài nhất. Action tiếp theo bắt đầu sau vùng đó.
8. Gộp riêng từng cột Name, Default value, Api param name và Description theo toàn bộ vùng dữ liệu của characteristic. Ghi workbook ra output stream và trả bytes.

| Cột (chỉ số từ 0) | Header tầng 1 | Header tầng 2 |
| --- | --- | --- |
| 0, 1, 2, 3, 4 | Name, Default value, Api param name, Description, Action | Merge dọc dòng 1..2 |
| 5..7 | Dynamic Reserve | Rating Filter / Rate Table / Normalizer |
| 8..10 | Priority Filter | Rating Filter / Rate Table / Normalizer |
| 11, 12 | Price Component / Block | Merge dọc dòng 1..2 |
| 13..15 | Block Filter | Rating Filter / Rate Table / Normalizer |
| 16..17 | Block Normal | Rate Table / Normalizer |

| posIndex | Cột bắt đầu ghi root |
| --- | --- |
| 8 | 5 |
| 6 | 7 |
| 4 | 8 |
| 2 | 9 |
| Mặc định | 4 |

Tham số HEADERS được giữ để tương thích chữ ký hàm. Nội dung header được định
nghĩa trực tiếp trong hàm. Bốn cột đầu lấy dữ liệu từ DTO trả về bởi
`chooseCharacteristic`.

## Các phần hỗ trợ còn mock do chưa có source

- `MockOfferTemplateVersionCharspecUseRepository`: implements hợp đồng 4 query
  [OfferTemplateVersionCharspecUseRepository](../src/main/java/org/example/repository/OfferTemplateVersionCharspecUseRepository.java)
  có native SQL theo ảnh nhưng không thực thi chúng. Tên các query lấy từ ảnh,
  dữ liệu synthetic, không thực thi SQL OCS. Trả `List<Object[]>` với schema mock
  các cặp `[numeric ID, name]` nối tiếp theo từng cấp; không coi schema này là
  projection đầy đủ cho mọi nhánh. Nhánh tree demo có 10 cột, PC-only có 8 và
  Block-only có 6. Các mock cho Dynamic, Priority và Block Filter có lần lượt 8, 8 và 12 cột, cùng thứ tự với SQL.
- `Tree`/`CategoryDTO`: DTO tối thiểu với id/name/posIndex/treeType/templates để
  chạy các setter/getter nhìn thấy. Toàn bộ định nghĩa DTO gốc chưa có.
- `ID_COLUMNS={0,2,4,6,8,10}`, `NAME_COLUMNS={1,3,5,7,9,11}` là mảng mock vì ảnh
  chưa có giá trị. Test cây dùng các cặp ID/name xen kẽ theo mảng này.
- Overload `buildTree(rows)` chưa có ảnh nên vẫn là wrapper mock, hiện dùng
  level=0/type=1 cho các root Action của dataset demo. Trước đó mock dùng type=0,
  khiến treeType null và không đáp ứng lời gọi `node.getTreeType().equals(...)`
  trong helper mới. Đây là giá trị hỗ trợ demo, không khẳng định overload OCS gốc.
- `CharacteristicOfVersionDTO`: projection hỗ trợ, đã có các getter mới theo ảnh.
- `ROW_INDEX=3` là giá trị mock, không coi là hằng gốc đã xác nhận. Dòng metadata
  và vùng data cùng có thể bắt đầu tại dòng 3 với giá trị này.
- `createHeaderCell`, `setBorderForMergedRegion`, `mergeEmptyRegion` chưa có thân
  hàm trong ảnh. Các hỗ trợ local lần lượt tạo header cell, đặt style/border trên
  vùng cha trước merge và merge phần trống không chồng các vùng đã có. Helper
  merge bỏ qua vùng đã merge để chạy được các lần quét lặp từ dòng 3 sau mỗi root.
- `FILE_EXPORT`, `EXTENSION` vẫn là giá trị local vì chưa có định nghĩa trong ảnh.
- Phần khai báo extends/implements của service bị cắt và các lớp cha không có
  trong project; không tự dựng toàn bộ hệ phân cấp service OCS.

Project dùng Apache POI 3.12. Căn lề, viền và màu nền dùng các hằng kiểu `short`
của `CellStyle` như trong ảnh. Không thêm annotation
JetBrains NotNull/Contract chỉ phục vụ IDE. Thân hàm giữ cách tạo/ghi stream và
workbook như ảnh; không thêm guard giới hạn dòng hoặc đóng tài nguyên vào body.
Giới hạn XLS thực tế vẫn do HSSF áp dụng.

## Helper ghi cây tuần tự

Các lời gọi helper cũ với cây chưa có cột đích dùng luồng tuần tự dưới đây.
Export từ bốn query dùng bố cục song song ở trên.

`createTreeExcel` dùng `nextRowIndex` làm con trỏ dòng của toàn bộ cây con:

1. Nếu treeType khác `categories`, tạo mới row tại rowIndex và ghi
   `node.getId() + "_" + node.getName()` vào columnIndex, đặt style.
2. Tăng con trỏ lên rowIndex+1. Với từng child, đệ quy tại dòng con trỏ và
   columnIndex+1, cập nhật con trỏ bằng kết quả trả về.
3. Nếu có con và vùng có nhiều dòng, đặt border rồi merge cột cha từ rowIndex
   tới nextRowIndex-1. Trả con trỏ để node bên ngoài tiếp tục ở dòng kế tiếp.
4. Với node `categories`, không ghi cell và không tăng dòng/cột: chỉ duyệt con
   tại dòng và cột hiện tại. Phần merge của nhánh này giữ là comment như ảnh.

Ảnh gọi `addMergedRegion` hai lần liên tiếp cho đúng cùng một vùng. Bản chạy
giữ một lần để tránh vùng gộp trùng. Kiểm thử đối chiếu từng vùng gộp trong file.

Dòng dữ liệu đầu tiên chứa cả bốn ô characteristic và node cây đầu tiên.
`createTreeExcel` dùng lại dòng đã tồn tại để giữ bốn ô characteristic khi
ghi node vào cột Action trở đi.

Tên trong mock row hiện không chứa sẵn tiền tố ID; helper mới tự ghép ID_Name,
tránh kết quả như `2043_2043_tên`. treeType phải khác null, như tiền điều kiện
ngầm của biểu thức equals trong ảnh.

`mergeEmptyCells` quét startRow..endRow, coi cell null/BLANK hoặc STRING chỉ có
khoảng trắng là rỗng. Hàm giữ emptyStart, gọi mergeEmptyRegion cho đoạn rỗng dài
hơn một dòng khi gặp cell có giá trị và xử lý riêng đoạn rỗng cuối dải. Numeric
0 và formula không bị coi là rỗng. Phép kiểm tra loại ô dùng hằng
`Cell.CELL_TYPE_*` của POI 3.12.

## File và kiểm thử

| File | Vai trò |
| --- | --- |
| [OfferTemplateVersionCharspecUseController.java](../src/main/java/org/example/controller/OfferTemplateVersionCharspecUseController.java) | Controller theo ảnh |
| [OfferTemplateVersionCharspecUseService.java](../src/main/java/org/example/service/OfferTemplateVersionCharspecUseService.java) | Thân hàm theo ảnh; helper mock nằm riêng bên dưới |
| [MockOfferTemplateVersionCharspecUseRepository.java](../src/main/java/org/example/client/MockOfferTemplateVersionCharspecUseRepository.java) | Query/data mock |
| [Tree.java](../src/main/java/org/example/dao/Tree.java) | DTO hỗ trợ cây |
| [CategoryDTO.java](../src/main/java/org/example/dao/CategoryDTO.java) | Subtype được khởi tạo trong ảnh |
| [CharacteristicOfVersionDTO.java](../src/main/java/org/example/dao/CharacteristicOfVersionDTO.java) | DTO mock |
| [ExcelUtils.java](../src/main/java/org/example/utils/ExcelUtils.java) | Body export theo ảnh và helper chưa có source |

Test kiểm tra API download, bốn projection, ghép Action và cột đích. Khi cây cơ bản trống, ba query Action còn lại vẫn có thể trả dữ liệu. Test mới kiểm tra nhóm cây theo ID, thứ tự, sáu cấp/treeType, null và
điểm dừng; XLS hai tầng header/merge/font/width/freeze, metadata null, mapping
posIndex, node riêng từng dòng, categories trong suốt, merge cha, khoảng trắng,
numeric 0 và quét merge lặp không chồng vùng. Chưa kiểm thử DB và các helper hỗ
trợ OCS thật.
