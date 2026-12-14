# Thông báo thay đổi Backend cho Frontend: Bổ sung `coMentorName` vào Tổng quan Đăng ký GVHD

Tài liệu này mô tả thay đổi vừa cập nhật ở Backend (`tlu_gpms_system`) cho API tổng quan đăng ký GVHD để team Frontend (`Frontend/Student`) đối chiếu và điều chỉnh nếu cần.

> Tài liệu gốc liên quan: [API_Advisor_Registration.md](./API_Advisor_Registration.md)

---

## 1. Nội dung thay đổi phía Backend

Trước đây, endpoint `GET /api/student/advisor-registrations/overview` (`RegistrationOverviewResponse`) chỉ trả về trường `mentorName` (GVHD chính từ `ThesisTopic.lecturer`), chưa trả về giảng viên đồng hướng dẫn (`ThesisTopic.coLecturer`).

Backend đã bổ sung trường **`coMentorName`** vào `RegistrationOverviewResponse`:

* **Endpoint:** `GET /api/student/advisor-registrations/overview?semesterPublicId={uuid}`
* **Response JSON mẫu (HTTP 200):**

```json
{
  "code": 1000,
  "data": {
    "semesterPublicId": "22222222-2222-2222-2222-222222222222",
    "mentorName": "Nguyễn Văn An",
    "coMentorName": "Trần Thị Bình",
    "topicName": "Hệ thống quản lý đồ án tốt nghiệp TLU",
    "deadlineName": "Đăng kí gvhd",
    "deadlineStartDate": "2026-11-01T00:00:00",
    "deadlineEndDate": "2026-11-15T23:59:59",
    "deadlineActive": true,
    "deadlineStatus": "OPEN",
    "isAssignmentLocked": true
  }
}
```

### Quy tắc trả về của `mentorName` và `coMentorName`
| Trường hợp | `mentorName` | `coMentorName` |
|---|---|---|
| Chưa chốt danh sách phân công (`isAssignmentLocked === false`) hoặc chưa có `ThesisTopic` trong kỳ | `null` | `null` |
| Đã chốt danh sách (`isAssignmentLocked === true`) và đề tài chỉ có 1 GVHD chính | Họ tên GVHD chính (`ThesisTopic.lecturer`) | `null` |
| Đã chốt danh sách (`isAssignmentLocked === true`) và đề tài có cả GVHD chính + GV đồng hướng dẫn | Họ tên GVHD chính (`ThesisTopic.lecturer`) | Họ tên GV đồng hướng dẫn (`ThesisTopic.coLecturer`) |

---

## 2. Hướng dẫn cập nhật phía Frontend (`Frontend/Student`)

### 2.1. TypeScript Interface (`src/features/registration_management/types/registration.types.ts`)
Trường `coMentorName` hiện đã được Backend trả về chính thức (luôn có key `coMentorName` trong JSON, giá trị là `string | null`), nên có thể khai báo bắt buộc trong `RegistrationOverviewResponse`:

```typescript
export interface RegistrationOverviewResponse {
  semesterPublicId: string
  mentorName: string | null
  coMentorName: string | null
  topicName: string | null
  deadlineName: string | null
  deadlineStartDate: string | null
  deadlineEndDate: string | null
  deadlineActive: boolean | null
  deadlineStatus: AdvisorRegistrationDeadlineStatus | null
  isAssignmentLocked: boolean
}
```

### 2.2. Xử lý trong `StudentRegistrationPage.tsx`
* Vì Backend luôn trả về `coMentorName` (`string | null`, không còn `undefined`), biểu thức kiểm tra hiện tại trên FE:
  ```typescript
  const hasCoMentorFieldInOverview =
    registrationOverview?.coMentorName !== undefined ||
    registrationOverview?.coLecturerName !== undefined
  ```
  sẽ trả về `true` ngay lập tức mà **không cần gọi thêm API fallback** (`useRegistrationTopicAdvisors`) khi đề tài đã có `mentorName`.
* Các điểm nên kiểm tra thêm trên UI:
  1. Đảm bảo phần hiển thị card tổng quan / thông tin GVHD hiện đủ cả **GVHD chính** (`mentor`) và **GV đồng hướng dẫn** (`coMentor`) khi `Boolean(coMentor)` là `true` (và ẩn dòng đồng hướng dẫn hoặc hiển thị `"Không có"` khi `coMentor === ''` / `null`).
  2. Có thể bỏ hẳn fallback `useRegistrationTopicAdvisors` sau khi toàn bộ môi trường BE đã cập nhật bản mới này (hoặc giữ làm fallback an toàn nếu cần tương thích ngược).
  3. Cập nhật mục `3.5` và `5.2` trong [API_Advisor_Registration.md](./API_Advisor_Registration.md) nếu muốn đồng bộ tài liệu chung.
