# ĐẶC TẢ KỸ THUẬT: TÍNH NĂNG THÊM DANH SÁCH SINH VIÊN (IMPORT EXCEL & NHẬP THỦ CÔNG)

> **Mục đích tài liệu:** Tài liệu này cung cấp đặc tả nghiệp vụ và kỹ thuật chi tiết cho AI Coding Agent để triển khai tính năng thêm sinh viên đầu kì dành cho **Trưởng bộ môn** (Head of Department). Yêu cầu tuân thủ chính xác 100% các quy tắc kiểm tra dữ liệu, thông báo lỗi, cơ chế lưu một phần (Partial Import) và tối ưu hiệu năng truy vấn.

> **Trạng thái:** Đã triển khai (2026-10-17). Các mục bên dưới đã được cập nhật theo code thực tế. Những chỗ khác với thiết kế ban đầu được tổng hợp ở **Mục 0**.

---

## 0. CÁC ĐIỂM THAY ĐỔI SO VỚI THIẾT KẾ BAN ĐẦU

| # | Thiết kế ban đầu | Triển khai thực tế | Lý do |
| :--- | :--- | :--- | :--- |
| 1 | Giới hạn số dòng tối đa (VD: 1.000 dòng) | **Không giới hạn** số dòng | Theo yêu cầu nghiệp vụ |
| 2 | Ngành phải thuộc quyền quản lý của Bộ môn hiện tại | Kiểm tra theo **phạm vi ngành** của người import (`MajorScopeResolver`): có quyền `ACCESS_ALL_MAJORS` → mọi ngành; còn lại → các ngành mà người đó là Trưởng ngành (`Major.head`). Phạm vi rỗng → chặn cả lô `3018`; ngành của dòng ngoài phạm vi → dòng đó lỗi `3018` (Mục 4.1) | Phạm vi được query lại mỗi request (không lưu trong JWT) để đổi Trưởng ngành thì người cũ mất quyền ngay |
| 3 | Query 3 dùng `LOWER(a.email) IN :emails` | `a.email IN :emails` (không `LOWER`) | Email luôn được lưu dạng chữ thường; collation `*_ci` của MySQL đã không phân biệt hoa/thường; bọc `LOWER()` làm mất index |
| 4 | Entity `Major` chỉ có `name` | Thêm cột `code` (unique, nullable) | Dùng làm key phụ cho `majorMap`; để nullable vì bảng `major` đã có dữ liệu cũ |
| 5 | Nhập thủ công TH2/TH3 trả `400` hoặc `409` | Chốt **`409 Conflict`**, code `3014` `ACCOUNT_DUPLICATED`, message liệt kê các trường trùng (thứ tự Mã sinh viên, Email, Số điện thoại) | Theo yêu cầu nghiệp vụ |
| 6 | TH4 (nhập thủ công) trả "trạng thái cảnh báo" | **HTTP 200**, mã `11xx` (hiện là `1101`, xem #11) | Mã `2001` (ví dụ ban đầu) đã bị `FORBIDDEN` dùng |
| 7 | `rowNumber` bắt đầu từ dòng dữ liệu | `rowNumber` = **số dòng thật trên Excel** (dòng tiêu đề = 1, dòng dữ liệu đầu tiên = 2) | FE/người dùng đối chiếu trực tiếp với file |
| 8 | API cũ `POST /student` nhận danh sách (seed dữ liệu mẫu) | Đã **xóa**; `POST /student` giờ nhận **1 sinh viên** (Cách 2) | Theo yêu cầu nghiệp vụ |
| 9 | Ô bị gộp trong "vùng dữ liệu" | Từ chối nếu vùng gộp bắt đầu trong **8 cột A–H**; gộp ở cột ngoài vùng (I trở đi) được bỏ qua | Làm rõ phạm vi "vùng dữ liệu" |
| 10 | Kiểm tra trùng trong file trên mọi dòng | Chỉ đếm trùng trên các ô **đã qua bước Trống và Định dạng** của cột đó | Đảm bảo fail-fast: 1 ô không sinh 2 lỗi |
| 11 | TH1/TH5 cùng báo "Thêm sinh viên thành công"; TH4 luôn báo vàng `1100`, không lưu | Message tách theo kết quả (Mục 6). Sinh viên đang hoạt động mà đổi lớp/SĐT thì **được cập nhật**; nhập y hệt thì báo vàng `1101`. Áp dụng cho **cả nhập thủ công và import Excel** (dòng thành công trong Excel cũng có message). Sinh viên không còn dùng `1100` | Báo "Thêm thành công" với sinh viên đã có là gây hiểu nhầm; TBM cần biết đã thêm mới hay cập nhật field nào |
| 13 | `Student.status` đánh dấu sinh viên làm đồ án kì này; có TH5 "kích hoạt lại", Cách 3 `PATCH /student/{publicId}/activate`, bộ lọc `status` ở `GET /student` | **Xóa** `Student.status`, TH5 (gộp vào TH4), Cách 3, bộ lọc `status`, `STUDENT_ALREADY_ACTIVE`, enum `AccountStatusFilter`. Ràng buộc tắt Khoa đếm sinh viên theo `Account.status = true`. Chạy `DB_UPDATE/DROP_STUDENT_STATUS.sql` để xóa cột | Không còn quy tắc nghiệp vụ nào dùng: tham gia đồ án từng kì do `thesis_topic` (gắn học kì) quyết định, khóa/mở đăng nhập dùng `Account.status`. Permission `UPDATE_STUDENT_STATUS` vẫn giữ trong `DATA_ROLE_PERMISSION.txt` |
| 12 | `phone` không kiểm tra trùng | **Mỗi SĐT chỉ thuộc về 1 tài khoản**: trùng trong file → `PHONE_DUPLICATED_IN_FILE`; SĐT đã thuộc tài khoản khác trong DB → `ACCOUNT_DUPLICATED` (`3014`, `409`), message có `Số điện thoại`. Dùng chung luật với thêm giáo viên (Mục 4.1, 4.2) | Theo yêu cầu nghiệp vụ. Cột `phone` trong DB **chưa** có `unique` vì dữ liệu cũ có thể đã trùng, luật chỉ được kiểm tra ở code |
| 14 | Thêm sinh viên không gắn học kì; `GET /student` trả mọi sinh viên | Import / nhập tay luôn thêm sinh viên vào **học kì hiện tại** (BE tự xác định, FE không gửi học kì); mỗi lần thêm tạo/khôi phục 1 `thesis_topic` của kì đó (Mục 4.3). `GET /student` chỉ trả sinh viên **có `thesis_topic` trong kì được chọn** (mặc định kì hiện tại), thêm cột Bộ môn, Đề tài, GVHD, Trạng thái và bộ lọc `status` (Mục 6.2) | Requirement mới (2026-10-29): việc sinh viên tham gia đồ án kì nào do bảng `thesis_topic` quyết định |
| 15 | Phạm vi ngành (#2) áp cho cả xem lẫn ghi: Trưởng ngành chỉ xem được sinh viên ngành mình | Phạm vi ngành **chỉ áp cho thao tác ghi** (import, nhập tay, sửa, xóa). Các API xem (`GET /student`, `GET /student/{publicId}`, `GET /student/export`, `GET /student/batch`, `GET /student/batch/all`) trả sinh viên **mọi ngành**; query không còn tham số `allMajors` / `majorIds` | Requirement mới (2026-10-31): 5 Trưởng ngành thuộc 5 bộ môn đều xem được danh sách sinh viên của mọi ngành, khóa, học kì, năm học; chỉ không được import / sửa / xóa sinh viên ngành khác |
| 16 | Body `PUT /student/{publicId}` gồm 8 trường của form thêm (có `major`, lỗi `3018` khi ngành mới ngoài phạm vi), không đụng `Account.status` | Body bỏ `major` (không cho đổi ngành), vẫn không đụng `Account.status` (Mục 6.4) | Khớp code `StudentUpdateRequest` hiện tại; Trưởng ngành không được chuyển sinh viên sang ngành khác |
| 17 | Sửa / xóa sinh viên ngoài phạm vi ngành → `404 3008` "Sinh viên không tồn tại" (coi như không tồn tại để không lộ dữ liệu ngành khác) | Tách mã riêng `STUDENT_NOT_IN_MAJOR_SCOPE` → `403 3032` "Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"; `3008` chỉ còn cho `publicId` sai / không có (Mục 6.4, 6.5) | Từ #15 Trưởng ngành đã thấy sinh viên mọi ngành, che đi không còn tác dụng mà chỉ làm message sai |
| 18 | Body `PUT /student/{publicId}` có `accountStatus` để khóa / mở khóa đăng nhập; mở khóa sinh viên không có trong học kì hiện tại → `3031` | **Bỏ** `accountStatus` khỏi `StudentUpdateRequest` và **xóa** mã lỗi `3031` (`STUDENT_NOT_IN_CURRENT_SEMESTER_CANNOT_ACTIVATE`). `PUT` chỉ sửa 7 trường thông tin; khóa / mở khóa chỉ đi theo luồng xóa khỏi kì (Mục 6.5) và import / nhập tay lại (Mục 4.2 TH4) | Theo yêu cầu nghiệp vụ (2026-10-31): Trưởng ngành không tự khóa / mở khóa tài khoản qua form Sửa |

---

## 1. TỔNG QUAN NGHIỆP VỤ

Đầu mỗi học kì, **Trưởng bộ môn** thực hiện thêm danh sách sinh viên đủ điều kiện làm đồ án vào hệ thống thông qua 2 phương thức:
1. **Cách 1: Import từ file Excel (`.xlsx`)** – Hỗ trợ xử lý hàng loạt, dòng nào hợp lệ vẫn lưu vào Database bình thường, dòng nào lỗi hoặc cảnh báo sẽ trả về trạng thái kèm thông báo tại đúng dòng đó để Frontend tô màu (**Đỏ** hoặc **Vàng**).
2. **Cách 2: Nhập thủ công từng sinh viên trên Form** – Áp dụng cùng bộ quy tắc kiểm tra định dạng và đối chiếu Database như 1 dòng trong file Excel.

---

## 2. CẤU TRÚC ENTITY (DATABASE SCHEMA)

### 2.1. Entity `Account`
Lưu trữ thông tin định danh và trạng thái đăng nhập của người dùng.
* `Account.status = true`: Sinh viên được phép đăng nhập vào hệ thống.
* `Account.status = false`: Tài khoản bị thu hồi quyền đăng nhập sau khi kết thúc học kì.

```java
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, unique = true)
    String email;

    @Column(name = "first_name", nullable = false)
    String firstName; // Họ và tên đệm

    @Column(name = "last_name", nullable = false)
    String lastName; // Tên

    @Column(name = "phone", nullable = false)
    String phone; // Số điện thoại (bắt buộc khác null; DB chưa đặt unique, luật không trùng kiểm tra ở code – Mục 0 #12)

    @Column(name = "status", nullable = false)
    Boolean status;

    @Builder.Default
    @ManyToMany
    @JoinTable(
        name = "user_role",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_name")
    )
    Set<Role> roles = new HashSet<>();
}
```

### 2.2. Entity `Student`
Lưu trữ hồ sơ học vụ của sinh viên.
* Không có cờ trạng thái riêng: sinh viên tham gia đồ án kì nào do `thesis_topic` (gắn học kì) quyết định; khóa/mở đăng nhập dùng `Account.status`.

```java
public class Student {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @Column(name = "student_code", nullable = false, unique = true)
    String studentCode; // Mã sinh viên (Khóa tự nhiên bất biến)

    @Column(name = "batch", nullable = false)
    String batch; // Khóa học (VD: K62, K63)

    @Column(name = "class_name", nullable = false)
    String className; // Tên lớp quản lý

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id", nullable = false)
    Major major; // Ngành học (Thuộc Bộ môn của Trưởng bộ môn)

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    Account account;
}
```

### 2.3. Entity `Major`
Danh mục ngành. Cột `Ngành` trong Excel được tra theo `name` (hoặc `code` nếu có).

```java
public class Major {
    // ... id, name, các trường hiện có

    // Mã ngành, dùng làm key khi import sinh viên
    // Để nullable vì bảng major đã có dữ liệu cũ chưa có mã
    @Column(name = "code", unique = true)
    String code;
}
```

> **Lưu ý DB (do `ddl-auto=update`):**
> * Đổi `className` → `class_name`: Hibernate chỉ **thêm** cột `class_name`, **không xóa** cột `className` cũ (đang `NOT NULL`) → phải migrate dữ liệu và xóa cột cũ thủ công, nếu không lệnh insert sẽ lỗi.
> * Tên ngành trong bảng `major` phải khớp chính xác (có dấu) với danh sách dropdown trong file mẫu. Nên bổ sung `unique` cho `Major.name` để tránh 2 ngành trùng tên bị map nhầm.

---

## 3. CẤU TRÚC CỘT TRONG FILE EXCEL & TIỀN XỬ LÝ (PRE-PROCESSING)

### 3.1. Danh sách các cột trong Template Excel
File mẫu: `tlu_gpms_system/src/main/resources/templates/student_import_template.xlsx`.

Hệ thống chỉ đọc **sheet đầu tiên**. **Dòng 1** là tiêu đề, dữ liệu bắt đầu từ **dòng 2**. File bao gồm 8 cột dữ liệu bắt buộc theo thứ tự (cột A → H):

| Cột | Tiêu đề | Field | Ghi chú |
| :--- | :--- | :--- | :--- |
| A | **Mã sinh viên** | `studentCode` | |
| B | **Họ** | `firstName` | Họ và tên đệm |
| C | **Tên** | `lastName` | Tên gọi |
| D | **Email** | `email` | |
| E | **Số điện thoại** | `phone` | |
| F | **Khóa** | `batch` | Chấp nhận cả tiêu đề "Khoá" |
| G | **Lớp** | `className` | |
| H | **Ngành** | `major` | Chọn từ Dropdown **tên ngành**; BE tra theo tên hoặc mã ngành |

Tiêu đề được so khớp sau khi chuẩn hóa (Mục 3.3) và **không phân biệt hoa/thường**.

**Cấu trúc file mẫu:**
* Sheet `Sinh viên` (sheet đầu): dòng tiêu đề cố định (Freeze), cả 8 cột định dạng **Text** (`@`) để giữ số `0` đầu.
  * Data Validation (dòng 2 → 5000): cột Ngành là dropdown; Mã SV và SĐT bắt buộc độ dài = 10. Mỗi cột có gợi ý (Input Message).
* Sheet `Hướng dẫn`: quy tắc từng cột và lưu ý khi nhập.
* Sheet `DanhMuc` (ẩn): danh sách ngành cho dropdown (named range `DanhSachNganh`):
  1. Kỹ thuật phần mềm
  2. Hệ thống thông tin
  3. Công nghệ thông tin
  4. An ninh mạng
  5. Trí tuệ nhân tạo và Khoa học dữ liệu

> Dropdown trên Excel chỉ hỗ trợ người nhập; ô vẫn lưu text và có thể bị Paste đè. Vì vậy BE **luôn** kiểm tra lại ngành với DB.

### 3.2. Kiểm tra mức toàn File (File-level Validation)
Trước khi đọc từng dòng, nếu vi phạm một trong các lỗi sau thì **từ chối toàn bộ file ngay lập tức** (`AppException`, HTTP `400`, code `4000`):

| Điều kiện | ErrorCode | Message |
| :--- | :--- | :--- |
| File null hoặc rỗng, hoặc request không có part `file` | `FILE_EMPTY` | File import không được để trống |
| File vượt `spring.servlet.multipart.max-file-size` (50MB) | `FILE_TOO_LARGE` | File import vượt quá dung lượng cho phép (50MB) |
| Không có đuôi `.xlsx` hoặc nội dung không phải OOXML thực tế (kiểm tra Magic bytes bằng `FileMagic`), hoặc POI không mở được | `FILE_INVALID_FORMAT` | File import phải có định dạng .xlsx |
| Không có sheet / dòng tiêu đề không khớp 8 cột chuẩn | `FILE_HEADER_INVALID` | Dòng tiêu đề không đúng với file mẫu |
| Có vùng gộp ô (**Merged Cells**) bắt đầu trong cột A–H | `FILE_MERGED_CELLS` | File import không được chứa ô bị gộp |
| Không còn dòng dữ liệu nào sau khi bỏ dòng trống | `FILE_NO_DATA` | File import không có dòng dữ liệu nào |

**Không giới hạn** số dòng trong 1 lần import.

### 3.3. Quy tắc Tiền xử lý dữ liệu từng ô (Cell Normalization)
* **Bỏ qua dòng trống hoàn toàn (Ghost Rows):** Nếu cả 8 cột trên cùng một dòng đều rỗng sau khi chuẩn hóa, hệ thống tự động bỏ qua dòng đó, không đưa vào danh sách kiểm tra lỗi và không tính vào `totalRows`.
* **Đọc giá trị dạng Text:** Dùng `DataFormatter` để đọc mọi ô thành chuỗi. Nhờ vậy `phone` / `studentCode` không mất số `0` ở đầu và không bị đổi sang dạng số khoa học (Scientific Notation).
* **Chuẩn hóa chuỗi** (`TextNormalizer.normalize` trong `common/utils/text`), theo thứ tự:
  1. Xóa ký tự ẩn `[​-‍⁠﻿]` (zero-width space/joiner, word joiner, BOM).
  2. Đổi NBSP (` `) thành khoảng trắng thường.
  3. Gộp mọi khoảng trắng liên tiếp (gồm tab, xuống dòng) thành 1 khoảng trắng (`replaceAll("\\s+", " ")`) rồi `trim()`.
  4. Chuẩn hóa tiếng Việt về **Unicode dựng sẵn (NFC)** (`Normalizer.normalize(str, Normalizer.Form.NFC)`).
* **Chuẩn hóa riêng theo cột:**
  * `email` → chữ thường (`toLowerCase()`).
  * `batch` → chữ hoa (VD: `k64` → `K64`).
* **Ô công thức (`CellType.FORMULA`):** Đọc **kết quả đã tính** (cached result) của công thức. Nếu công thức bị lỗi (`#N/A`, `#REF!`, `#VALUE!`, `#NAME?`, `#DIV/0!`...), giá trị ô là chuỗi lỗi đó, nên sẽ bị bắt ở bước kiểm tra định dạng (VD: Email → `EMAIL_INVALID`).

---

## 4. LUỒNG KIỂM TRA DỮ LIỆU TỪNG DÒNG (ROW-LEVEL VALIDATION PIPELINE)

Quá trình kiểm tra mỗi dòng được chia làm **2 bước tuần tự**:
* **Bước 1:** Kiểm tra Cú pháp, Định dạng và Trùng lặp nội bộ trong file Excel.
* **Bước 2:** Đối chiếu với Database (Chỉ thực hiện khi dòng đó **không có bất kỳ lỗi nào** ở Bước 1).

### 4.1. Bước 1: Kiểm tra Cú pháp, Định dạng & Trùng trong File (Fail-fast trên từng cột)

> **QUY TẮC QUAN TRỌNG (FAIL-FAST PER COLUMN):**
> Trên **cùng một cột**, hệ thống phải kiểm tra theo thứ tự ưu tiên: **(1) Kiểm tra Trống $\rightarrow$ (2) Kiểm tra Định dạng/Danh mục $\rightarrow$ (2b) Phạm vi ngành (chỉ cột `major`) $\rightarrow$ (3) Kiểm tra Trùng trong file Excel**.
> Nếu một cột đã vi phạm ở bước trước (ví dụ: bị trống), hệ thống **dừng ngay việc kiểm tra các bước sau của cột đó** và chuyển sang kiểm tra cột tiếp theo. Tuyệt đối không để 1 ô bị trống sinh ra 2 lỗi (vừa lỗi trống vừa lỗi sai Regex).

| Cột dữ liệu | 1. Kiểm tra Trống | 2. Kiểm tra Định dạng & Danh mục | 3. Kiểm tra Trùng trong file Excel |
| :--- | :--- | :--- | :--- |
| **`studentCode`** | Không được để trống | Gồm **đúng 10 chữ số** (VD: `2251172489`). Regex: `^\d{10}$` | Không được trùng với dòng khác trong cùng file Excel |
| **`firstName`** | Không được để trống | Chỉ chứa chữ cái tiếng Việt, các từ cách nhau 1 khoảng trắng. Regex: `^\p{IsLatin}+( \p{IsLatin}+)*$` | *Không kiểm tra trùng* |
| **`lastName`** | Không được để trống | Một từ, chỉ chứa chữ cái tiếng Việt. Regex: `^\p{IsLatin}+$` | *Không kiểm tra trùng* |
| **`email`** | Không được để trống | Đúng định dạng email, regex (sau khi lowercase): `^[a-z0-9._%+-]+@[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}$`. Đúng định dạng rồi mới xét đuôi: **bắt buộc kết thúc bằng `@gmail.com`** (chỉ áp dụng cho sinh viên, giáo viên không áp dụng). VD `duc@gmail.com` hợp lệ; `duc@e.tlu.edu.vn`, `duc@sub.gmail.com`, `duc@gmail.com.vn` sai đuôi; `duc@gmail` sai định dạng | Không được trùng với dòng khác trong cùng file Excel (không phân biệt hoa/thường) |
| **`phone`** | Không được để trống | SĐT Việt Nam: 10 chữ số, bắt đầu bằng `0`. Regex: `^0\d{9}$` | Không được trùng với dòng khác trong cùng file Excel |
| **`batch`** | Không được để trống | Chữ `K` + 2 chữ số (VD: `K64`, `K65`). Regex (sau khi uppercase): `^K\d{2}$` | *Không kiểm tra trùng* |
| **`className`** | Không được để trống | Chữ và số, các cụm cách nhau 1 khoảng trắng, không ký tự đặc biệt (VD: `64KTPM1`). Regex: `^[\p{L}\p{N}]+( [\p{L}\p{N}]+)*$` | *Không kiểm tra trùng* |
| **`major`** | Không được để trống | Tên ngành hoặc mã ngành phải tồn tại trong DB (so khớp không phân biệt hoa/thường). Tồn tại rồi mới xét **phạm vi**: ngành phải nằm trong phạm vi ngành của người import (`markOutOfScope`, xem Mục 0 #2) | *Không kiểm tra trùng* |

* Không giới hạn độ dài nghiệp vụ cho tên, lớp. BE chỉ chặn chuỗi dài quá **255 ký tự** (giới hạn `VARCHAR(255)` của DB) và coi đó là lỗi định dạng của cột, để tránh 1 dòng lỗi SQL làm hỏng cả lô.

#### Bảng ErrorCode của Bước 1 (HTTP `400`, code `4000`)

| Cột | Lỗi Trống | Lỗi Định dạng / Danh mục | Lỗi Trùng trong file |
| :--- | :--- | :--- | :--- |
| `studentCode` | `STUDENT_CODE_EMPTY` – Mã sinh viên không được để trống | `STUDENT_CODE_INVALID` – Mã sinh viên phải gồm đúng 10 chữ số | `STUDENT_CODE_DUPLICATED_IN_FILE` – Mã sinh viên bị trùng với dòng khác trong file |
| `firstName` | `FIRST_NAME_EMPTY` – Họ không được để trống | `FIRST_NAME_INVALID` – Họ chỉ được chứa chữ cái và khoảng trắng | |
| `lastName` | `LAST_NAME_EMPTY` – Tên không được để trống | `LAST_NAME_INVALID` – Tên chỉ được chứa chữ cái | |
| `email` | `EMAIL_EMPTY` – Email không được để trống | `EMAIL_INVALID` – Email không đúng định dạng<br>`STUDENT_EMAIL_DOMAIN_INVALID` – Email sinh viên phải có đuôi @gmail.com | `EMAIL_DUPLICATED_IN_FILE` – Email bị trùng với dòng khác trong file |
| `phone` | `PHONE_EMPTY` – Số điện thoại không được để trống | `PHONE_INVALID` – Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0 | `PHONE_DUPLICATED_IN_FILE` – Số điện thoại bị trùng với dòng khác trong file |
| `batch` | `BATCH_EMPTY` – Khóa học không được để trống | `BATCH_INVALID` – Khóa học không đúng định dạng (VD: K64) | |
| `className` | `CLASS_NAME_EMPTY` – Tên lớp không được để trống | `CLASS_NAME_INVALID` – Tên lớp không được chứa ký tự đặc biệt | |
| `major` | `MAJOR_EMPTY` – Ngành học không được để trống | `MAJOR_INVALID` – Ngành học không tồn tại trong hệ thống<br>`MAJOR_NOT_IN_SCOPE` (`3018`) – Bạn không có quyền thao tác trên ngành này | |
| *(≥ 2 lỗi)* | `ROW_INFO_INVALID` – `<các trường sai> không hợp lệ, vui lòng kiểm tra lại` (VD: Tên và Số điện thoại không hợp lệ, vui lòng kiểm tra lại) *(dùng chung với giáo viên)* | | |

#### Lưu ý về Kiểm tra trùng trong nội bộ file Excel (Rule 2):
* Chỉ kiểm tra trùng trên 3 cột là **`studentCode`**, **`email`** và **`phone`**.
* Chỉ đếm trùng trên các ô **đã qua bước Trống và Định dạng** của cột đó. Ô đã có lỗi thì không tham gia đếm và không bị gắn thêm lỗi trùng.
* Nếu phát hiện $\ge 2$ dòng trong cùng file Excel có cùng `studentCode` (hoặc cùng `email`, cùng `phone`), **tất cả các dòng bị trùng đó đều bị gắn lỗi** trùng tương ứng (không tự ý lấy dòng đầu tiên).
* Một dòng trùng cả email lẫn SĐT có 2 lỗi → gom thành `ROW_INFO_INVALID` theo quy tắc bên dưới: "Email và Số điện thoại không hợp lệ, vui lòng kiểm tra lại".

#### Quy tắc Gom lỗi cuối Bước 1 (Error Aggregation Rule):
Sau khi kiểm tra xong cả 8 cột của một dòng, gọi tập lỗi thu được là `rowErrors` (`EnumMap<StudentColumn, ErrorCode>`, mỗi cột tối đa 1 lỗi):
* Nếu `rowErrors.size() == 1`:
  * Đánh dấu dòng là **`ERROR` (Báo Đỏ)**.
  * Message trả về: message của chính lỗi đó.
  * **Dừng xử lý dòng này** (Không chạy Bước 2).
* Nếu `rowErrors.size() >= 2`:
  * Đánh dấu dòng là **`ERROR` (Báo Đỏ)**.
  * Message trả về (`ROW_INFO_INVALID`): liệt kê **tất cả** các trường bị lỗi theo thứ tự cột của file mẫu (Mã sinh viên, Họ, Tên, Email, Số điện thoại, Khóa, Lớp, Ngành), ngăn cách bằng dấu phẩy, trường cuối nối bằng "và".
  * VD: sai Tên và SĐT → `"Tên và Số điện thoại không hợp lệ, vui lòng kiểm tra lại"`; sai Tên, SĐT, Khóa → `"Tên, Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại"`.
  * **Dừng xử lý dòng này** (Không chạy Bước 2).
* Nếu `rowErrors.isEmpty()` (0 lỗi):
  * Chuyển dòng này sang **Bước 2**.

---

### 4.2. Bước 2: Đối chiếu với Database (Database Reconciliation)

Với mỗi dòng đã vượt qua Bước 1, hệ thống thực hiện tra cứu từ Database:
* `studentByCode`: Tìm `Student` theo `studentCode`.
* `accountByEmail`: Tìm `Account` theo `email`.
* `accountsByPhone`: Các `Account` đang giữ `phone` của dòng (dùng cho luật SĐT không trùng, xem cuối mục này).

Đầu tiên hệ thống xác định dòng có phải **chính sinh viên cũ quay lại** hay không: `studentByCode != null`, `accountByEmail != null`, `studentByCode.getAccount().getId().equals(accountByEmail.getId())` **VÀ** khớp đủ **4 trường thông tin cứng (bất biến)**:
1. `Account.firstName` (chuẩn hóa giá trị trong DB rồi so khớp chính xác, **phân biệt hoa/thường**)
2. `Account.lastName` (chuẩn hóa giá trị trong DB rồi so khớp chính xác, **phân biệt hoa/thường**)
3. `Student.batch` (so sánh khớp chuỗi không phân biệt hoa/thường)
4. `Student.major.id` (so sánh khớp ID ngành học)

* Đúng là sinh viên cũ → đi tiếp **TH4**.
* Không phải → đi **TH2** (có trường trùng) hoặc **TH1** (không trùng gì).

#### Trường hợp 2: Trùng định danh với tài khoản đã có
Gom các trường định danh của dòng đang trùng với tài khoản đã có trong DB, **theo thứ tự cố định**:
1. `Mã sinh viên`: `studentByCode != null`.
2. `Email`: `accountByEmail != null` (email của một SV khác, giáo viên, admin...).
3. `Số điện thoại`: SĐT đã thuộc **bất kỳ** tài khoản nào (xem *Luật SĐT không trùng*), kể cả chính tài khoản trùng mã SV / email.

Có ít nhất 1 trường trùng:
* **Kết quả:** Lỗi – Trạng thái **`ERROR` (Báo Đỏ)**. Không lưu vào Database.
* **ErrorCode:** `ACCOUNT_DUPLICATED`, code `3014`, HTTP `409`.
* **Message:** `"<các trường trùng, cách nhau bởi dấu phẩy> trùng với tài khoản đã tồn tại trong hệ thống"`. Ví dụ:

| Trường bị trùng | Message |
|---|---|
| Mã SV | Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống |
| Email | Email trùng với tài khoản đã tồn tại trong hệ thống |
| SĐT | Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| Mã SV + Email | Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống |
| Mã SV + SĐT | Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| Email + SĐT | Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| Mã SV + Email + SĐT | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |

* Đúng mã SV + email của cùng 1 hồ sơ nhưng lệch họ / tên / khóa / ngành cũng rơi vào đây, message `"Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống"` (thêm `Số điện thoại` nếu SĐT cũng đã có người giữ).

#### Trường hợp 1: Sinh viên hoàn toàn mới (không trường nào trùng)
* **Kết quả:** Hợp lệ – Trạng thái **`SUCCESS`**.
* **Hành động:**
  1. Tạo mới đối tượng `Account` với `email`, `firstName`, `lastName`, `phone`, `status = true`, gán Role `STUDENT` (Role được load 1 lần, nếu không có thì ném `ROLE_NOT_EXIST`).
  2. Tạo mới đối tượng `Student` với `studentCode`, `batch`, `className`, `major`, liên kết với `Account` vừa tạo.

#### Trường hợp 3: (đã gộp vào TH2)
Trước đây TH3 báo `"Thông tin không khớp với hồ sơ gốc trong hệ thống"` (`STUDENT_PROFILE_MISMATCH` 3005). Nay báo theo TH2.

#### Trường hợp 4: Khớp 100% hồ sơ gốc (sinh viên đã có trong hệ thống)
Khi cả 6 trường cứng (`studentCode`, `email`, `firstName`, `lastName`, `batch`, `major`) đều khớp 100% với Database, hệ thống **đối chiếu đề tài theo học kì trước** (Mục 4.3). Bị chặn hoặc cảnh báo ở bước này thì dừng, không cập nhật hồ sơ. Qua được thì so sánh lớp (không phân biệt hoa/thường) và SĐT với DB. **Import Excel và nhập thủ công xử lý giống nhau:**
* Đã có đề tài đang làm trong kì và không khác gì → **`WARNING` (Báo Vàng)**, `"Sinh viên đã có trong học kỳ, thông tin không thay đổi"` (`STUDENT_NO_CHANGE`, code `1101`), không lưu.
* Có khác → kiểm tra *Luật SĐT không trùng*; qua thì **`SUCCESS`**, cập nhật `Account.phone`, `Student.className`, message liệt kê field đã đổi (Mục 6).
* Thêm vào kì / khôi phục đề tài (Mục 4.3) cũng là **`SUCCESS`**, kể cả khi lớp và SĐT không đổi.
* **Mở khóa tài khoản:** khi sinh viên được **thêm vào kì** hoặc **khôi phục đề tài** (CREATE / RESTORE ở Mục 4.3) mà `Account.status = false` (thường do bị gỡ khỏi kì ở Mục 6.5), hệ thống đặt lại `status = true` để sinh viên đăng nhập được. Lưu cùng lúc với lớp / SĐT nếu có đổi.
* Đề tài trong kì đang làm (KEEP) thì **không** đụng tới `Account.status`: tài khoản đang bị khóa vẫn khóa, nhập y hệt vẫn báo vàng `1101`.

#### Trường hợp 5: (đã gộp vào TH4)
Trước đây TH5 "kích hoạt lại" sinh viên có `Account.status` hoặc `Student.status` tắt. `Student.status` đã bị xóa (Mục 0 #13), nên nay xử lý theo TH4.

#### Luật SĐT không trùng (dùng chung với thêm giáo viên)
Mỗi số điện thoại chỉ được thuộc về **1 tài khoản duy nhất**, tính trên **mọi** tài khoản: sinh viên, giáo viên, admin, trưởng bộ môn, kể cả tài khoản đã bị tắt.
* Chỉ kiểm tra khi SĐT **sắp được ghi** vào DB: TH1/TH2, TH4 có thay đổi.
* Không phải sinh viên cũ quay lại (TH1/TH2): SĐT đã thuộc bất kỳ tài khoản nào → thêm `Số điện thoại` vào danh sách trường trùng của TH2.
* TH4 có thay đổi: SĐT thuộc một tài khoản **khác** với tài khoản của chính dòng đó → lỗi `"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống"`. Giữ nguyên SĐT cũ của mình thì không lỗi.
* TH4 y hệt (báo vàng `1101`) không kiểm tra, vì không ghi gì. Nhờ vậy dữ liệu cũ đã trùng SĐT từ trước khi có luật này không bị báo lỗi oan.
* Lỗi: **`ERROR` (Báo Đỏ)**, `ACCOUNT_DUPLICATED`, code `3014`, HTTP `409`. Không lưu.
* Danh sách tài khoản giữ SĐT được lấy **trước khi lưu** cả lô. Vì vậy trong cùng 1 file, nếu SV A đổi sang SĐT mới để "nhường" SĐT cũ cho SV B thì dòng B vẫn bị báo trùng SĐT. TBM import lại dòng B ở lần sau.

### 4.3. Học kì và `thesis_topic`

Import và nhập tay **không nhận học kì từ FE**: sinh viên luôn được thêm vào **năm học + học kì hiện tại**, do BE tự xác định qua `SemesterService.findCurrentSemesterEntity()` (học kì chứa ngày hôm nay, không có thì lấy học kì đầu tiên có `status = ONGOING`). Kiểm tra trước khi đọc từng dòng:

| Lỗi | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- |
| Chưa có học kì hiện tại | `409` | `3030` | Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên |
| Học kì `ONGOING` trong DB nhưng thực tế đã qua `endDate` (chốt an toàn) | `409` | `3023` | Học kỳ đã kết thúc, không thể thêm sinh viên |
| Người import không phụ trách ngành nào (phạm vi rỗng), kiểm tra **trước** học kì | `403` | `3018` | Bạn không có quyền thao tác trên ngành này |

Mỗi sinh viên có tối đa 1 `thesis_topic` trong 1 kì. Đề tài của sinh viên được lấy 1 lần cho cả lô (`ThesisTopicService.getTopicsByStudentIds`, chống N+1). Đề tài được coi là **đã dừng** khi `status` là `DISQUALIFIED` hoặc `CANCELLED`.

| Tình huống (TH4: sinh viên đã có) | Kết quả | `code` | Message |
| :--- | :--- | :--- | :--- |
| TH1: sinh viên mới | Tạo `Account`, `Student` và `thesis_topic` của kì (Giai đoạn 1, `IN_PROGRESS`) | `1000` | Thêm sinh viên thành công |
| Chưa có đề tài ở kì nào, hoặc mọi đề tài kì trước đều đã dừng | Tạo `thesis_topic` **mới** ở kì này (Giai đoạn 1). Đề tài cũ giữ nguyên làm lịch sử | `1000` | Đã thêm sinh viên vào học kỳ |
| Đề tài **trong kì này** đã dừng | **Khôi phục**: `status = IN_PROGRESS`, `disqualificationReason = null`; giữ nguyên giai đoạn, GVHD, đề tài | `1000` | Đã khôi phục đồ án của sinh viên trong học kỳ |
| Đề tài trong kì này đang làm (`IN_PROGRESS` / `OFFICIAL`) | Giữ nguyên đề tài; chỉ cập nhật lớp/SĐT nếu đổi, y hệt thì báo vàng | `1000` / `1101` | Đã cập nhật: ... / Sinh viên đã có trong học kỳ, thông tin không thay đổi |
| Đề tài trong kì này đã `COMPLETED` | **Báo Vàng**, không lưu gì | `1102` | Sinh viên đã hoàn thành đồ án trong học kỳ này |
| Đã `COMPLETED` ở kì khác | **Báo Đỏ**, không lưu | `3024` | Sinh viên đã hoàn thành đồ án ở học kỳ trước, không thể thêm vào học kỳ mới |
| Đang làm (`IN_PROGRESS` / `OFFICIAL`) ở kì khác | **Báo Đỏ**, không lưu | `3025` | Sinh viên đang làm đồ án ở học kỳ khác |

* Thêm vào kì / khôi phục kèm đổi lớp, SĐT thì message ghép bằng `". "`, ví dụ `"Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp"`.
* Thêm vào kì / khôi phục cũng **mở khóa** tài khoản đang bị khóa (`Account.status = true`, xem TH4).
* Ghi `thesis_topic` đi qua `ThesisTopicService.saveAll` (feature `outline`), không inject chéo Repository.

---

## 5. CƠ CHẾ LƯU DỮ LIỆU & TỐI ƯU HIỆU NĂNG (BATCH PROCESSING)

### 5.1. Yêu cầu chống N+1 Query (Bắt buộc)
Tuyệt đối **KHÔNG** gọi lệnh truy vấn Database (`findByStudentCode`, `findByEmail`, `findByMajor`) bên trong vòng lặp `for` của từng dòng Excel. Phải thực hiện gom truy vấn theo Batch trước khi lặp:

0. **Trước Query 1:** `MajorScopeResolver.current()` lấy phạm vi ngành của người import (1 query `findIdsByHeadId`, bỏ qua nếu có `ACCESS_ALL_MAJORS`), rồi `findCurrentSemesterEntity()` lấy học kì hiện tại (Mục 4.3). Cả 2 chạy 1 lần cho cả lô.
1. **Query 1 (Load Majors):** `majorService.getAllMajorEntities()` lấy **tất cả** `Major` (phạm vi được lọc riêng ở `markOutOfScope`, xem Mục 0 #2), đưa vào `Map<String, Major> majorMap`. Mỗi ngành có **2 key**: tên ngành viết thường, và mã ngành viết thường (nếu `code` khác rỗng). Vì vậy cột Ngành nhận được cả tên lẫn mã.
2. **Query 2 (Load Existing Students with Account & Major):**
   Thu thập tất cả `studentCode` hợp lệ ở Bước 1 vào `Set<String> studentCodes`. Thực hiện 1 câu truy vấn JPQL duy nhất có `JOIN FETCH`:
   ```sql
   SELECT s FROM Student s
   JOIN FETCH s.account
   JOIN FETCH s.major
   WHERE s.studentCode IN :studentCodes
   ```
   Đưa kết quả vào `Map<String, Student> studentByCodeMap` để tra cứu với độ phức tạp $O(1)$.
3. **Query 3 (Load Existing Accounts by Email):**
   Thu thập tất cả `email` hợp lệ ở Bước 1 vào `Set<String> emails`. Thực hiện truy vấn:
   ```sql
   SELECT a FROM Account a WHERE a.email IN :emails
   ```
   Không dùng `LOWER(a.email)`, vì 2 lý do: email đã được lưu dạng chữ thường, và collation `*_ci` của MySQL vốn không phân biệt hoa/thường. Bọc `LOWER()` sẽ làm mất index của cột `email`. Khi đưa vào map, key được chuẩn hóa lại bằng `normalizeEmail()` cho chắc.
   Đưa kết quả vào `Map<String, Account> accountByEmailMap` để tra cứu với độ phức tạp $O(1)$.
4. **Query 4 (Load Accounts by Phone):**
   Thu thập tất cả `phone` hợp lệ ở Bước 1 vào `Set<String> phones`. Thực hiện truy vấn:
   ```sql
   SELECT a FROM Account a WHERE a.phone IN :phones
   ```
   Gom kết quả vào `Map<String, List<Account>> accountsByPhone` (key là SĐT đã chuẩn hóa). Dùng `List` vì dữ liệu cũ có thể đã trùng SĐT giữa nhiều tài khoản.
5. **Query 5 (Load Role):** `roleRepository.findById("STUDENT")`, chạy 1 lần duy nhất.

> Query 2–5 **chỉ chạy khi có ít nhất 1 dòng qua được Bước 1**. Nếu mọi dòng đều lỗi định dạng / ngoài phạm vi, hệ thống chỉ tốn các query ở bước 0 và Query 1.
>
> Repository: `StudentRepository.findAllByStudentCodeIn(Collection<String>)`, `AccountRepository.findAllByEmailIn(Collection<String>)` và `AccountRepository.findAllByPhoneIn(Collection<String>)`.

### 5.2. Quản lý Transaction cho Partial Import (Rule 4)
* Quá trình phân loại các dòng thành `accountsToSave`, `studentsToSave` và `rowResults` diễn ra hoàn toàn trên bộ nhớ (In-memory) mà không ném Exception làm đứt luồng.
* Sau khi kết thúc kiểm tra toàn bộ các dòng trong file:
  * Nếu danh sách hợp lệ (`accountsToSave`, `studentsToSave`) khác rỗng, thực hiện `accountRepository.saveAll(accountsToSave)` rồi `studentRepository.saveAll(studentsToSave)` trong cùng một Transaction (`@Transactional` trên method service).
  * TH4 có thay đổi sửa trực tiếp entity đã load, rồi cũng đưa vào 2 danh sách trên để lưu.
  * Trả về đối tượng Response chứa thống kê tổng quan và danh sách kết quả chi tiết của từng dòng cho Frontend.
* **Hạn chế đã biết:** nếu 2 lần import chạy đồng thời cùng chèn một `studentCode`/`email`, vi phạm unique constraint sẽ rollback **toàn bộ lô** và trả `500`. Với `phone` (chưa có unique ở DB), 2 lần import đồng thời cùng một SĐT có thể **cùng lưu thành công**, tạo ra SĐT trùng.

---

## 6. ĐẶC TẢ CHO CÁCH 2: NHẬP THỦ CÔNG TỪNG SINH VIÊN (MANUAL ENTRY)

Khi Trưởng bộ môn thêm 1 sinh viên qua Form nhập tay, request (`StudentCreationRequest`) được chuyển thành 1 dòng (`StudentRowData.fromRequest`, `rowNumber = 0`). Dòng này đi qua **đúng cùng pipeline** với import Excel (`process()`).
* Request **không dùng** annotation `@Valid`/`@NotBlank`; mọi kiểm tra nằm trong pipeline để đảm bảo cùng thứ tự và cùng message.
* Field `major` nhận tên ngành hoặc mã ngành.
* Bước "Trùng trong file" không có tác dụng vì chỉ có 1 dòng.
* Request **không** có field học kì: sinh viên được thêm vào học kì hiện tại (BE tự xác định). Các kết quả theo học kì (thêm vào kì, khôi phục, `1102`, `3024`, `3025`) xem Mục 4.3.

Field được phép thay đổi theo kì: **Lớp** (`className`, so sánh không phân biệt hoa/thường) và **Số điện thoại** (`phone`). Message liệt kê field đã đổi theo thứ tự "Lớp, Số điện thoại".

Ví dụ: DB có SV mã `2251172489`, email `duc@gmail.com`, khóa `K64`, lớp `63KTPM1`, SĐT `0911111111`.

| Kết quả | Ví dụ TBM nhập | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- | :--- |
| **TH1** (Mới) – lưu DB | Mã/email chưa có trong DB | `200` | `1000` | Thêm sinh viên thành công |
| **TH4** có thay đổi – cập nhật | Lớp `64KTPM1` | `200` | `1000` | Đã cập nhật: Lớp |
| **TH4** đổi cả lớp và SĐT – cập nhật | Lớp `64KTPM1`, SĐT `0987654321` | `200` | `1000` | Đã cập nhật: Lớp, Số điện thoại |
| **TH4** y hệt, đã có trong kì – Báo Vàng, không lưu | Lớp `63KTPM1`, SĐT `0911111111` | `200` | `1101` | Sinh viên đã có trong học kỳ, thông tin không thay đổi |
| **TH4** y hệt, chưa có trong kì – thêm đề tài kì này | Lớp `63KTPM1`, SĐT `0911111111` | `200` | `1000` | Đã thêm sinh viên vào học kỳ |
| **TH4** đã hoàn thành đồ án trong kì – Báo Vàng | | `200` | `1102` | Sinh viên đã hoàn thành đồ án trong học kỳ này |
| Bước 1 có đúng 1 lỗi | | `400` | `4000` | Message của lỗi cụ thể (bảng ErrorCode Mục 4.1) |
| Bước 1 có $\ge 2$ lỗi | | `400` | `4000` | `<các trường sai> không hợp lệ, vui lòng kiểm tra lại` |
| **TH2** (email đã thuộc tài khoản khác) | Mã mới + email của một giáo viên/SV khác | `409` | `3014` | Email trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (mã SV đã có, email chưa có trong DB) | Mã `2251172489` + email `khac@gmail.com` | `409` | `3014` | Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (mã SV và email đã có) | Mã `2251172489` + email của một SV khác | `409` | `3014` | Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (đúng mã + email nhưng lệch họ tên/khóa/ngành) | Khóa `K65` | `409` | `3014` | Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (mã SV + SĐT trùng) | Mã `2251172489` + email mới + SĐT của một tài khoản khác | `409` | `3014` | Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (email + SĐT trùng) | Mã mới + email và SĐT của một tài khoản khác | `409` | `3014` | Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| **TH2** (mã SV + email + SĐT trùng) | Cả 3 đều đã có trong DB | `409` | `3014` | Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |
| **TH1 / TH4 có thay đổi** nhưng SĐT đã thuộc tài khoản khác | SĐT `0911111111` cho một SV mới, hoặc SV Đức đổi sang SĐT của một giáo viên | `409` | `3014` | Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống |

FE phân biệt Xanh / Vàng bằng `code` trong body (`1000` hoặc `1101` / `1102`), vì cả hai đều trả HTTP `200`. Service trả `StudentCreationResult` (`code`, `message`), controller gói vào `APIResponse<Void>`.

> Import Excel dùng **cùng** các kết quả và message trên cho từng dòng: dòng `SUCCESS` có `message` "Thêm sinh viên thành công" / "Đã cập nhật: ...", dòng TH4 y hệt là `WARNING` với message `1101`. Ví dụ trong cùng 1 file: SV Đức đã có trong kì, nhập y hệt DB → Vàng "Sinh viên đã có trong học kỳ, thông tin không thay đổi"; SV An đổi lớp `63KTPM2` → `64KTPM1` → Xanh "Đã cập nhật: Lớp" và lớp mới được lưu. Thêm giáo viên **không** áp dụng.

### 6.1. (Đã xóa) Cách 3: Kích hoạt từ danh sách sinh viên

API `PATCH /student/{publicId}/activate` và nút **Kích hoạt** đã bị xóa cùng `Student.status` (Mục 0 #13).

### 6.2. Danh sách sinh viên (`GET /student`) – theo học kì

Màn hình để Trưởng bộ môn xem sinh viên làm đồ án trong 1 kì và tìm nhanh 1 sinh viên. Query đi từ `thesis_topic` (JOIN chỉ đọc sang feature `outline`): mỗi dòng ứng với 1 đề tài của kì được chọn, sinh viên không có đề tài trong kì thì không hiện.

* **Không lọc theo phạm vi ngành** (Mục 0 #15): mọi Trưởng ngành đều thấy sinh viên của mọi ngành, muốn xem 1 ngành thì chọn `majorId`. Áp dụng giống cho popup chi tiết và `GET /student/export`. Phạm vi ngành chỉ dùng cho import / nhập tay / sửa / xóa.

**Tham số (đều không bắt buộc):**

| Tham số | Ý nghĩa | Ví dụ |
| :--- | :--- | :--- |
| `semesterId` | `publicId` học kì, FE lấy từ `GET /semester`. Bỏ trống → **học kì hiện tại**; chưa có học kì hiện tại → trang rỗng | `0192f3a1-...` |
| `status` | Cột "Trạng thái": tên `ThesisStage` (`STAGE_1_REGISTERING_ADVISOR`, `STAGE_1_ADVISOR_ASSIGNED`, `STAGE_2_TOPIC_CONFIRMED`, ...) → đề tài đang ở giai đoạn đó và **chưa** bị đình chỉ/hủy; `DISQUALIFIED` / `CANCELLED` → lọc theo `TopicStatus`. Không phân biệt hoa/thường | `STAGE_2_TOPIC_CONFIRMED`, `DISQUALIFIED` |
| `keyword` | Tìm gần đúng, không phân biệt hoa/thường, theo **mã SV**, **họ tên đầy đủ** (Họ + Tên) hoặc **email**. Được trim và gộp khoảng trắng | `2251172489`, `trung đức`, `@gmail.com` |
| `batch` | Khóa, so khớp chính xác, tự viết hoa (`k63` → `K63`) | `K63` |
| `majorId` | `publicId` của ngành, lấy từ dropdown `GET /major`. Khớp chính xác | `0192f3a1-...` |
| `page`, `size` | Phân trang, mặc định `page=0`, `size=15` | `page=1&size=15` |
| `sort` | Chỉ nhận các key ứng với cột trên bảng: `studentCode`, `name`, `majorName`, `className`, `batch`. Có thể gửi nhiều lần | `sort=className,asc&sort=name,asc` |

* `sort=name` sắp theo **Tên rồi đến Họ** (đúng thói quen tra danh sách tiếng Việt): "Nguyễn Văn An" đứng trước "Lê Trung Đức".
* Không gửi `sort`: sinh viên mới thêm vào kì lên trước (`t.id DESC`).
* Mọi kiểu sort đều được chốt thêm `t.id DESC` ở cuối để phân trang không bị nhảy dòng khi nhiều sinh viên cùng lớp/cùng khóa.

**Response mỗi dòng (`StudentResponse`):**

| Field | Cột trên bảng | Ghi chú |
| :--- | :--- | :--- |
| `publicId` | *(ẩn)* | `publicId` sinh viên, dùng mở popup |
| `studentCode`, `name` | Họ và tên | `name` = Họ + Tên |
| `className`, `batch` | Lớp / Khóa | |
| `majorName` | Bộ môn | Tên ngành |
| `topicName` | Đề tài | `null` khi chưa chốt tên đề tài |
| `lecturerName`, `coLecturerName` | GVHD | Học hàm học vị + Họ + Tên; `null` khi chưa phân công |
| `status`, `statusLabel` | Trạng thái | Đề tài `DISQUALIFIED` / `CANCELLED` → lấy `TopicStatus`; còn lại lấy `ThesisStage`. `status` là mã enum (dùng làm giá trị bộ lọc), `statusLabel` là mô tả tiếng Việt |
| `accountStatus` | | `Account.status`: `true` được đăng nhập, `false` bị khóa |

| Lỗi | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- |
| `status` không phải tên `ThesisStage` / `DISQUALIFIED` / `CANCELLED` | `400` | `3026` | Trạng thái lọc không hợp lệ |
| `sort` ngoài danh sách trên (ví dụ `sort=id`, `sort=password`) | `400` | `1008` | Trường sắp xếp không hợp lệ |
| `majorId` không phải UUID | `400` | `1006` | Yêu cầu không hợp lệ |

> Ví dụ: `GET /student?keyword=đức&sort=name,asc` trả mọi SV có "đức" trong mã/họ tên/email, sắp theo tên.

**Dropdown ngành – `GET /major`:** trả `List<MajorResponse>` (`publicId`, `code`, `name`), sắp theo tên ngành. Cùng quyền với `GET /student`.

**Popup chi tiết – `GET /student/{publicId}`:** FE gọi khi bấm vào 1 dòng, dùng `publicId` của dòng đó. Trả `StudentDetailResponse`: `publicId`, `studentCode`, `name`, `email`, `phone`, `majorName`, `className`, `batch`, `accountStatus`. Cùng quyền với `GET /student`.

| Lỗi | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- |
| `publicId` không phải UUID hoặc không có trong DB | `404` | `3008` | Sinh viên không tồn tại |

### 6.3. Dropdown "Tất cả khóa" – `GET /student/batch`

* Query `semesterId` (bỏ trống → kì hiện tại; chưa có kì hiện tại → `[]`), `majorId` (tùy chọn, khi FE đã chọn ngành).
* Trả `List<String>` các khóa **đang có sinh viên có `thesis_topic` trong kì**, không trùng, sắp tăng dần (VD `["K63", "K64"]`). Không lọc phạm vi ngành (giống `GET /student`): Trưởng ngành thấy khóa của sinh viên mọi ngành, chỉ thu hẹp khi gửi `majorId`.
* Quyền `VIEW_STUDENT` (giống `GET /student`). Query: `StudentRepository.findBatchesInSemester` (JOIN chỉ đọc từ `thesis_topic`).

**Tất cả khóa trong hệ thống – `GET /student/batch/all`**

* Không có tham số. Trả `List<String>` các `Student.batch` của **mọi sinh viên trong DB**, không trùng, bỏ `null`, sắp tăng dần (VD `["K62", "K63", "K64"]`).
* **Không** theo học kì, **không** lọc phạm vi ngành: ai có quyền `VIEW_STUDENT` cũng thấy đủ mọi khóa.
* Query: `StudentRepository.findAllBatches`; service `StudentService.getAllBatches`.

### 6.4. Sửa sinh viên – `PUT /student/{publicId}`

* Body `StudentUpdateRequest`: 7 trường của form thêm **trừ Ngành** (`studentCode`, `firstName`, `lastName`, `email`, `phone`, `batch`, `className`), **không** có `semesterId`.
  * **Không đổi ngành**: Trưởng ngành không được chuyển sinh viên sang ngành khác; BE luôn giữ ngành hiện tại (validate cột Ngành bằng ngành hiện tại). Vì vậy API này không có lỗi `3018`.
  * **Không đổi trạng thái tài khoản**: không có `accountStatus` (có gửi cũng bị bỏ qua), `Account.status` giữ nguyên. Khóa / mở khóa chỉ xảy ra khi xóa khỏi kì (Mục 6.5) hoặc import / nhập tay lại vào kì (Mục 4.2 TH4).
* Quyền `IMPORT_STUDENT` (cùng quyền thêm sinh viên).
* Thứ tự kiểm tra:
  1. Tìm sinh viên theo `publicId`; sai định dạng / không có → `3008`. Có nhưng thuộc ngành ngoài phạm vi ghi → `403 3032` (sinh viên ngành khác vẫn thấy trên danh sách nên báo rõ không có quyền, không che là "không tồn tại"; Mục 0 #17).
  2. Validate y hệt lúc thêm (`StudentRowValidator`: trống, định dạng, email `@gmail.com`). 1 lỗi → lỗi cụ thể, ≥ 2 lỗi → `ROW_INFO_INVALID` liệt kê các trường.
  3. Mã SV / email / SĐT mới không được thuộc sinh viên / tài khoản **khác** → `3014` (message liệt kê `Mã sinh viên`, `Email`, `Số điện thoại`).
  4. So sánh sau chuẩn hóa. Lớp so sánh phân biệt hoa thường để sửa được lỗi viết hoa.
  5. Không đổi gì → `1103` "Thông tin sinh viên không thay đổi" (HTTP `200`, FE báo vàng). Có đổi → lưu, `1000` "Đã cập nhật: Tên, Số điện thoại, Lớp" (liệt kê theo thứ tự cột).

| Lỗi | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- |
| `publicId` sai / không có | `404` | `3008` | Sinh viên không tồn tại |
| Sinh viên thuộc ngành ngoài phạm vi | `403` | `3032` | Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách |
| Sai định dạng 1 trường / nhiều trường | `400` | theo trường / `ROW_INFO_INVALID` | như `POST /student` |
| Trùng mã SV / email / SĐT với người khác | `409` | `3014` | như `POST /student` |

### 6.5. Xóa sinh viên import nhầm – `DELETE /student/{publicId}?semesterId=`

* Xóa **theo học kì**: luôn xóa `thesis_topic` của kì `semesterId`. Nếu sinh viên **không còn đề tài ở kì nào khác** → xóa luôn thông báo, hồ sơ `Student` và `Account` ("Xóa sinh viên thành công"). Còn lịch sử ở kì khác → giữ hồ sơ + tài khoản nhưng **khóa đăng nhập** (`Account.status = false`) ("Đã xóa sinh viên khỏi học kỳ"). Import / nhập tay lại vào kì sẽ mở khóa (Mục 4.2 TH4).
* Chỉ cho xóa khi đề tài trong kì còn nguyên như lúc vừa thêm: `STAGE_1_REGISTERING_ADVISOR`, `IN_PROGRESS`, chưa có GVHD / đồng hướng dẫn / tên đề tài / `advisorRegistration`, **và** sinh viên chưa có `AdvisorRegistration` nào trong kì (kể cả đơn bị từ chối).
* Quyền `IMPORT_STUDENT`.

| Lỗi | HTTP | `code` | Message |
| :--- | :--- | :--- | :--- |
| `publicId` sai / không có | `404` | `3008` | Sinh viên không tồn tại |
| Sinh viên thuộc ngành ngoài phạm vi | `403` | `3032` | Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách |
| Thiếu `semesterId` | `400` | `3022` | *(theo `SEMESTER_REQUIRED`)* |
| Học kì đã kết thúc | `409` | `3029` | Học kỳ đã kết thúc, không thể xóa sinh viên |
| Sinh viên không có đề tài trong kì | `404` | `3027` | Sinh viên không có trong học kỳ này |
| Đã đăng ký GVHD / có đề tài / đã sang giai đoạn sau | `409` | `3028` | Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa |

---

## 7. THIẾT KẾ CONTRACT API

### 7.1. Endpoint

Mọi endpoint dưới đây yêu cầu quyền `hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT')` (`@PreAuthorize` ở `UserServiceImpl` / `MajorServiceImpl`).

| Method | URL | Request | Response `data` |
| :--- | :--- | :--- | :--- |
| `GET` | `/student` | Query `semesterId`, `keyword`, `batch`, `majorId`, `status`, `page`, `size`, `sort` (Mục 6.2) | `Page<StudentResponse>` |
| `GET` | `/student/{publicId}` | Không có (popup chi tiết) | `StudentDetailResponse` |
| `GET` | `/major` | Không có | `List<MajorResponse>` |
| `POST` | `/student/import` | `multipart/form-data`, part `file` (.xlsx); luôn vào học kì hiện tại | `StudentImportResponse` |
| `POST` | `/student` | JSON `StudentCreationRequest` (1 sinh viên) | *(không có)* |
| `GET` | `/student/batch` | Query `semesterId`, `majorId` (Mục 6.3) | `List<String>` |
| `GET` | `/student/batch/all` | Không có (Mục 6.3) | `List<String>` |
| `PUT` | `/student/{publicId}` | JSON `StudentUpdateRequest` (Mục 6.4) | *(không có)*, `code` `1000` / `1103` |
| `DELETE` | `/student/{publicId}` | Query `semesterId` (Mục 6.5) | *(không có)* |

* `/student/import` luôn trả HTTP `200`, `code = 1000`, message `"Xử lý file import hoàn tất"`, kèm kết quả từng dòng. Chỉ lỗi mức toàn file (Mục 3.2) mới trả `400`.
* API cũ `POST /student` nhận `List<StudentCreationRequest>` (dùng để seed dữ liệu mẫu) **đã bị xóa**, cùng với `UserService.createStudents`.

```json
// POST /student
{
  "studentCode": "2251172489",
  "firstName": "Lê Trung",
  "lastName": "Đức",
  "email": "duc@gmail.com",
  "phone": "0987654321",
  "batch": "K64",
  "className": "64KTPM1",
  "major": "Kỹ thuật phần mềm"
}
```

### 7.2. DTO

```java
public enum RowImportStatus {
    SUCCESS, // Hợp lệ -> Đã lưu DB (Tạo mới hoặc Cập nhật lớp/SĐT)
    WARNING, // Báo Vàng -> Đã active sẵn trong kì, thông tin không đổi, bỏ qua không lưu lại
    ERROR    // Báo Đỏ -> Lỗi dữ liệu hoặc xung đột DB, không lưu
}

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StudentImportRowResult {
    private int rowNumber;            // Số dòng thật trên Excel (tiêu đề = 1, dữ liệu đầu tiên = 2)
    // Các field dữ liệu bên dưới là giá trị ĐÃ CHUẨN HÓA (Mục 3.3)
    private String studentCode;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String batch;
    private String className;
    private String majorName;
    private RowImportStatus status;   // SUCCESS | WARNING | ERROR
    private String message;           // SUCCESS: thêm mới / đã cập nhật field nào; WARNING, ERROR: lý do
}

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StudentImportResponse {
    private int totalRows;            // Tổng số dòng có dữ liệu đã xử lý (không tính dòng trống)
    private int successCount;         // Số dòng import/active thành công
    private int warningCount;         // Số dòng báo vàng
    private int errorCount;           // Số dòng báo đỏ
    private List<StudentImportRowResult> rowResults; // Chi tiết từng dòng để FE render bảng
}
```
---

## 8. CẤU TRÚC CODE ĐÃ TRIỂN KHAI

Package gốc: `com.example.tlu_gpms_system`

| File | Vai trò |
| :--- | :--- |
| `features/account/controller/UserController.java` | `GET /student`, `GET /student/{publicId}`, `POST /student/import`, `POST /student`, `GET /student/batch`, `GET /student/batch/all`, `PUT /student/{publicId}`, `DELETE /student/{publicId}` |
| `features/account/dto/request/StudentUpdateRequest.java`, `service/helper/student/StudentRowData.java` (`fromRequest(StudentUpdateRequest)`) | Body của `PUT /student/{publicId}` (Mục 6.4) |
| `features/account/repository/StudentRepository.java` (`findBatchesInSemester`, `findAllBatches`, `findWithAccountByPublicId`) | Dropdown khóa theo kì / tất cả khóa (Mục 6.3); nạp sinh viên kèm account + ngành để sửa / xóa |
| `features/outline/service/ThesisTopicService.java` (`hasAdvisorRegistration`, `delete`), `repository/ThesisTopicRepository.java` (`existsAdvisorRegistration`) | Điều kiện và thao tác xóa đề tài khi xóa sinh viên (Mục 6.5) |
| `features/notification/service/NotificationService.java` (`deleteAllOfAccount`), `repository/NotificationRepository.java` (`deleteAllByAccountId`) | Xóa thông báo trước khi xóa tài khoản (khóa ngoại) |
| `features/account/dto/response/StudentResponse.java`, `repository/StudentRepository.java` (`findAllStudents`) | `GET /student`: query đi từ `thesis_topic` của 1 học kì, cột Họ tên / Lớp-Khóa / Bộ môn / Đề tài / GVHD / Trạng thái, lọc `keyword` / `batch` / `majorId` / `status` (Mục 6.2) |
| `features/outline/service/ThesisTopicService.java` (+ `impl/`), `features/outline/repository/ThesisTopicRepository.java` | `getTopicsByStudentIds` (lấy đề tài của các sinh viên trong file 1 lần), `saveAll` (tạo mới / khôi phục đề tài). `UserServiceImpl` chỉ gọi qua Service này (Mục 4.3) |
| `features/semester/service/SemesterService.java` (+ `impl/`) | `getSemesterEntity` (học kì TBM chọn, không có → `SEMESTER_NOT_FOUND`), `findCurrentSemesterEntity` (học kì mặc định của danh sách) |
| `features/account/dto/response/StudentDetailResponse.java`, `repository/StudentRepository.java` (`findStudentDetail`) | `GET /student/{publicId}`: popup chi tiết, có thêm `email`, `phone`, `batch` |
| `features/account/service/impl/UserServiceImpl.java` (`toStudentPageable`) | Whitelist sort: đổi key FE (`name`, `className`...) sang đường dẫn JPQL, key lạ ném `INVALID_SORT_FIELD` |
| `features/account/controller/MajorController.java`, `service/MajorService.java` (+ `impl/MajorServiceImpl.java`), `dto/response/MajorResponse.java` | `GET /major` cho dropdown ngành |
| `features/account/service/UserService.java` (+ `impl/UserServiceImpl.java`) | `importStudents`, `createStudent` dùng chung pipeline `processStudentRows()`: Bước 1 → gom query → Bước 2 (`reconcileStudent`) → `saveAll` |
| `features/account/service/helper/student/StudentExcelReader.java` | Kiểm tra tiêu đề / ô gộp theo file mẫu sinh viên, đọc sheet đầu thành `List<StudentRowData>`, bỏ dòng trống |
| `features/account/service/helper/student/StudentRowValidator.java` | Bước 1: Trống → Định dạng/Danh mục cho từng cột |
| `common/utils/text/TextNormalizer.java` | Chuẩn hóa chuỗi (Mục 3.3), `toLowerKey` / `toUpperKey` |
| `common/utils/excel/ExcelUtils.java` | Dùng chung cho mọi chức năng import: mở file `.xlsx` (kiểm tra rỗng, đuôi, Magic bytes), phát hiện ô gộp, đọc dòng/ô dạng text (kể cả ô công thức) |
| `common/utils/collection/DuplicateUtils.java` | Tìm vị trí tất cả phần tử có key bị lặp (dùng cho trùng trong file) |
| `configuration/exception/GlobalException.java` | Bắt `MaxUploadSizeExceededException` → `FILE_TOO_LARGE`, `MissingServletRequestPartException` → `FILE_EMPTY`, `MethodArgumentTypeMismatchException` (tham số query sai kiểu), `HttpMessageNotReadableException` (body thiếu / JSON hỏng / field sai kiểu), `HttpMediaTypeNotSupportedException`, `MultipartException` → `INVALID_REQUEST` (400); `HttpRequestMethodNotSupportedException` → `OPERATION_NOT_ALLOWED` (405); `NoResourceFoundException` / `NoHandlerFoundException` → `RESOURCE_NOT_FOUND` (404) |
| `features/account/service/helper/student/StudentColumn.java` | Enum 8 cột + tiêu đề hợp lệ |
| `features/account/service/helper/student/StudentRowData.java` | Dữ liệu 1 dòng đã chuẩn hóa (từ Excel hoặc từ Form) |
| `features/account/service/helper/student/StudentExcelWriter.java` | Ghi danh sách sinh viên ra file Excel (`GET /student/export`) |
| `features/account/service/helper/student/StudentRowChecks.java` | Kiểm tra dòng không truy vấn DB: SĐT bị tài khoản khác giữ (`isPhoneTakenByOther`), trùng trong file (`markDuplicates`), ngành ngoài phạm vi (`markOutOfScope`), `buildMajorMap`, `toRowResult` |
| `features/account/service/helper/student/StudentRowOutcome.java` | Kết quả xử lý 1 dòng (`SUCCESS` / `WARNING` / `ERROR`) kèm message; `rowError` (gom lỗi Bước 1), `count` |
| `features/account/service/helper/student/StudentTopicRules.java` | Quy tắc đề tài khi thêm / xóa sinh viên khỏi học kỳ: `isUntouched`, `newTopic`, `isStopped`, `savedMessage`, enum `TopicAction` |
| `features/account/service/helper/student/StudentQueryHelper.java` | Tham số danh sách / chi tiết: bộ lọc `status` (`parseStatusFilter`), whitelist sort (`toWhitelistedPageable`), `parsePublicId`, `blankToNull` |
| `common/enums/RowImportStatus.java` | `SUCCESS` / `WARNING` / `ERROR` |
| `features/account/dto/response/StudentImportResponse.java`, `StudentImportRowResult.java` | Response Mục 7.2 |
| `features/account/dto/response/StudentCreationResult.java` | Kết quả nhập thủ công (`code`, `message`) để controller dựng `APIResponse<Void>` (Mục 6) |
| `configuration/exception/ErrorCode.java` | Các mã lỗi Mục 3.2, 4.1, 4.2 |
| `src/main/resources/templates/student_import_template.xlsx` | File Excel mẫu |
| `pom.xml` | Thêm `org.apache.poi:poi-ooxml:5.2.5` |

**Unit test:** `src/test/.../features/account/service/impl/StudentServiceImplTest.java` (83 test, chuẩn UTC, không dùng `@Nested`). Bao phủ:
* TH1–TH4, kèm message nhập thủ công: y hệt / đổi lớp / đổi lớp + SĐT; tài khoản đang khóa đăng nhập mà đề tài trong kì đang làm: nhập y hệt báo vàng `1101`, có thay đổi thì cập nhật và vẫn giữ khóa; được thêm vào kì (UTC235) / khôi phục đề tài (UTC236) thì mở khóa.
* Import Excel với sinh viên đã có giống nhập thủ công: dòng y hệt báo vàng `1101`, dòng đổi lớp báo "Đã cập nhật: Lớp" và lưu lớp mới; dòng thêm mới có message "Thêm sinh viên thành công".
* Gom 1 lỗi và gom ≥ 2 lỗi; fail-fast trên ô trống.
* Phạm vi ngành (UTC121, UTC122 + import): nhập tay ngành ngoài phạm vi → `3018`, phạm vi rỗng → `3018` chặn trước khi đọc danh mục ngành; import Excel dòng ngoài phạm vi báo đỏ, dòng còn lại vẫn lưu.
* Xem không giới hạn ngành (UTC130, UTC132, UTC215, UTC232): Trưởng ngành gọi danh sách / popup chi tiết / khóa theo kì / xuất Excel thì repository được gọi không kèm phạm vi ngành, xem được sinh viên ngành khác.
* Email không có đuôi `@gmail.com` (`@e.tlu.edu.vn`, `@tlu.edu.vn`, `@sub.gmail.com`, `@gmail.com.vn`) → `STUDENT_EMAIL_DOMAIN_INVALID`; email sai định dạng (`duc@gmail`) chỉ báo `EMAIL_INVALID`.
* Trùng trong file; dòng trống; ô số và ô lỗi công thức.
* Sai tiêu đề, ô gộp, file không có dữ liệu, file giả đuôi `.xlsx`.
* Danh sách sinh viên: chuẩn hóa `keyword`/`batch`, tham số rỗng thành `null`, sort mặc định `t.id DESC`, sort theo `name` (Tên rồi Họ), nhiều sort, từ chối key ngoài whitelist (kể cả `email`).
* Học kì và `thesis_topic` (UTC200–214): mặc định học kì hiện tại, chưa có học kì hiện tại → trang rỗng, lọc theo giai đoạn / `DISQUALIFIED`, `status` sai → `3026`; chưa có học kì hiện tại → `3030`, học kì hiện tại thực tế đã kết thúc → `3023`; tạo đề tài cho SV mới / SV cũ chưa có đề tài trong kì; khôi phục trong cùng kì; `1102`, `3024`, `3025`; bị đình chỉ ở kì khác → tạo đề tài mới; map cột Trạng thái của `StudentResponse`.
* Popup chi tiết (3 test): tìm thấy (có email, SĐT, khóa), không có trong DB, `publicId` sai định dạng.
* Khóa / Sửa / Xóa (UTC215–229): danh sách khóa có kì / chưa có kì hiện tại; sửa với `publicId` sai, sinh viên ngoài phạm vi (`3032`), trùng mã SV + email với người khác, không đổi gì → `1103`, đổi Tên/SĐT/Lớp (giữ khóa tài khoản); xóa sinh viên ngoài phạm vi (`3032`, UTC239), xóa thiếu kì, kì đã kết thúc, không có trong kì, đề tài đã sang giai đoạn 2, đã có đơn đăng ký GVHD, xóa hẳn (chỉ có 1 kì), chỉ gỡ khỏi kì (còn lịch sử).
* Tất cả khóa (UTC237–238): trả đủ khóa mà không gọi học kì / phạm vi ngành; chưa có sinh viên → rỗng.

---

## 9. VIỆC CÒN LẠI / CHƯA TRIỂN KHAI

* [x] Lọc ngành theo phạm vi của người import (`MajorScopeResolver`, Mục 0 #2): ngành ngoài phạm vi → `3018`.
* [ ] Chốt phạm vi quyền: hiện cho phép cả `ADMIN` lẫn `HEAD_OF_DEPARTMENT`.
* [ ] Endpoint tải file mẫu, trong đó dropdown ngành được sinh động từ DB thay vì danh sách cố định trong file.
* [ ] Trả lỗi chi tiết theo từng ô (field-level errors) trong `StudentImportRowResult`. Hiện mỗi dòng chỉ có 1 `message`.
* [x] Xác định sinh viên tham gia đồ án theo học kì qua `thesis_topic` (Mục 4.3, 6.2).
* [x] Dropdown khóa, sửa và xóa sinh viên (Mục 6.3–6.5).
* [ ] Khi các feature khác thêm bảng tham chiếu tới `student` / `account` (ngoài `thesis_topic`, `advisor_registration`, `notification`), cần bổ sung vào luồng xóa hẳn ở Mục 6.5 để tránh lỗi khóa ngoại.
* [ ] Thêm `unique` cho `Major.name` và seed `Major.code`.
* [ ] Migrate/xóa cột `className` cũ trong bảng `student` (Mục 2.3).
* [ ] Dọn dữ liệu SĐT đang trùng giữa các tài khoản rồi thêm `unique` cho `Account.phone` (Mục 0 #12).
* [x] `GET /student` thêm cột GVHD, Đề tài, Trạng thái (JOIN chỉ đọc sang `thesis_topic`). Bộ lọc riêng "chưa có GVHD / chưa có đề tài" chưa làm: dùng bộ lọc `status` theo giai đoạn.
* [x] `GET /teacher` ghép họ tên đúng thứ tự Họ + Tên (đã sửa cùng lúc thêm `GET /teacher/{publicId}`, xem `addLecturer_TBM.md` Mục 8.1).
* [x] `GET /teacher` có whitelist sort theo cùng cách với `GET /student` (dùng chung `toWhitelistedPageable`, xem `addLecturer_TBM.md` Mục 8.1).
