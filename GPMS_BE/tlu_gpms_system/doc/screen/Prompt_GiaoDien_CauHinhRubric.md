# HƯỚNG DẪN VIẾT PROMPT TẠO GIAO DIỆN CẤU HÌNH RUBRIC & TIÊU CHÍ CHẤM

> Tài liệu nguồn: [`CauHinhRubikDiem.md`](CauHinhRubikDiem.md) (mục II.6, VI.1–VI.3) và [`TeamplatePhieuCham.md`](TeamplatePhieuCham.md).
> Phạm vi: các màn dành cho **Trưởng ngành** (`HEAD_OF_MAJOR`):
> * 3a. Thư viện rubric
> * 3b. Chi tiết rubric (cấu hình nhóm tiêu chí / tiêu chí)
> * 3c. Khối "Rubric áp dụng" trong màn chi tiết học kỳ
>
> Không gồm các màn chấm điểm của giảng viên (mục VI.4–VI.6).
>
> **Công nghệ giao diện:** chỉ **HTML + Tailwind CSS + JavaScript thuần**. Mỗi màn hình là **1 file HTML riêng**.
> Mục VI của `CauHinhRubikDiem.md` có nhắc React / shadcn/ui / CVA / Lucide. Với bản giao diện này thì bỏ qua các công nghệ đó, chỉ giữ phần bố cục và hành vi.

---

## I. CÁCH DÙNG TÀI LIỆU NÀY

1. **Mỗi lần chỉ gửi 1 prompt, mỗi prompt chỉ làm 1 file HTML** (hoặc 1 phần của file). Gửi cả 3 màn trong 1 prompt thì AI hay bỏ sót trạng thái và cờ quyền.
2. Gửi theo thứ tự sau:

   | Thứ tự | Prompt | File tạo ra |
   | :---: | :--- | :--- |
   | 0 | Nền tảng | `assets/js/common.js`, `assets/js/mock-data.js`, `assets/js/api.js`, `ui-kit.html` |
   | 1 | Thư viện rubric (3a) | `rubric-library.html` |
   | 2 | Chi tiết rubric, bảng tiêu chí (3b phần 1) | `rubric-detail.html` |
   | 3 | Chi tiết rubric, Lưu / Áp dụng / Sửa kỳ áp dụng / Hủy (3b phần 2) | sửa tiếp `rubric-detail.html` |
   | 4 | Khối Rubric áp dụng trong học kỳ (3c) | `semester-detail.html` |

3. **Prompt 0 phải chạy trước.** Mọi file HTML sau đều nạp chung 3 file JS của Prompt 0, nên các màn dùng cùng kiểu dữ liệu, cùng mock và cùng component, giao diện nhất quán.
4. Khi gửi prompt 1–4, **đính kèm** `CauHinhRubikDiem.md` (hoặc dán mục liên quan) để AI tra cứu những chỗ prompt chưa nói tới.
5. Sau mỗi prompt, kiểm tra bằng checklist ở **mục IV** rồi mới sang prompt tiếp theo.

### Cấu trúc thư mục kết quả

```
[thư mục giao diện]/
├── assets/
│   └── js/
│       ├── common.js       # định dạng số/ngày, escapeHtml, toast, dialog, dropdown, tooltip, badge...
│       ├── mock-data.js    # dữ liệu mẫu, lưu vào localStorage
│       └── api.js          # RUBRIC_API + hàm gọi API (bật/tắt mock)
├── ui-kit.html             # trang demo component dùng chung
├── rubric-library.html     # 3a
├── rubric-detail.html      # 3b
└── semester-detail.html    # 3c
```

- Các màn chuyển cho nhau bằng link thường kèm query string: `rubric-library.html?type=ADVISOR`, `rubric-detail.html?id={publicId}`, `semester-detail.html?id={semesterId}`.
- Mock lưu trong `localStorage`, nhờ vậy sửa ở `rubric-detail.html` rồi quay lại `rubric-library.html` vẫn thấy thay đổi.

---

## II. CẤU TRÚC MỘT PROMPT TẠO GIAO DIỆN TỐT

Mỗi prompt nên có đủ 7 phần dưới đây. Thiếu phần nào thì AI sẽ tự bịa phần đó.

| # | Phần | Viết gì | Thiếu thì bị gì |
| :---: | :--- | :--- | :--- |
| 1 | **Vai trò & mục tiêu** | Màn cho ai, để làm gì, tên file, query string | AI làm màn "quản trị" chung chung, sai người dùng |
| 2 | **Công nghệ & ràng buộc** | HTML + Tailwind (CDN) + JS thuần; cấm framework | AI tự dùng React / Vue / jQuery / Bootstrap |
| 3 | **Dữ liệu & API** | Cấu trúc object (JSDoc), hàm trong `api.js`, ví dụ JSON | AI tự đặt tên field, lệch với BE |
| 4 | **Bố cục** | Liệt kê từ trên xuống: đầu trang, nội dung, thanh dưới | Bố cục lộn xộn, mỗi màn một kiểu |
| 5 | **Trạng thái & quyền** | Mỗi `displayStatus` / cờ BE thì hiện gì, ẩn gì | Hiện nút Sửa trên rubric đang áp dụng |
| 6 | **Hành vi & lỗi** | Bấm nút gọi hàm nào, lỗi 409 / 4xx xử lý ra sao, loading, rỗng | Không có trạng thái loading / lỗi / rỗng |
| 7 | **Tiêu chí nghiệm thu** | Danh sách kiểm tra được bằng mắt | Không biết khi nào là "xong" |

**Lỗi hay gặp khi viết prompt:**
* Viết "làm giống phiếu giấy" mà không mô tả cột → AI tự thêm cột xếp mức Yếu / Khá / Giỏi (hệ thống **không có** xếp mức).
* Không nói "FE không tự suy luận quyền" → AI tự tính `canEdit` từ ngày, lệch với BE.
* Không nói định dạng số → AI hiển thị `8.5` thay vì `8,5`, hoặc hiển thị `0` thay vì "Chưa có điểm".
* Không cho ví dụ JSON → AI đặt tên field `status` thay vì `displayStatus`, `type` thay vì `evaluationType`.
* Không nói "mỗi file mở trực tiếp được" → AI dùng `<script type="module">` / `import`, mở bằng double-click (`file://`) sẽ lỗi CORS.
* Không nói "escape dữ liệu" → AI ghép thẳng tên rubric vào `innerHTML`, dễ lỗi hiển thị và XSS.
* Không nói cách vẽ lại bảng → AI vẽ lại cả bảng sau mỗi lần gõ phím, ô đang nhập bị mất focus.

---

## III. CÁC PROMPT MẪU (sao chép và dùng ngay)

> Phần trong `[...]` là chỗ bạn tự điền hoặc chỉnh (thư mục, tên file màn học kỳ...).

### Đoạn ràng buộc chung (đã có sẵn trong mọi prompt bên dưới)

```text
## Công nghệ (bắt buộc)
- Chỉ dùng HTML + Tailwind CSS + JavaScript thuần (ES2020). KHÔNG dùng React, Vue, Angular, jQuery,
  Alpine, Bootstrap, DaisyUI, Flowbite hay bất kỳ thư viện UI / framework nào. Không có bước build, không npm.
- Tailwind nạp qua CDN, ghim phiên bản:
  <script src="https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4.1.11"></script>
  Màu chủ đạo khai báo trong <style type="text/tailwindcss"> @theme { ... } </style>, chép giống nhau ở mọi file.
- Icon: SVG viết thẳng trong HTML (nét kiểu Lucide), không nạp thư viện icon.
- JS nạp bằng <script src="assets/js/..."></script> thường, KHÔNG dùng type="module" hay import/export,
  để mở file bằng double-click (file://) vẫn chạy. Dùng chung qua namespace window.GPMS.
- Mỗi màn hình là 1 file HTML riêng, script riêng của màn đặt cuối file đó.
- Mọi chuỗi lấy từ dữ liệu khi ghép vào innerHTML phải qua GPMS.escapeHtml().
- Tối ưu cho laptop/desktop (≥ 1280px), không cần tối ưu điện thoại.
- Toàn bộ chữ trên giao diện bằng tiếng Việt.
```

---

### Prompt 0 – Nền tảng (dữ liệu, API, mock, component dùng chung)

````text
## Bối cảnh
Tôi làm giao diện cho hệ thống quản lý đồ án tốt nghiệp (TLU GPMS): các màn cấu hình "Rubric"
(biểu mẫu phiếu chấm điểm) cho Trưởng ngành. Mỗi màn là 1 file HTML riêng. Trước tiên hãy dựng
phần nền tảng dùng chung, CHƯA làm màn nghiệp vụ nào.

## Công nghệ (bắt buộc)
[dán "Đoạn ràng buộc chung"]

## File cần tạo
assets/js/common.js, assets/js/mock-data.js, assets/js/api.js, ui-kit.html.
Thứ tự nạp trong mọi trang: common.js → mock-data.js → api.js → script riêng của trang.

## 1. Cấu trúc dữ liệu (ghi bằng JSDoc ở đầu api.js)
EvaluationType: 'ADVISOR' | 'EXAMINER' | 'COUNCIL'
  Nhãn: ADVISOR = "Phiếu hướng dẫn", EXAMINER = "Phiếu phản biện", COUNCIL = "Phiếu hội đồng"
  Nhãn ngắn cho tab: "Hướng dẫn", "Phản biện", "Hội đồng"
DisplayStatus: 'DRAFT' | 'SCHEDULED' | 'ACTIVE' | 'EXPIRED'
SemesterRef (học kỳ rút gọn): { publicId, name }
  Rubric áp dụng theo KHOẢNG HỌC KỲ: fromSemester = "Từ kỳ" (null khi Nháp), toSemester = "Đến kỳ"
  (null = chưa xác định kỳ kết thúc). Không còn ngày áp dụng (effectiveFrom / effectiveTo).
Semester (dùng cho ô chọn kỳ): { publicId, name, startDate: 'dd-MM-yyyy', endDate: 'dd-MM-yyyy' }

TemplateSummary (1 dòng trong danh sách):
  { publicId, name, evaluationType, displayStatus,
    fromSemester: SemesterRef | null, toSemester: SemesterRef | null,
    totalWeight: number, criteriaCount: number, isValid: boolean,
    updatedBy: string | null, updatedAt: ISO datetime | null,
    semesterCount: number, sheetCount: number }

TemplateDetail:
  { publicId, name, evaluationType, displayStatus, fromSemester, toSemester,
    updatedBy, updatedAt, semesterCount, sheetCount,
    version: number,                  // optimistic lock, gửi lại khi PUT
    groups: [ { publicId | null, name, displayOrder,
                criteria: [ { publicId | null, name, displayOrder, weight } ] } ],
    // Cờ do BE quyết định, FE KHÔNG tự suy luận:
    canEdit, canApply, applyBlockedReason: string | null,
    canChangeFromSemester, canChangeToSemester, canCancelApply, canDelete }

- Nhóm / tiêu chí mới tạo trên FE chưa có publicId (null): thêm thuộc tính clientKey (crypto.randomUUID())
  để định danh phần tử DOM; KHÔNG gửi clientKey lên BE.
- KHÔNG lưu "điểm tối đa" và "trọng số nhóm", chỉ tính ra khi hiển thị.

## 2. api.js
- Mọi response có dạng { code, message?, data? }; code 1000 = thành công.
  code khác 1000 hoặc HTTP lỗi → ném Error có `message` tiếng Việt từ BE (để hiện toast).
  HTTP 409 → ném lỗi có thuộc tính isConflict = true.
- Gom mọi đường dẫn vào 1 object hằng RUBRIC_API ở đầu file (BE có thể đổi tên endpoint).
  API_BASE_URL = '[http://localhost:8080]'. fetch kèm credentials: 'include' (BE đọc JWT từ cookie).
- Biến USE_MOCK = true ở đầu file: true thì gọi mock, false thì gọi fetch thật.
- Các hàm (tất cả trả Promise), đặt trong GPMS.api:
  getTemplates(type) ............. GET    /templates?type={type}
  getTemplate(id) ................ GET    /templates/{id}
  createTemplate(type, name) ..... POST   /templates            → trả publicId mới
  cloneTemplate(id) .............. POST   /templates/{id}/clone → trả publicId mới
  updateTemplate(id, body) ....... PUT    /templates/{id}       (gửi cả cây + version)
  deleteTemplate(id) ............. DELETE /templates/{id}
  getApplyPreview(id, fromId, toId) GET   /templates/{id}/apply-preview?fromSemesterId={fromId}&toSemesterId={toId}
       → { fromSemester, toSemester, assignedSemesters: SemesterRef[], releasedSemesters: SemesterRef[] }
         (dùng cho cả Áp dụng (rubric Nháp) và Sửa kỳ áp dụng (rubric Sắp áp dụng / Đang áp dụng);
          toId bỏ trống thì không gửi tham số toSemesterId)
  applyTemplate(id, fromId, toId)  POST   /templates/{id}/apply           { fromSemesterId, toSemesterId }
  changeSemesterRange(id, fromId, toId)
                                   PATCH  /templates/{id}/semester-range  { fromSemesterId, toSemesterId }
  getCancelApplyPreview(id) ...... GET    /templates/{id}/cancel-apply-preview → { releasedSemesters: SemesterRef[] }
  cancelApply(id) ................ POST   /templates/{id}/cancel-apply
  getSemesters() ................. GET    /semester?size=100&sortBy=startDate&sortDir=DESC → data.content: Semester[]
  getSemesterRubrics(semesterId) . GET    /semester/{semesterId}/evaluation-template
  (Không có API đổi tay rubric của học kỳ.)

## 3. mock-data.js
- Dữ liệu ban đầu ghi trong file; lần đầu chép vào localStorage key 'gpms_rubric_mock',
  các lần sau đọc / ghi localStorage để thao tác sửa, áp dụng có hiệu lực thật giữa các trang.
  Có hàm GPMS.mock.reset() để khôi phục dữ liệu ban đầu.
- Mỗi hàm mock trễ ngẫu nhiên 300–600ms.
- Danh sách học kỳ mock (sắp theo startDate): HK1-2025, HK2-2025, HK3-2025 (đã kết thúc), HK1-2026 (đang diễn ra),
  HK2-2026, HK3-2026 (chưa bắt đầu).
- Loại ADVISOR có 3 rubric:
  * "Rubric ĐATN – Cán bộ hướng dẫn 2025": EXPIRED, từ HK1-2025 đến HK3-2025, 3 học kỳ, 240 phiếu.
  * "Rubric ĐATN – Cán bộ hướng dẫn 2026": ACTIVE, từ HK1-2026, toSemester null, 1 học kỳ có phiếu, 85 phiếu.
  * "Rubric hướng dẫn (bản sửa)": DRAFT, tổng trọng số 90, chưa hợp lệ, 0 học kỳ, 0 phiếu.
- Nội dung rubric ACTIVE đúng như mẫu phiếu giấy:
  1. Chuyên cần, ý thức và thái độ: 1.1 Tham gia đầy đủ các buổi hướng dẫn theo quy định (10),
     1.2 Nghiêm túc, tích cực tham gia trao đổi, thảo luận (10)
  2. Tiến độ thực hiện: 2.1 Thực hiện các nội dung theo đúng đề cương và yêu cầu của giáo viên hướng dẫn (15),
     2.2 Nộp tiến độ đồ án đúng hạn (15)
  3. Đánh giá kết quả thực hiện: 3.1 Hoàn thành và đảm bảo đầy đủ nội dung theo yêu cầu học phần Đồ án tốt nghiệp (25),
     3.2 Đảm bảo yêu cầu về hình thức trình bày, bản vẽ, tham khảo (15)
  4. Tính khoa học và ứng dụng thực tiễn: 4.1 Tính mới, tính sáng tạo (3),
     4.2 Phạm vi và mức độ ứng dụng (4), 4.3 Triển vọng của đề tài (3)
  Rubric 2025 dùng cùng nội dung. Rubric DRAFT chỉ có nhóm 1–3 ở trên (bỏ nhóm 4)
  → tổng 90, không hợp lệ.
- Loại EXAMINER: 1 rubric ACTIVE. Loại COUNCIL: chưa có rubric nào (để test cảnh báo).
- Học kỳ mock id 'HK1-2026': ADVISOR gán rubric 2026, EXAMINER gán rubric ACTIVE, COUNCIL null.
- Mock tự tính trường suy ra sau mỗi thay đổi: displayStatus theo khoảng học kỳ so với hôm nay (giờ Việt Nam):
  fromSemester null → DRAFT; fromSemester.startDate > hôm nay → SCHEDULED;
  toSemester.endDate < hôm nay → EXPIRED; còn lại → ACTIVE.
  Cùng với totalWeight, criteriaCount, isValid (tổng = 100 và mọi nhóm có ≥ 1 tiêu chí), và các cờ:
  DRAFT → canEdit = true, canApply = isValid, canDelete = true;
          canApply false thì applyBlockedReason = "Tổng trọng số phải bằng 100%" hoặc "Có nhóm chưa có tiêu chí"
  SCHEDULED / ACTIVE → canChangeToSemester = true; nếu sheetCount = 0 thì thêm
          canEdit, canChangeFromSemester, canCancelApply = true
  EXPIRED → mọi cờ false (chỉ xem, nhân bản)
- Áp dụng / Sửa kỳ trong mock: khoảng kỳ trùng với rubric khác cùng loại (kể cả Hết áp dụng) → lỗi 409
  "Khoảng học kỳ bị trùng với rubric "{tên}"". Hệ thống KHÔNG tự cắt khoảng của rubric khác.
  "Từ kỳ" đã kết thúc → lỗi; "Đến kỳ" trước "Từ kỳ" → lỗi.
- Có cách giả lập lỗi 409: nếu version gửi lên khác version đang lưu thì trả 409
  (trong ui-kit.html có nút "Tăng version rubric DRAFT" để thử).

## 4. common.js – tiện ích định dạng (GPMS.fmt)
- number(n): dấu phẩy thập phân kiểu Việt Nam, bỏ số 0 thừa: 1.5 → "1,5"; 10 → "10"; 0.3 → "0,3".
- score(n | null): null → "Chưa có điểm" (không để trống, không hiện 0).
- date('2026-01-01') → "01/01/2026"; dateTime(iso) → "14:05 01/01/2026".
- maxPoint(weight) = weight × 10 / 100 (15 → 1,5). parseVnNumber("1,5") → 1.5 (nhận cả "," và ".").
- today(): ngày hôm nay theo múi giờ Asia/Ho_Chi_Minh dạng 'yyyy-MM-dd'; addDays(dateStr, n).
- GPMS.escapeHtml(str); GPMS.qs(name) đọc query string.

## 5. common.js – component dùng chung (hàm JS trả chuỗi HTML hoặc gắn sự kiện)
- badge(variant, text): draft (xám) | scheduled (xanh dương) | active (xanh lá) | expired (xám nhạt)
  | submitted | disqualified.
  templateStatusBadge(displayStatus, fromSemester): "Nháp" | "Sắp áp dụng từ {fromSemester.name}" | "Đang áp dụng" | "Hết áp dụng".
- weightBar(total, size 'sm' | 'md'): thanh "90% / 100%"; < 100 màu amber, = 100 xanh lá, > 100 đỏ.
- confirmDialog({ title, body (HTML), confirmText, variant 'default' | 'destructive',
  requireCheckbox?: text, onConfirm: async () => {} }): trả Promise; nút xác nhận hiện spinner khi chờ,
  lỗi thì giữ hộp thoại và hiện toast.
- openDialog({ title, contentEl, buttons }): hộp thoại dùng chung (confirmDialog dựa trên hàm này).
  Tự xử lý: lớp phủ, focus vào phần tử đầu tiên, giữ Tab trong hộp thoại (focus trap), Esc để đóng,
  click ra ngoài để đóng, trả focus về nút đã mở; role="dialog", aria-modal="true", aria-labelledby.
- toast(type 'success' | 'error', message): góc trên phải, tự tắt sau 4 giây.
- dropdownMenu(buttonEl, items[{ label, onClick, danger? }]): menu "⋯"; Esc / click ngoài để đóng,
  phím ↑ ↓ di chuyển, aria-expanded.
- tooltip: thuộc tính data-tooltip trên phần tử bất kỳ → hiện khi hover và khi focus.
- readonlyBanner(reason, actionHtml), breadcrumb(items), skeletonRows(n), emptyState(title, actionHtml).
- stickyActionBar: khuôn HTML + class Tailwind (dính đáy, bóng đổ phía trên).
- unsavedGuard: GPMS.guard.setDirty(bool); khi dirty thì cảnh báo lúc đóng tab (beforeunload) và
  khi bấm mọi thẻ <a> trong trang thì hỏi "Bạn có thay đổi chưa lưu. Rời trang?" bằng confirmDialog.
  GPMS.guard.leave(url) để rời trang chủ động không bị hỏi (sau khi xóa / nhân bản thành công).

## 6. ui-kit.html
Hiển thị đủ mọi component và mọi variant badge, các nút mở thử dialog / dropdown / toast,
nút "Khôi phục mock" (GPMS.mock.reset) và nút giả lập 409.

## Tiêu chí nghiệm thu
- Mở ui-kit.html bằng double-click (file://) chạy được, console không có lỗi.
- Dialog: Tab không thoát ra ngoài, Esc đóng được, đóng xong focus trở về nút đã mở.
- Không có thư viện nào ngoài Tailwind CDN.
- Chưa tạo màn nghiệp vụ nào.
````

---

### Prompt 1 – Thư viện rubric (3a) – `rubric-library.html`

````text
## Bối cảnh
Dùng lại common.js, mock-data.js, api.js đã tạo ở bước trước (nạp theo đúng thứ tự).
Tạo file rubric-library.html: màn "Thư viện rubric" cho Trưởng ngành, đọc loại phiếu từ
?type=ADVISOR | EXAMINER | COUNCIL. Mục đích: XEM tổng quan các rubric theo dòng thời gian và
CHỌN 1 rubric để mở. Màn này không sửa nội dung và không áp dụng rubric.

## Công nghệ (bắt buộc)
[dán "Đoạn ràng buộc chung"]

## Bố cục (từ trên xuống)
1. Tiêu đề "Cấu hình phiếu chấm".
2. Tabs loại phiếu: Hướng dẫn | Phản biện | Hội đồng. Đổi tab thì cập nhật query `type`
   bằng history.replaceState và tải lại dữ liệu, không tải lại trang. Thiếu / sai `type` → ADVISOR.
   Bên phải: nút "Tạo rubric" (tạo rubric loại của tab đang chọn).
3. Thẻ "Đang áp dụng" (rubric có displayStatus = ACTIVE trong danh sách):
   tên rubric, "Áp dụng từ {fromSemester.name} đến {toSemester.name | 'chưa xác định'}",
   "Đang dùng cho N học kỳ", link "Xem rubric".
   Không có rubric ACTIVE → cảnh báo amber: "Chưa có rubric áp dụng cho loại phiếu này".
4. Bảng rubric. BE đã sắp sẵn (Nháp ở đầu, sau đó theo ngày bắt đầu của "Từ kỳ" giảm dần), FE giữ nguyên thứ tự.
   Cột: Tên | Trạng thái | Từ kỳ | Đến kỳ | Tổng trọng số | Số tiêu chí | Số học kỳ | Sửa gần nhất | (⋯)
   - "Từ kỳ" / "Đến kỳ": hiển thị fromSemester.name / toSemester.name; toSemester null → "Chưa xác định" nếu ACTIVE / SCHEDULED, "–" nếu DRAFT.
   - "Tổng trọng số": chữ đỏ nếu ≠ 100.
   - isValid = false: icon cảnh báo cạnh tên, data-tooltip "Chưa đủ điều kiện áp dụng".
   - "Sửa gần nhất": "{updatedBy} · {GPMS.fmt.dateTime(updatedAt)}".
   - Bấm cả dòng → mở rubric-detail.html?id={publicId}. Dòng có tabindex="0", Enter cũng mở.
   - Menu ⋯ (GPMS.dropdownMenu): "Nhân bản", "Xóa" (chỉ khi DRAFT). Bấm menu không làm mở dòng
     (stopPropagation).
   - KHÔNG có nút "Áp dụng" trên danh sách.

## Hành vi
- Tạo rubric: openDialog có ô nhập tên (bắt buộc, tối đa 255 ký tự, báo lỗi dưới ô) → createTemplate →
  chuyển sang rubric-detail.html?id={publicId mới}.
- Nhân bản: confirmDialog "Tạo bản nháp mới từ rubric {tên}?" → cloneTemplate → chuyển sang màn chi tiết bản mới.
- Xóa: confirmDialog destructive "Xóa rubric nháp {tên}? Toàn bộ nhóm tiêu chí và tiêu chí sẽ bị xóa." →
  deleteTemplate → toast "Xóa thành công" → tải lại danh sách.
- Đang tải: skeleton cho thẻ và bảng. Lỗi tải: thông báo + nút "Thử lại".
  Loại chưa có rubric nào: emptyState "Chưa có rubric nào" + nút "Tạo rubric".
- Lỗi từ BE: toast bằng `message` BE trả về, không tự viết lại nội dung.

## Tiêu chí nghiệm thu
- Đổi tab thì URL đổi theo; F5 vẫn mở đúng tab.
- Tab Hội đồng (mock rỗng) hiện cảnh báo amber và emptyState.
- Rubric nháp 90% hiện chữ đỏ ở cột trọng số và icon cảnh báo có tooltip.
- Menu ⋯ của rubric ACTIVE / EXPIRED không có "Xóa".
- Dùng được hoàn toàn bằng bàn phím; Esc đóng menu và hộp thoại.
````

---

### Prompt 2 – Chi tiết rubric: bảng tiêu chí (3b phần 1) – `rubric-detail.html`

````text
## Bối cảnh
Dùng lại common.js, mock-data.js, api.js. Tạo file rubric-detail.html: màn "Chi tiết rubric",
đọc ?id={publicId}. Bước này chỉ làm: đầu trang, banner chỉ đọc và BẢNG TIÊU CHÍ (xem + sửa trong
bộ nhớ). Nút Lưu / Áp dụng làm ở bước sau, bây giờ chỉ đặt chỗ trên thanh dưới.
Thiếu id hoặc không tìm thấy → thông báo "Không tìm thấy rubric" + link về rubric-library.html.

## Công nghệ (bắt buộc)
[dán "Đoạn ràng buộc chung"]

## Nguyên tắc
- FE KHÔNG tự suy luận quyền từ ngày. Hiện / ẩn dựa trên cờ BE: canEdit, canApply,
  applyBlockedReason, canChangeFromSemester, canChangeToSemester, canCancelApply, canDelete.
- Không có xếp mức (Yếu / Trung bình / Khá / Giỏi / Xuất sắc). Không có tab trong màn này.
- Bảng chiếm toàn bộ chiều rộng nội dung.

## Đầu trang (gọn, 2 dòng)
- Dòng 1: nút ← về rubric-library.html?type={loại} + breadcrumb
  "Cấu hình phiếu chấm › {Phiếu hướng dẫn | Phiếu phản biện | Phiếu hội đồng} › {tên rubric}".
- Dòng 2: tên rubric (canEdit → bấm vào thành ô input, Enter / blur để xong, Esc để hủy)
  + templateStatusBadge + "Áp dụng: {fromSemester.name} → {toSemester.name hoặc 'chưa xác định'}" (DRAFT thì ẩn)
  + chấm "Chưa lưu" khi dữ liệu khác bản gốc + weightBar size sm
  + "Sửa gần nhất: {updatedBy} lúc {updatedAt}" + nút ⋯ (bước sau gắn các mục).
- canEdit = false → readonlyBanner ngay dưới đầu trang:
  ACTIVE / SCHEDULED (đã có phiếu chấm): "Rubric đã có phiếu chấm, không sửa được. Muốn thay đổi thang điểm, hãy tạo rubric mới"
  (rubric Sắp áp dụng / Đang áp dụng chưa có phiếu thì canEdit = true, sửa như Nháp)
  EXPIRED: "Rubric đã hết áp dụng, chỉ xem được."
  kèm nút "Nhân bản để tạo rubric mới" (bước sau gắn hành vi).

## Bảng tiêu chí – giống phiếu giấy của trường
Dùng <table>. Cột: Tiêu chí đánh giá | Trọng số | Điểm tối đa | (cột thứ 4)
- Dòng nhóm (chữ đậm, nền nhạt): "{số thứ tự}. {tên nhóm}" | tổng trọng số nhóm % | tổng điểm tối đa nhóm.
  Hai tổng này TÍNH RA từ tiêu chí con.
- Dòng tiêu chí (thụt vào): "{nhóm}.{tiêu chí}. {tên}" | trọng số % | điểm tối đa.
  Số thứ tự 1, 1.1, 1.2... tự đánh theo vị trí, không cho nhập.
- Dòng cuối "TỔNG": tổng trọng số % | tổng điểm tối đa. Tổng ≠ 100 thì chữ đỏ.
- Điểm tối đa = trọng số × 10 / 100, hiển thị bằng GPMS.fmt.number (VD "1,5").

### Chế độ chỉ đọc (canEdit = false)
- Cột thứ 4 là "Điểm đánh giá", để trống (chỉ để nhìn giống phiếu giấy).

### Chế độ sửa (canEdit = true) – mọi ô sửa trực tiếp trong bảng
- Cột thứ 4 đổi thành cột thao tác: tay nắm kéo thả + nút ↑ ↓ (dùng được bằng bàn phím) + nút xóa.
- Ô Trọng số và ô Điểm tối đa đồng bộ hai chiều: nhập trọng số 5 → điểm tối đa 0,5;
  nhập điểm tối đa 0,5 → trọng số 5. Dữ liệu CHỈ lưu weight.
  Nhận cả "1,5" và "1.5". Trọng số > 0, ≤ 100, tối đa 2 chữ số thập phân.
- Tên nhóm bắt buộc, tối đa 255 ký tự; tên tiêu chí bắt buộc, tối đa 500 ký tự.
- Nút "+ Thêm tiêu chí" cuối mỗi nhóm; nút "+ Thêm nhóm tiêu chí" cuối bảng.
  Thêm xong focus vào ô tên vừa thêm.
- Đổi thứ tự bằng HTML5 Drag and Drop (draggable="true") và nút ↑ ↓: đổi thứ tự nhóm, đổi thứ tự
  tiêu chí trong nhóm, chuyển tiêu chí sang nhóm khác. Sau mỗi thao tác đánh lại displayOrder từ 1.
- Xóa nhóm còn tiêu chí: confirmDialog "Xóa nhóm {tên} và {n} tiêu chí bên trong?". Xóa tiêu chí: xóa ngay.
- Lỗi hiện ngay tại chỗ (viền đỏ + chữ nhỏ dưới ô, aria-invalid, aria-describedby):
  * Nhóm chưa có tiêu chí: "Nhóm cần ít nhất 1 tiêu chí" ngay dưới dòng nhóm.
  * Tên trống, trọng số sai định dạng: dưới ô tương ứng.
  * Tổng ≠ 100%: ở dòng TỔNG, "Tổng trọng số phải bằng 100% (hiện tại 90%)".
- Mỗi lỗi có id riêng để bước sau "nhảy tới lỗi đầu tiên".

## Cách vẽ lại giao diện (quan trọng)
- Dữ liệu đặt trong 1 object state; giữ bản sao gốc (structuredClone) để so sánh ra isDirty.
- Thêm / xóa / đổi thứ tự → vẽ lại phần thân bảng (tbody) rồi trả focus về đúng phần tử theo
  data-key (publicId hoặc clientKey).
- Đang gõ trong ô (sự kiện input) → KHÔNG vẽ lại bảng. Chỉ cập nhật state và các ô hiển thị liên quan:
  ô đồng bộ bên cạnh, tổng nhóm, dòng TỔNG, weightBar, chấm "Chưa lưu", danh sách lỗi.
- Gọi GPMS.guard.setDirty(isDirty) mỗi lần thay đổi.

## Thanh hành động dính đáy (chỉ hiện khi canEdit = true)
- Bên trái: "{n} lỗi cần sửa" (bấm → cuộn và focus tới lỗi đầu tiên); không lỗi thì "Hợp lệ".
- Bên phải: nút "Lưu thay đổi" và nút "Áp dụng" (chỉ khi DRAFT). Bước này chỉ đặt nút, chưa gọi API.

## Tiêu chí nghiệm thu
- Mở rubric ACTIVE: bảng giống hệt phiếu giấy (4 nhóm 20/30/40/10, 9 tiêu chí, TỔNG 100% · 10),
  có readonlyBanner, không có ô nhập, không có thanh dưới.
- Mở rubric DRAFT 90%: sửa được mọi ô; dòng TỔNG đỏ; hiện "1 lỗi cần sửa".
- Nhập điểm tối đa 0,4 → trọng số tự thành 4, weightBar cập nhật ngay; ô đang gõ không mất focus.
- Thêm nhóm rỗng → hiện "Nhóm cần ít nhất 1 tiêu chí".
- Sửa bất kỳ ô nào → hiện chấm "Chưa lưu"; bấm ← thì bị hỏi xác nhận; đóng tab thì trình duyệt cảnh báo.
````

---

### Prompt 3 – Chi tiết rubric: Lưu, Áp dụng, Sửa kỳ áp dụng, Hủy, Xóa (3b phần 2)

````text
## Bối cảnh
Sửa tiếp rubric-detail.html đã làm ở bước trước. Gắn các thao tác vòng đời vào thanh dưới và menu ⋯.
Hiện / ẩn từng thao tác CHỈ theo cờ BE (canEdit, canApply, applyBlockedReason, canChangeFromSemester,
canChangeToSemester, canCancelApply, canDelete). Sau mỗi thao tác thành công: gọi lại getTemplate để lấy cờ mới,
không tự sửa cờ trên FE. Không sửa phần bảng tiêu chí trừ khi cần để gắn thao tác.

## Công nghệ (bắt buộc)
[dán "Đoạn ràng buộc chung"]

## 1. Lưu thay đổi (canEdit)
- Bấm "Lưu thay đổi" hoặc Ctrl+S (chặn hộp thoại lưu trang của trình duyệt):
  updateTemplate(id, { name, version, groups: [...] }) với cả cây; nhóm / tiêu chí mới gửi publicId = null;
  KHÔNG gửi điểm tối đa, KHÔNG gửi clientKey.
- Lỗi chặn lưu: tên trống, trọng số sai định dạng → cuộn tới lỗi đầu tiên, không gọi API.
- Lỗi KHÔNG chặn lưu (vẫn lưu được bản nháp chưa hoàn chỉnh): tổng ≠ 100%, nhóm chưa có tiêu chí.
- Thành công: toast "Cập nhật thành công", cập nhật version mới, hết "Chưa lưu", hiện "Đã lưu lúc HH:mm".
- Lỗi 409 (isConflict): openDialog "Biểu mẫu vừa được người khác sửa. Tải lại để xem bản mới"
  với nút "Tải lại" (bỏ thay đổi, gọi lại getTemplate) và nút "Đóng" (giữ nguyên để tự chép lại).

## 2. Áp dụng (chỉ DRAFT, nút trên thanh dưới)
- canApply = false → nút vẫn hiện nhưng disabled, data-tooltip = applyBlockedReason
  (bọc nút trong <span> để tooltip vẫn hiện khi nút disabled).
- Còn lỗi trên màn → cuộn tới lỗi đầu tiên, không mở hộp thoại.
- Còn thay đổi chưa lưu → confirmDialog "Lưu rồi áp dụng?" → lưu xong mới mở hộp thoại áp dụng.
- Hộp thoại áp dụng:
  * 2 ô chọn học kỳ (<select>, lấy từ getSemesters, hiện theo startDate tăng dần):
    "Từ kỳ" (bắt buộc; chỉ liệt kê kỳ chưa kết thúc: endDate ≥ hôm nay, gồm cả kỳ đang diễn ra) và
    "Đến kỳ" (không bắt buộc, có lựa chọn "Chưa xác định"; chỉ liệt kê kỳ bắt đầu từ "Từ kỳ" trở đi).
    BE vẫn kiểm tra lại mọi điều kiện.
  * Đổi lựa chọn → getApplyPreview(id, fromId, toId) rồi hiển thị:
    "Áp dụng từ {fromSemester.name} đến {toSemester.name | 'chưa xác định'}."
    "{assignedSemesters.length} học kỳ sẽ chuyển sang rubric này: {tên các kỳ}." (rỗng → bỏ câu)
    "Các học kỳ sẽ không còn rubric: {tên các kỳ}." (releasedSemesters rỗng → bỏ câu)
    Preview lỗi (VD 409 "Khoảng học kỳ bị trùng với rubric ...") → hiện message BE ngay trong hộp thoại
    và disabled nút "Áp dụng". Nút "Áp dụng" cũng disabled khi chưa chọn "Từ kỳ".
  * Bấm "Áp dụng" → applyTemplate(id, fromId, toId) → toast → tải lại dữ liệu (badge đổi thành
    "Sắp áp dụng từ ..." hoặc "Đang áp dụng", bảng chuyển sang chế độ theo cờ mới).

## 3. Menu ⋯ ở đầu trang và nút trên readonlyBanner
- "Nhân bản" (luôn có, cũng gắn cho nút "Nhân bản để tạo rubric mới"):
  cloneTemplate → GPMS.guard.leave('rubric-detail.html?id={id mới}').
- "Sửa kỳ áp dụng" (hiện khi canChangeFromSemester hoặc canChangeToSemester): hộp thoại giống Áp dụng
  (2 ô chọn kỳ + preview), điền sẵn kỳ hiện tại. Ô "Từ kỳ" bị khóa khi canChangeFromSemester = false
  (rubric đã có phiếu chấm), kèm data-tooltip "Rubric đã có phiếu chấm, không đổi được Từ kỳ".
  Preview nêu các học kỳ sẽ CHUYỂN SANG rubric này (assignedSemesters) và các học kỳ sẽ KHÔNG CÒN
  rubric (releasedSemesters). Gọi changeSemesterRange.
- "Hủy áp dụng" (canCancelApply): getCancelApplyPreview → confirmDialog "Rubric sẽ quay về Nháp.
  Các học kỳ sau sẽ không còn rubric: {tên các kỳ trong releasedSemesters}. Hệ thống không tự gán
  rubric khác." Gọi cancelApply.
- "Xóa" (canDelete): confirmDialog destructive → deleteTemplate →
  GPMS.guard.leave('rubric-library.html?type={loại}').
- Mục nào cờ false thì ẩn hẳn (không để disabled).

## 4. Chung
- Nút đang gọi API: hiện spinner, disabled để chặn bấm lặp.
- Lỗi BE (code ≠ 1000): toast với message BE trả về.

## Tiêu chí nghiệm thu
- Rubric DRAFT 90%: nút Áp dụng disabled, hover hiện lý do.
- Sửa thành 100% rồi bấm Áp dụng khi chưa lưu → bị hỏi "Lưu rồi áp dụng?".
- Ô "Từ kỳ" không có học kỳ đã kết thúc; ô "Đến kỳ" không có kỳ bắt đầu trước "Từ kỳ".
- Chọn khoảng kỳ trùng rubric khác cùng loại → preview hiện lỗi BE, nút "Áp dụng" disabled.
- Áp dụng xong: badge đổi, banner / chế độ sửa đúng theo cờ mới; quay lại rubric-library.html thấy
  cột "Từ kỳ" / "Đến kỳ" của rubric vừa áp dụng.
- Bấm nút giả lập 409 ở ui-kit.html rồi lưu → hiện đúng hộp thoại xung đột.
- Rubric ACTIVE đã có phiếu: menu ⋯ chỉ có "Nhân bản" và "Sửa kỳ áp dụng" (ô "Từ kỳ" bị khóa).
- Rubric EXPIRED: menu ⋯ chỉ có "Nhân bản".
- Xóa / nhân bản xong chuyển trang không bị hỏi "chưa lưu".
````

---

### Prompt 4 – Khối "Rubric áp dụng" trong học kỳ (3c) – `semester-detail.html`

````text
## Bối cảnh
Dùng lại common.js, mock-data.js, api.js. Tạo file semester-detail.html, đọc ?id={semesterId}
(mock: 'HK1-2026'). [Nếu đã có file màn chi tiết học kỳ thì thay câu này bằng: "Thêm khối vào file
{tên file}, KHÔNG sửa phần khác của màn".] Phần thông tin học kỳ chỉ cần đơn giản (tên kỳ, ngày bắt đầu,
ngày kết thúc lấy từ mock); trọng tâm là khối "Rubric áp dụng".

## Công nghệ (bắt buộc)
[dán "Đoạn ràng buộc chung"]

## Dữ liệu
getSemesterRubrics(semesterId) → data: mảng luôn đủ 3 phần tử theo thứ tự ADVISOR, EXAMINER, COUNCIL:
  { evaluationType, evaluationTypeName,
    templatePublicId, templateName, fromSemester: SemesterRef, toSemester: SemesterRef | null,
    displayStatus, displayStatusName }
  Loại chưa có rubric: các field rubric vắng mặt / null.
Khối này CHỈ XEM: rubric của học kỳ do khoảng học kỳ của rubric quyết định, không có API đổi tay.

## Bố cục
Card tiêu đề "Rubric áp dụng", 3 dòng: Hướng dẫn / Phản biện / Hội đồng. Mỗi dòng:
- Tên rubric (link rubric-detail.html?id={templatePublicId}) + badge
  + "{fromSemester.name} → {toSemester.name | 'chưa xác định'}".
- Không có rubric → cảnh báo amber "Chưa có rubric áp dụng".
- KHÔNG có nút "Đổi rubric". Dưới card có ghi chú chữ xám: "Muốn đổi rubric của học kỳ, vào Cấu hình
  phiếu chấm và sửa kỳ áp dụng của rubric" (link rubric-library.html?type=ADVISOR).

## Tiêu chí nghiệm thu
- Dòng Hội đồng (mock null) hiện cảnh báo amber.
- Không có nút đổi rubric ở bất kỳ dòng nào.
- Bấm tên rubric mở đúng rubric-detail.html.
````

---

## IV. CHECKLIST KIỂM TRA SAU MỖI PROMPT

| # | Kiểm tra | Áp dụng cho |
| :---: | :--- | :--- |
| 1 | Chỉ có HTML + Tailwind CDN (ghim phiên bản) + JS thuần; không React / Vue / jQuery / Bootstrap / thư viện icon | Mọi file |
| 2 | Mở file bằng double-click chạy được, không có `type="module"` / `import`, console không lỗi | Mọi file |
| 3 | Mỗi màn 1 file HTML; 3 file JS chung được nạp đúng thứ tự, không chép lại code chung vào từng file | Mọi file |
| 4 | Dữ liệu ghép vào `innerHTML` đều qua `GPMS.escapeHtml` (thử đặt tên rubric `<b>abc</b>`) | Mọi màn |
| 5 | Số hiển thị dấu phẩy (`1,5`), ngày `dd/MM/yyyy` | Mọi màn |
| 6 | Không có cột / ô xếp mức Yếu – Khá – Giỏi | 3b |
| 7 | Hiện/ẩn nút dựa trên cờ BE, không có kiểu `if (fromSemester.startDate > today)` trong code của màn | 3a, 3b |
| 8 | State chỉ lưu `weight`; điểm tối đa và tổng nhóm là giá trị tính ra | 3b |
| 9 | Body `PUT` không có `maxPoint`, `clientKey`; có `version` | 3b |
| 10 | Gõ trong ô không bị mất focus | 3b |
| 11 | Có query string riêng, F5 không mất chỗ, có nút ← quay lại | 3a, 3b, 3c |
| 12 | Có đủ trạng thái đang tải / rỗng / lỗi | Mọi màn |
| 13 | Rời màn khi chưa lưu thì bị hỏi | 3b |
| 14 | Esc đóng hộp thoại / menu, Tab đi được hết các ô, focus không thoát khỏi hộp thoại | Mọi màn |
| 15 | Toast lỗi dùng `message` BE trả về | Mọi màn |

**Khi AI làm sai:** đừng gửi lại cả prompt. Gửi prompt sửa ngắn chỉ ra đúng chỗ sai, ví dụ:

```text
Trong rubric-detail.html, khi canEdit = false bạn vẫn hiện nút xóa tiêu chí. Hãy ẩn cột thao tác và
thay bằng cột "Điểm đánh giá" để trống đúng như yêu cầu. Không sửa phần khác.
```

```text
Trong rubric-detail.html, mỗi lần gõ vào ô trọng số thì bảng bị vẽ lại và ô mất focus. Khi đang gõ chỉ
cập nhật ô điểm tối đa bên cạnh, tổng nhóm, dòng TỔNG và weightBar; không vẽ lại tbody. Không sửa phần khác.
```

**Khi chuyển từ mock sang BE thật:** đặt `USE_MOCK = false` trong `api.js` và sửa `API_BASE_URL`. Phải mở trang qua một web server (ví dụ Live Server của VS Code), không mở bằng `file://`, và BE phải cho phép CORS kèm cookie từ địa chỉ đó.

---

## V. ĐIỂM CÒN CHỜ BE XÁC NHẬN

Các prompt trên dùng tạm những giả định sau. Khi BE chốt, chỉ cần sửa object `RUBRIC_API` trong `api.js` và `mock-data.js`.

| # | Giả định trong prompt | Vấn đề | Cần chốt |
| :---: | :--- | :--- | :--- |
| 1 | Đường dẫn `/templates`, `/templates/{id}/...` (theo `CauHinhRubikDiem.md` VI) | Trái quy ước danh từ số ít của BE (`CLAUDE.md`), dễ trùng với module khác | Đổi thành `/evaluation-template/...`? |
| 2 | `POST /templates` và `/clone` trả về `publicId` mới | Quy ước BE: API ghi chỉ trả `message`, không trả `data`; nhưng FE cần `publicId` để chuyển màn | Có cho ngoại lệ trả `publicId` không |
| 3 | `TemplateDetail.version` và HTTP 409 | Bảng entity `EvaluationTemplate` (III.2) chưa có cột `version`; `ErrorCode` chưa chắc có mã trả 409 | Thêm cột `version` và ErrorCode xung đột |
| 4 | `GET /templates/{id}/apply-preview` | Tài liệu yêu cầu "BE cung cấp số liệu trước khi xác nhận" nhưng chưa đặt tên API | Tên API và các field trả về |
| 5 | `GET /semester/{id}/evaluation-template` (chỉ xem) | Đã chốt: rubric áp dụng theo khoảng học kỳ, bỏ API đổi tay rubric của học kỳ và cờ `canChange` | Đã chốt |
| 6 | Lưu được bản nháp chưa đủ 100% hoặc có nhóm rỗng; chỉ chặn khi Áp dụng | Tài liệu có cờ `isValid` cho bản nháp nên suy ra là lưu được, nhưng chưa ghi rõ | Xác nhận lỗi nào chặn Lưu, lỗi nào chỉ chặn Áp dụng |
| 7 | FE gọi BE bằng `fetch` kèm cookie `access_token` | Trang HTML tĩnh chạy khác địa chỉ với BE, cần cấu hình CORS `allowCredentials` | BE có cấu hình CORS cho địa chỉ chạy giao diện chưa |
