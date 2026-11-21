# Phạm vi bốn query export characteristic

Bốn query bao phủ bốn đường dẫn có gốc Action của mẫu Excel hiện tại.

| Query | Cặp ID và tên | Cột Excel |
| --- | --- | --- |
| findTreeData | Action → PC → Block → Rate Table → Normalizer | E → L → M → Q → R |
| findActionDynamicFilterRateTableNormalizer | Action → Dynamic Filter → Rate Table → Normalizer | E → F → G → H |
| findActionPriorityFilterRateTableNormalizer | Action → Priority Filter → Rate Table → Normalizer | E → I → J → K |
| findActionPriceComponentBlockFilterRateTableNormalizer | Action → PC → Block → Block Filter → Rate Table → Normalizer | E → L → M → N → O → P |

Service ghép theo ID dưới cùng cha và cột đích. Cùng Action dùng chung gốc, cùng PC và Block dưới Action có thể dùng chung node giữa Block Normal và Block Filter. Dynamic và Priority giữ riêng ngay cả khi ID Rating Filter trùng nhau. Các projection tương ứng có 10, 8, 8 và 12 cột.

Query Block Filter lấy Rate Table qua mapping của Rating Filter. SELECT lấy ID và tên từ cùng bảng Rate Table, còn Rate Table Columns cũng nối vào chính bảng này. Quyết định nghiệp vụ ở đây là đường qua filter đủ điều kiện, nên query không yêu cầu mapping Block → Rate Table trực tiếp.

Trong ảnh, query Block Filter chọn ID Rate Table qua `brtm` và tên qua `rfrtm`. Bản sửa dùng `rt.RATE_TABLE_ID` cho cả projection và thứ tự sắp xếp. Cột Normalizer trong `ORDER BY` dùng `nor.NORMALIZER_ID`, cùng biểu thức với `SELECT DISTINCT`. Ba query còn lại giữ logic trong ảnh, gồm `JOIN price_component` qua `pcbm.price_component_id` của query đầu.

Các query dùng INNER JOIN và lọc theo characteristic/domain ở mapping normalizer. Chúng bao phủ những đường dẫn nối tới normalizer phù hợp. Phạm vi lấy quan hệ theo Offer Template Version vẫn cần xác nhận với schema OCS vì version chỉ được truyền vào chooseCharacteristic.

Hợp đồng SQL nằm trong [repository](../src/main/java/org/example/repository/OfferTemplateVersionCharspecUseRepository.java). API hiện được cấp dữ liệu từ mock có cùng cấu trúc projection. Để xác nhận trên MySQL cần repository gắn với entity OCS. Script [kiểm chứng SQL](../scripts/verify_characteristic_export_queries.py) chạy bốn query trên SQLite trong bộ nhớ để kiểm tra projection, bộ lọc và đường Block Filter. Test API đọc lại XLS để kiểm tra bốn nhánh, vị trí cột và vùng merge.
