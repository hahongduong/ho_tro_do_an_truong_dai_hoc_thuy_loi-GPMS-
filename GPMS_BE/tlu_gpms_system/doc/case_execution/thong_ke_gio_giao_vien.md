# Thống kê giờ đồ án của giáo viên

Feature: `features/statistic` (chỉ đọc, không có entity riêng).

## Công thức (theo file mẫu "Thong ke.xlsx")

```
Tổng giờ = HĐA x 14 + CT x 0.3 + TK x 0.3 + UV x 0.25 + (PB1 + PB2) x 1.5
```

Hệ số đặt trong `service/helper/WorkloadTally.java`, BE trả kèm trong response (`coefficients`) để FE hiển thị.

| Cột | Cách đếm (trong một học kỳ) |
|---|---|
| HĐA | Số đề tài GV là GVHD chính **hoặc** đồng hướng dẫn (mỗi người tính đủ 1). Bỏ đề tài `CANCELLED`, `DISQUALIFIED` |
| CT / TK / UV | Số sinh viên được gán vào hội đồng mà GV giữ vai trò Chủ tịch / Thư ký / Ủy viên. Bỏ hội đồng `CANCELLED` và sinh viên `FAILED_REVIEW` (không ra bảo vệ) |
| PB1 / PB2 | Số đồ án GV phản biện với thứ tự GVPB 1 / 2. Bỏ hội đồng `CANCELLED` |

## Phạm vi

- Lọc theo **ngành của sinh viên** (sheet "CNPM" = giờ mọi GV, kể cả GV bộ môn khác, làm cho SV ngành CNPM).
- Trưởng bộ môn: "Cả khoa" = mọi ngành cùng khoa với ngành mình phụ trách; chọn ngành ngoài khoa → `MAJOR_NOT_IN_SCOPE` (3018).
- Admin (`ACCESS_ALL_MAJORS`): mọi ngành.
- Danh sách GV = GV có số liệu + GV đang hoạt động thuộc các ngành đang xem (hiện số 0).

## API

| Method | URL | Quyền | Mô tả |
|---|---|---|---|
| GET | `/statistic/workload?semesterId=&majorId=` | ADMIN, HEAD_OF_MAJOR | `majorId` rỗng = cả khoa |
| GET | `/statistic/workload/export?semesterId=&majorId=` | ADMIN, HEAD_OF_MAJOR | Excel: sheet "Cả khoa" + mỗi ngành một sheet (hoặc chỉ ngành đang chọn); cột Tổng giờ là công thức |
| GET | `/statistic/workload/me?semesterId=` | Mọi role giảng viên | Giờ của chính GV, kèm tách theo ngành sinh viên |

`semesterId` rỗng = học kỳ hiện tại.

## FE

- TBM: `/department/workload-statistic` (menu "Thống kê giờ GV").
- Giáo viên: `/lecturer/workload` và `/department/lecturer/workload` (menu "Thống kê giờ của tôi").
