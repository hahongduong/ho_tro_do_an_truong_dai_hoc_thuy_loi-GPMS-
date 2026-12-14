# Bộ file test import sinh viên (`POST /student/import`)

- Request: `multipart/form-data`, chỉ có part `file` là file Excel. **Không** truyền học kỳ: BE tự thêm sinh viên vào **năm học + học kỳ hiện tại** (ký hiệu **HK_HT**).
- Mã SV dùng dải `2251180001`–`2251180082`. Mặc định email = `mã SV + @gmail.com`, SĐT = `09` + 8 số cuối của mã SV (VD: `2251180001` → `0951180001`).
- Ngành dùng 5 ngành trong `tlu_gpms_system/DB_UPDATE/DATA_ROLE_PERMISSION.txt`. Ô Ngành nhận tên ngành (không phân biệt hoa/thường) hoặc mã ngành (VD `KTPM01`).
- Import **theo đúng thứ tự file**.
- Sinh viên mới được tạo kèm đề tài (`thesis_topic`) trong HK_HT: `IN_PROGRESS`, Giai đoạn 1.
- `T05` (giáo viên) dùng email/SĐT của sinh viên trong S01, nên phải import S01 trước T05.
- Dòng lỗi không làm hỏng cả file: các dòng hợp lệ vẫn được lưu (HTTP 200, code `1000`, message "Xử lý file import hoàn tất"). Chỉ lỗi toàn file / phạm vi ngành / học kỳ mới trả lỗi và không lưu dòng nào.
- Thông báo trùng tài khoản luôn có dạng `<các trường bị trùng> trùng với tài khoản đã tồn tại trong hệ thống` (code `3014`), các trường xếp theo thứ tự `Mã sinh viên, Email, Số điện thoại`.
- Cảnh báo (`1101`, `1102`) có `status = WARNING` trong `rowResults`, không làm thay đổi DB.
- Thứ tự kiểm tra trước khi xử lý từng dòng: **file** (`4000`) → **phạm vi ngành** của người import (`3018`) → **học kỳ hiện tại** (`3030` / `3023`).

## Chuẩn bị học kỳ

**HK_HT** là học kỳ thật đang diễn ra trong DB, BE lấy qua `SemesterService.findCurrentSemesterEntity()`: học kỳ chứa ngày hôm nay, không có thì lấy học kỳ đầu tiên có `status = 'ONGOING'`. Kiểm tra bằng `GET /semester/current` hoặc:

```sql
SELECT id, name, start_date, end_date, status FROM semester
WHERE CURDATE() BETWEEN start_date AND end_date OR status = 'ONGOING';
```

Phải có đúng 1 học kỳ hiện tại thì các case dưới mới cho kết quả như bảng.

Tạo thêm học kỳ cũ **HK_OLD** (dùng cho S17 và SI69):

```sql
INSERT INTO semester (public_id, name, academic_year, term, start_date, end_date, status, created_at, updated_at) VALUES
(UUID_TO_BIN(UUID()), 'Học kỳ 1 năm học 2000-2001', '2000-2001', 'Học kỳ 1', '2000-09-01', '2001-01-15', 'COMPLETED', NOW(), NOW());
```

> Nếu `UUID_TO_BIN` lỗi do bảng có cột bắt buộc khác, tạo học kỳ qua API tạo học kỳ của Admin với cùng tên và ngày như trên.

## Chạy lại từ đầu

```sql
DELETE t FROM thesis_topic t JOIN student s ON s.id = t.student_id
JOIN account a ON a.id = s.account_id
WHERE a.email LIKE '22511800%@gmail.com';
DELETE ur FROM user_role ur JOIN account a ON a.id = ur.user_id
WHERE a.email LIKE '22511800%@gmail.com';
DELETE s FROM student s JOIN account a ON a.id = s.account_id
WHERE a.email LIKE '22511800%@gmail.com';
DELETE FROM account WHERE email LIKE '22511800%@gmail.com';
```

Muốn xóa luôn HK_OLD (sau khi đã xóa `thesis_topic` ở trên):

```sql
DELETE FROM semester WHERE name = 'Học kỳ 1 năm học 2000-2001';
```

> Nếu đã chạy `T05` của giáo viên thì xóa giáo viên trước (xem README của `teacher_import`).

## Lỗi học kỳ (cả file, không lưu dòng nào)

Chỉ chạy trên **DB test**. Các case này cần tạm "tắt" học kỳ hiện tại, nhớ khôi phục ngay sau đó:

```sql
-- 1. Sao lưu rồi đẩy mọi học kỳ đang diễn ra sang tương lai -> không còn học kỳ hiện tại
CREATE TABLE semester_bak AS SELECT id, start_date, end_date, status FROM semester;
UPDATE semester
SET start_date = DATE_ADD(start_date, INTERVAL 200 YEAR), end_date = DATE_ADD(end_date, INTERVAL 200 YEAR), status = 'UPCOMING'
WHERE CURDATE() BETWEEN start_date AND end_date OR status = 'ONGOING';
```

| ID | File | Chuẩn bị | Kết quả mong đợi |
| :--- | :--- | :--- | :--- |
| SI68 | `S01_hop_le_them_moi.xlsx` | Sau bước 1 (không có học kỳ hiện tại) | HTTP 409, code `3030`: Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên |
| SI72 | `S12_file_gia_xlsx.xlsx` | Sau bước 1 | HTTP 400, code `4000`: File import phải có định dạng .xlsx (file được kiểm tra trước học kỳ) |
| SI69 | `S01_hop_le_them_moi.xlsx` | Sau bước 1, chạy `UPDATE semester SET status = 'ONGOING' WHERE name = 'Học kỳ 1 năm học 2000-2001';` (HK_OLD bị kẹt `ONGOING` dù đã qua ngày kết thúc) | HTTP 409, code `3023`: Học kỳ đã kết thúc, không thể thêm sinh viên |

```sql
-- 2. Khôi phục
UPDATE semester s JOIN semester_bak b ON b.id = s.id
SET s.start_date = b.start_date, s.end_date = b.end_date, s.status = b.status;
UPDATE semester SET status = 'COMPLETED' WHERE name = 'Học kỳ 1 năm học 2000-2001';
DROP TABLE semester_bak;
```

> Chạy SI68, SI72, SI69 trước SI01 để DB còn trống. Sau các case này kiểm tra không có sinh viên `22511800%` nào được tạo.
>
> SI70, SI71 (truyền `semesterId` không tồn tại / sai định dạng) đã bỏ vì API không còn nhận học kỳ. Nếu FE cũ vẫn gửi `?semesterId=...` thì tham số bị bỏ qua, sinh viên vẫn vào HK_HT.

## Lỗi theo từng dòng (HK_HT)

| ID | File | Dòng | Mã SV | Dữ liệu test | Kết quả mong đợi |
| :--- | :--- | :--- | :--- | :--- | :--- |
| SI01 | `S01_hop_le_them_moi.xlsx` | 2–16 | 0001–0015 | 15 SV hợp lệ, xoay vòng đủ 5 ngành | Cả 15 dòng: Thêm sinh viên thành công. Mỗi SV có 1 `thesis_topic` ở HK_HT: `IN_PROGRESS`, Giai đoạn 1 |
| SI02 | `S02_loi_dinh_dang_tung_o.xlsx` | 2 | `225118001` | Mã SV 9 số | Mã sinh viên phải gồm đúng 10 chữ số |
| SI03 | | 3 | 0017 | Họ `Vũ Thị 2` | Họ không được chứa số và kí tự đặc biệt |
| SI04 | | 4 | 0018 | Tên `Nhung Anh` (2 từ) | Tên chỉ được chứa chữ cái |
| SI05 | | 5 | 0019 | Email `2251180019@gmail` | Email không đúng định dạng |
| SI06 | | 6 | 0020 | SĐT `1951180020` | Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0 |
| SI07 | | 7 | 0021 | Khóa `64` | Khóa học không đúng định dạng (VD: K64) |
| SI08 | | 8 | 0022 | Lớp `64CNTT@1` | Tên lớp không được chứa ký tự đặc biệt |
| SI09 | | 9 | 0023 | Ngành `Khoa học máy tính` | Ngành học không tồn tại trong hệ thống |
| SI10 | `S03_o_trong_va_nhieu_loi.xlsx` | 2 | (trống) | Trống mã SV **và** họ (2 lỗi) | Mã sinh viên và Họ không hợp lệ, vui lòng kiểm tra lại |
| SI11 | | 3 | 0025 | Trống họ | Họ không được để trống |
| SI12 | | 4 | 0026 | Trống tên | Tên không được để trống |
| SI13 | | 5 | 0027 | Trống email | Email không được để trống |
| SI14 | | 6 | 0028 | Trống SĐT | Số điện thoại không được để trống |
| SI15 | | 7 | 0029 | Trống khóa | Khóa học không được để trống |
| SI16 | | 8 | 0030 | Trống lớp | Tên lớp không được để trống |
| SI17 | | 9 | 0031 | Trống ngành | Ngành học không được để trống |
| SI18 | | 10 | 0032 | SĐT `12345` + khóa `K6` (2 lỗi) | Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại |
| SI19 | `S04_email_duoi_gmail.xlsx` | 2 | 0033 | `2251180033@GMAIL.COM` (chữ hoa) | Thêm sinh viên thành công, email lưu chữ thường |
| SI20 | | 3 | 0034 | `@e.tlu.edu.vn` | Email sinh viên phải có đuôi @gmail.com |
| SI21 | | 4 | 0035 | `@sub.gmail.com` | Email sinh viên phải có đuôi @gmail.com |
| SI22 | | 5 | 0036 | `@gmail.com.vn` | Email sinh viên phải có đuôi @gmail.com |
| SI23 | | 6 | 0037 | `nguyen van@gmail.com` (có dấu cách) | Email không đúng định dạng |
| SI24 | `S05_trung_trong_file.xlsx` | 2, 3 | 0038 (×2) | Cùng mã SV, khác email và SĐT | Cả 2 dòng: Mã sinh viên bị trùng với dòng khác trong file |
| SI25 | | 4, 5 | 0040, 0041 | Cùng email, dòng 5 viết hoa `2251180040@GMAIL.COM` | Cả 2 dòng: Email bị trùng với dòng khác trong file |
| SI26 | | 6, 7 | 0042, 0043 | Cùng SĐT `0951180042` | Cả 2 dòng: Số điện thoại bị trùng với dòng khác trong file |
| SI27 | | 8 | 0044 | Hợp lệ | Thêm sinh viên thành công |
| SI28 | | 9, 10 | 0045 (×2) | Trùng cả mã SV và email (2 lỗi) | Cả 2 dòng: Mã sinh viên và Email không hợp lệ, vui lòng kiểm tra lại |
| SI29 | `S06_o_so_va_chuan_hoa.xlsx` | 2 | 0046 | Mã SV nhập dạng **ô số** | Thêm sinh viên thành công |
| SI30 | | 3 | 0047 | Khóa `k64`, họ `␣␣Nghiêm␣␣␣Thị␣␣` | Thêm sinh viên thành công, lưu `K64` và `Nghiêm Thị` |
| SI31 | | 4 | — | Dòng trống hoàn toàn | Bị bỏ qua, không có trong kết quả |
| SI32 | | 5 | 0048 | SĐT nhập dạng **ô số** (mất số 0 đầu → `951180048`) | Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0 |
| SI33 | | 6 | 0049 | Ngành viết thường `kỹ thuật phần mềm` | Thêm sinh viên thành công |
| SI34 | `S13_tieu_de_hoa_thuong_khoa_cu.xlsx` | 2 | 0060 | Tiêu đề viết hoa/thường lẫn lộn, cột khóa ghi `Khoá` | File hợp lệ. Dòng 2: Thêm sinh viên thành công |

### Đối chiếu DB cùng học kỳ: `S07_doi_chieu_db_sau_S01.xlsx` (import S01 trước)

| ID | Dòng | Mã SV | Dữ liệu test | Kết quả mong đợi |
| :--- | :--- | :--- | :--- | :--- |
| SI35 | 2 | 0001 | Y hệt S01 | Cảnh báo `1101`: Sinh viên đã có trong học kỳ, thông tin không thay đổi |
| SI36 | 3 | 0002 | Đổi lớp `64HTTT1` → `64HTTT2` | Đã cập nhật: Lớp |
| SI37 | 4 | 0003 | Đổi lớp → `64CNTT3` và SĐT → `0988180003` | Đã cập nhật: Lớp, Số điện thoại |
| SI38 | 5 | 0004 | Đổi SĐT sang `0951180015` (SĐT của SV 0015) | Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống. DB không đổi |
| SI39 | 6 | 0005 | Đổi khóa K64 → K65 (thông tin bất biến) | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI40 | 7 | 0006 | Họ viết thường `vũ thị` (so khớp phân biệt hoa/thường) | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI41 | 8 | 0007 | Mã cũ + email `2251180050@gmail.com` + SĐT `0951180050` mới | Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống |
| SI42 | 9 | 0051 | Mã mới + email của SV 0008 + SĐT mới | Email trùng với tài khoản đã tồn tại trong hệ thống |
| SI43 | 10 | 0052 | Mã mới + email mới + SĐT của SV 0009 | Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI44 | 11 | 0010 | Mã + email của SV 0010, đổi tên `Lan` → `Lanh`, SĐT mới | Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống |
| SI45 | 12 | 0011 | Mã + SĐT của SV 0011, email mới | Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI46 | 13 | 0055 | Mã mới + email + SĐT của SV 0012 | Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI47 | 14 | 0013 | Mã của SV 0013 + email của SV 0014 + SĐT của SV 0013 | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| SI48 | 15 | 0056 | SV mới hợp lệ | Thêm sinh viên thành công |

### Trạng thái đề tài: S08 → SQL → S16 (cùng học kỳ) → SQL → S17 (đề tài ở học kỳ khác)

**Bước 1.** Import `S08_nen_hoc_ki_A.xlsx`:

| ID | Dòng | Mã SV | Kết quả mong đợi |
| :--- | :--- | :--- | :--- |
| SI49 | 2–13 | 0070–0081 | Cả 12 dòng: Thêm sinh viên thành công. Mỗi SV có `thesis_topic` ở HK_HT: `IN_PROGRESS` |

**Bước 2.** Chạy SQL dựng các trạng thái đề tài ở HK_HT (mỗi SV 0070–0081 lúc này chỉ có 1 đề tài):

```sql
-- 0071, 0076: đã hoàn thành đồ án trong HK_HT
UPDATE thesis_topic t JOIN student s ON s.id = t.student_id
SET t.status = 'COMPLETED'
WHERE s.student_code IN ('2251180071', '2251180076');

-- 0072, 0074, 0079: bị đình chỉ trong HK_HT
UPDATE thesis_topic t JOIN student s ON s.id = t.student_id
SET t.status = 'DISQUALIFIED', t.disqualification_reason = 'Không nộp đề cương đúng hạn'
WHERE s.student_code IN ('2251180072', '2251180074', '2251180079');

-- 0073, 0080: đã hủy trong HK_HT
UPDATE thesis_topic t JOIN student s ON s.id = t.student_id
SET t.status = 'CANCELLED'
WHERE s.student_code IN ('2251180073', '2251180080');

-- 0075: khóa đăng nhập (đề tài vẫn IN_PROGRESS)
UPDATE account a JOIN student s ON s.account_id = a.id
SET a.status = 0
WHERE s.student_code = '2251180075';

-- 0077: có tài khoản nhưng chưa có đề tài ở kỳ nào
DELETE t FROM thesis_topic t JOIN student s ON s.id = t.student_id
WHERE s.student_code = '2251180077';
```

0070, 0078, 0081 giữ nguyên (`IN_PROGRESS` ở HK_HT).

**Bước 3.** Import `S16_cung_hoc_ki_sau_S08.xlsx` (cùng học kỳ HK_HT):

| ID | Dòng | Mã SV | Trạng thái trước | Dữ liệu test | Kết quả mong đợi |
| :--- | :--- | :--- | :--- | :--- | :--- |
| SI73 | 2 | 0070 | `IN_PROGRESS` | Y hệt S08 | Cảnh báo `1101`: Sinh viên đã có trong học kỳ, thông tin không thay đổi |
| SI74 | 3 | 0078 | `IN_PROGRESS` | Đổi lớp `64ANM1` → `64ANM2` | Đã cập nhật: Lớp. Đề tài giữ nguyên |
| SI75 | 4 | 0071 | `COMPLETED` | Y hệt S08 | Cảnh báo `1102`: Sinh viên đã hoàn thành đồ án trong học kỳ này |
| SI76 | 5 | 0076 | `COMPLETED` | Đổi lớp `64HTTT1` → `64HTTT2` | Cảnh báo `1102`: Sinh viên đã hoàn thành đồ án trong học kỳ này. DB **không** đổi lớp |
| SI77 | 6 | 0072 | `DISQUALIFIED` | Y hệt S08 | Đã khôi phục đồ án của sinh viên trong học kỳ. Đề tài về `IN_PROGRESS`, `disqualification_reason = NULL`, giữ giai đoạn |
| SI78 | 7 | 0074 | `DISQUALIFIED` | Đổi SĐT → `0988180074` | Đã khôi phục đồ án của sinh viên trong học kỳ. Đã cập nhật: Số điện thoại |
| SI79 | 8 | 0073 | `CANCELLED` | Đổi lớp → `64ANM2` và SĐT → `0988180073` | Đã khôi phục đồ án của sinh viên trong học kỳ. Đã cập nhật: Lớp, Số điện thoại |
| SI80 | 9 | 0077 | Không có đề tài | Y hệt S08 | Đã thêm sinh viên vào học kỳ. Có `thesis_topic` mới ở HK_HT: `IN_PROGRESS`, Giai đoạn 1 |
| SI81 | 10 | 0075 | `IN_PROGRESS`, tài khoản bị khóa | Y hệt S08 | Cảnh báo `1101`. `account.status` vẫn = 0 (import không mở khóa) |

**Bước 4.** Vì import luôn vào HK_HT, để test "đề tài ở học kỳ khác" ta chuyển đề tài của 5 SV sang HK_OLD:

```sql
UPDATE thesis_topic t JOIN student s ON s.id = t.student_id
SET t.semester_id = (SELECT id FROM semester WHERE name = 'Học kỳ 1 năm học 2000-2001')
WHERE s.student_code IN ('2251180070', '2251180076', '2251180078', '2251180079', '2251180080');
```

Sau bước này 0070, 0078 có đề tài `IN_PROGRESS`, 0076 `COMPLETED`, 0079 `DISQUALIFIED`, 0080 `CANCELLED`, tất cả ở HK_OLD và **không** có đề tài ở HK_HT.

**Bước 5.** Import `S17_hoc_ki_khac_sau_S16.xlsx` (vào HK_HT):

| ID | Dòng | Mã SV | Đề tài ở HK_OLD | Dữ liệu test | Kết quả mong đợi |
| :--- | :--- | :--- | :--- | :--- | :--- |
| SI82 | 2 | 0070 | `IN_PROGRESS` | Y hệt S08 | Sinh viên đang làm đồ án ở học kỳ khác (`3025`) |
| SI83 | 3 | 0076 | `COMPLETED` | Y hệt S08 | Sinh viên đã hoàn thành đồ án ở học kỳ trước, không thể thêm vào học kỳ mới (`3024`) |
| SI84 | 4 | 0079 | `DISQUALIFIED` | Y hệt S08 | Đã thêm sinh viên vào học kỳ. Có đề tài mới ở HK_HT (`IN_PROGRESS`, Giai đoạn 1), đề tài HK_OLD vẫn `DISQUALIFIED` |
| SI85 | 5 | 0080 | `CANCELLED` | Đổi lớp `64KTPM1` → `64KTPM2` | Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp |
| SI86 | 6 | 0078 | `IN_PROGRESS` | Đổi lớp `64ANM2` → `64ANM3` | Sinh viên đang làm đồ án ở học kỳ khác (`3025`). DB vẫn lớp `64ANM2` |
| SI87 | 7 | 0082 | — (SV mới) | Hợp lệ | Thêm sinh viên thành công. Có đề tài ở HK_HT |

> S16 và S17 chỉ chạy được 1 lần sau bước 2 / bước 4. Muốn chạy lại, chạy "Chạy lại từ đầu" rồi làm lại từ S08 (S01 không bắt buộc cho nhóm này).

## Phạm vi ngành: `S15_pham_vi_nganh_truong_nganh.xlsx` (Trưởng ngành Kỹ thuật phần mềm import)

Chuẩn bị: Admin import S01 (sinh viên) và T01 (giáo viên), rồi gán gv.test01 làm Trưởng ngành KTPM theo mục "Phạm vi ngành" trong README của `teacher_import`. Import S15 bằng token mới của gv.test01.

| ID | Dòng | Mã SV | Dữ liệu test | Kết quả mong đợi |
| :--- | :--- | :--- | :--- | :--- |
| SI58 | 2 | 0061 | Ngành `Kỹ thuật phần mềm` | Thêm sinh viên thành công |
| SI59 | 3 | 0062 | Ngành `Hệ thống thông tin` | Bạn không có quyền thao tác trên ngành này. Không lưu |
| SI60 | 4 | 0063 | Ngành ghi bằng mã `KTPM01` | Thêm sinh viên thành công, lưu ngành Kỹ thuật phần mềm |
| SI61 | 5 | 0064 | Ngành ghi bằng mã `HTTT01` | Bạn không có quyền thao tác trên ngành này. Không lưu |
| SI62 | 6 | 0065 | Ngành `Khoa học máy tính` (không có trong hệ thống) | Ngành học không tồn tại trong hệ thống (lỗi ngành không tồn tại được báo trước lỗi phạm vi) |
| SI63 | 7 | 0066 | SĐT `12345` + ngành `Công nghệ thông tin` (2 lỗi) | Số điện thoại và Ngành không hợp lệ, vui lòng kiểm tra lại |
| SI64 | 8 | 0006 | Y hệt S01 (ngành Kỹ thuật phần mềm) | Cảnh báo `1101`: Sinh viên đã có trong học kỳ, thông tin không thay đổi |
| SI65 | 9 | 0002 | Dữ liệu của SV 0002 (ngành thật là Hệ thống thông tin) nhưng ghi ngành `Kỹ thuật phần mềm` | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống. DB không đổi ngành |
| SI66 | 10 | 0007 | Y hệt S01 (ngành Hệ thống thông tin) | Bạn không có quyền thao tác trên ngành này. DB không đổi |
| SI67 | — | — | Chạy `UPDATE major SET head_account_id = NULL WHERE code = 'KTPM01';`, giữ nguyên token của gv.test01 rồi import lại S15 | HTTP 403, code `3018`: Bạn không có quyền thao tác trên ngành này. Không lưu dòng nào (kiểm tra trước học kỳ) |

> Nếu đã chạy S07 trước S15 thì dòng 9 (SV 0002 đã đổi lớp sang `64HTTT2`) vẫn cho kết quả như SI65. Muốn chạy lại SI58–SI66, xóa sinh viên 0061 và 0063 (hoặc chạy lại từ đầu) và gán lại Trưởng ngành.

## Lỗi toàn file (HTTP 400, code 4000, không lưu dòng nào)

| ID | File | Nội dung | Message |
| :--- | :--- | :--- | :--- |
| SI53 | `S09_sai_tieu_de.xlsx` | Cột A ghi `Mã SV` (mã 0057) | Dòng tiêu đề không đúng với file mẫu |
| SI54 | `S10_co_o_gop.xlsx` | Gộp ô Lớp + Ngành ở dòng 2 (mã 0058–0059) | File import không được chứa ô bị gộp |
| SI55 | `S11_chi_co_tieu_de.xlsx` | Chỉ có dòng tiêu đề | File import không có dòng dữ liệu nào |
| SI56 | `S12_file_gia_xlsx.xlsx` | File text đổi đuôi thành `.xlsx` | File import phải có định dạng .xlsx |
| SI57 | `S14_file_rong_0_byte.xlsx` | File 0 byte | File import không được để trống |

> ID SI50–SI52 (kích hoạt lại tài khoản) đã bỏ vì import không còn đụng tới trạng thái tài khoản; trường hợp tương ứng nay là SI77–SI81.
>
> Đã đọc lại các file bằng `StudentExcelReader` + `StudentRowValidator` của BE. Kết quả định dạng, ô trống, đuôi email, ô số và lỗi toàn file khớp bảng trên. Trùng trong file, đối chiếu DB (S07, S16, S17), học kỳ (SI68, SI69, SI72) và phạm vi ngành (S15) được suy ra từ `UserServiceImpl` nên cần chạy API thật để xác nhận.
