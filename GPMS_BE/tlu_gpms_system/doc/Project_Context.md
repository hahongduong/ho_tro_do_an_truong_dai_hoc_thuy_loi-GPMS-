# Project_Context.md
# Bối cảnh tổng thể đồ án
## Tên đề tài
**Hệ thống hỗ trợ quản lý quy trình thực hiện đồ án tốt nghiệp tại Khoa Công nghệ Thông tin, Trường Đại học Thủy lợi**
---
# 1. Mục tiêu của hệ thống
Hệ thống được xây dựng nhằm số hóa và tập trung hóa toàn bộ quy trình quản lý đồ án tốt nghiệp của Khoa Công nghệ Thông tin, Trường Đại học Thủy lợi.
Mục tiêu chính:
- Thay thế các công cụ quản lý rời rạc đang sử dụng:
  - Email
  - Google Sheets
  - Tài liệu thủ công
- Chuẩn hóa quy trình quản lý đồ án.
- Giảm thao tác thủ công.
- Theo dõi tiến độ đồ án tập trung.
- Hỗ trợ phân công và chấm điểm minh bạch.
- Đảm bảo tính liêm chính học thuật.
- Hỗ trợ thống kê và báo cáo.
---

# 2. Phạm vi hệ thống
## Trong phạm vi
- Website quản lý đồ án tốt nghiệp.
- Quản lý toàn bộ vòng đời đồ án.
- Quản lý người dùng và phân quyền.
- Quản lý hồ sơ đồ án.
- Quản lý đề cương.
- Quản lý báo cáo.
- Quản lý phản biện.
- Quản lý hội đồng.
- Quản lý chấm điểm.
- Quản lý lịch bảo vệ.
- Thống kê và báo cáo.

## Ngoài phạm vi
- Mobile Application.
- Chuyển đổi sang kiến trúc Microservice.
---

# 3. Đối tượng sử dụng
## Sinh viên
Thực hiện đồ án và nộp hồ sơ.

## Giáo viên hướng dẫn (Giáo viên hướng dẫn)
Theo dõi và hướng dẫn sinh viên.

## Giáo viên nhận xét (Giáo viên nhận xét)
Đánh giá đề cương.

## Giáo viên phản biện (Giáo viên phản biện)
Đánh giá phản biện đồ án.

## Chủ tịch hội đồng
Điều phối bảo vệ.

## Thư ký hội đồng
Ghi biên bản và hỗ trợ hội đồng.

## Trưởng bộ môn
Quản lý toàn bộ quy trình đồ án.

## Admin
Quản trị hệ thống.

---
# 4. Kiến trúc hệ thống
## Kiến trúc
Monolithic Architecture

Lý do:
- Phù hợp quy mô đồ án tốt nghiệp.
- Dễ phát triển.
- Dễ triển khai.
- Dễ bảo trì.
- Không có yêu cầu Microservice.

---

# 5. Công nghệ sử dụng
## Frontend
- React

## Backend
- Spring Boot

## Database
- MySQL

## Hạ tầng
- Docker
- AWS
---

# 6. Yêu cầu phi chức năng

## Hiệu năng
- Hệ thống cần đáp ứng khoảng 200–300 người dùng đồng thời trong giai đoạn cao điểm.

## Bảo mật
- Áp dụng phân quyền RBAC.
- Bảo vệ dữ liệu người dùng.
- Chỉ người có thẩm quyền mới truy cập được dữ liệu tương ứng.

## Khả năng mở rộng
- Cho phép mở rộng chức năng trong tương lai.
- Không định hướng chuyển sang Microservice.

## Nền tảng
- Website.

---

# 7. Các vai trò trong hệ thống

1. Student
2. Admin
3. Head Of Department (Trưởng bộ môn)
4. Supervisor (Giáo viên hướng dẫn)
5. Reviewer (Giáo viên nhận xét)
6. Examiner (Giáo viên phản biện)
7. Chairman
8. Secretary

Ghi chú:
Một giảng viên có thể đảm nhận nhiều vai trò khác nhau tùy học kỳ.
Ví dụ:
- Giáo viên hướng dẫn
- Giáo viên phản biện
- Chủ tịch hội đồng
đồng thời trong cùng một học kỳ.

---

# 8. Các quy tắc nghiệp vụ đã xác nhận

## BR-01
Một sinh viên chỉ thực hiện một đồ án.
1 Sinh viên ↔ 1 Đồ án
---

## BR-02
Một sinh viên chỉ đăng ký một giáo viên hướng dẫn.
1 Sinh viên → 1 Giáo viên hướng dẫn

---

## BR-03
Một đề tài thông thường có một Giáo viên hướng dẫn.
1 Đề tài → 1 Giáo viên hướng dẫn

---

## BR-04
Một số trường hợp đặc biệt có hai Giáo viên hướng dẫn.
1 Đề tài → 2 Giáo viên hướng dẫn

Ví dụ:
- Giáo viên hướng dẫn chính
- Giáo viên hướng dẫn phụ (Do trưởng bộ môn phân công)

---

## BR-05
Giáo viên nhận xét phải khác giáo viên hướng dẫn.
Giáo viên nhận xét ≠ Giáo viên hướng dẫn

---

## BR-06
Giáo viên phản biện phải khác giáo viên hướng dẫn.
Giáo viên phản biện ≠ Giáo viên hướng dẫn
Giáo viên phản biện phải là thành viên của hội đồng mà sinh viên được gán vào.
Chỉ Chủ tịch hoặc Thư ký của hội đồng mới có quyền phân công giáo viên phản biện.

---

## BR-07
Điểm ra hội đồng sinh viên được tính bằng trung bình cộng điểm của 5 thành viên hội đồng.
Điểm phản biện được tính bằng trung bình cộng điểm của 2 giáo viên phản biện.
Điểm cuối cùng (Điểm tổng kết) tính theo QĐ1305 – Điều 9.1: trung bình cộng **tất cả điểm cá nhân** của GVHD (có GV đồng hướng dẫn thì lấy TB 2 phiếu, tính là 1 điểm), 2 GVPB và các thành viên Hội đồng đã chấm (người vắng không tính, tối thiểu 3); điểm lệch ≥ 1.5 chỉ cảnh báo, vẫn được tính; Đạt khi Điểm Hội đồng và Điểm tổng kết đều ≥ 5.5; làm tròn 1 chữ số `[QĐ1305 – Điều 9.1]`.
Sinh viên chỉ xem được 3 điểm nhóm và Điểm tổng kết, không xem điểm tiêu chí hay điểm từng phiếu.

---

## BR-08
Thông báo được gửi tự động theo sự kiện phát sinh.
Event-driven Notification

---

## BR-09
Trưởng bộ môn là người tạo hội đồng và lịch bảo vệ và phân công giáo viên và các sinh viên vào hội đồng
Một hội đồng tối đa 5 người (3 ủy viên, 1 thư ký, 1 chủ tịch)
---

## BR-10
Chủ tịch hoặc Thư ký có quyền đổi lịch bảo vệ.

---

## BR-11
Quy trình phê duyệt phân công Giáo viên hướng dẫn (GVHD) là quy trình 2 cấp (Two-tier Approval):
- Cấp 1 (Giảng viên): Giáo viên duyệt/từ chối đơn đăng ký của sinh viên (chấp thuận tiếp nhận sơ bộ).
- Cấp 2 (Trưởng bộ môn): Trưởng bộ môn là người xác nhận cuối cùng xem giáo viên đó có được hướng dẫn sinh viên hay không.
  - Nếu số lượng phân bổ chưa hợp lý (người thừa, người thiếu), Trưởng bộ môn có quyền điều phối, phân công lại để chia đều sinh viên cho các giảng viên (cân bằng tải).
  - Trưởng bộ môn phân công giáo viên hướng dẫn cho các sinh viên chưa có GVHD (do hết hạn hoặc bị từ chối).
  - Trưởng bộ môn không được phân công vượt chỉ tiêu `max_students` của giảng viên.
  - Khi Trưởng bộ môn điều chuyển hoặc chốt danh sách, không còn đơn nào ở trạng thái `PENDING`.
  - Chỉ được chốt danh sách khi 100% sinh viên đã được phân công, không còn sinh viên chưa có GVHD.
  - Sau khi Trưởng bộ môn phê duyệt, danh sách phân công GVHD chính thức mới được công bố và có hiệu lực.

Ngoại lệ về `DISQUALIFIED`: quy tắc chung là sinh viên không hoàn thành đúng hạn thì bị `DISQUALIFIED`, nhưng quy tắc này không áp dụng cho Giai đoạn 1. Sinh viên quên nộp đơn hoặc bị từ chối hết sẽ được Trưởng bộ môn gán GVHD; hết hạn đăng ký không ai bị loại. Job quét deadline không được áp dụng cho Giai đoạn 1.

---

# 9. Các module nghiệp vụ đã xác định

## Account Management 
- Đăng nhập
- Đăng xuất
- Quản lý tài khoản
- Phân quyền
- Trạng thái tài khoản

## Semester Management
- Quản lý học kỳ

## Student Management
- Quản lý sinh viên

## Lecturer Management
- Quản lý giảng viên

## Registration Management
- Đăng ký Giáo viên hướng dẫn
- Đăng ký đề tài

## Thesis Management
- Đề tài
- Đề cương
- Báo cáo

## Review Management
- Nhận xét
- Phản biện

## Progress Management
- Theo dõi tiến độ
- Phiếu theo dõi

## Defense Management
- Hội đồng
- Lịch bảo vệ
- Đổi lịch

## Scoring Management
- Điểm hướng dẫn
- Điểm phản biện
- Điểm hội đồng

## Document Management
- Tài liệu mẫu

## Notification Management
- Thông báo

---

# 10. Workflow tổng thể đã hiểu
Giai đoạn 1: Đăng ký Giáo viên hướng dẫn
1. Sinh viên:
   → Đăng ký Giáo viên hướng dẫn
   → Đăng ký đề tài sơ bộ
2. Giáo viên hướng dẫn (Cấp 1):
   → Duyệt tiếp nhận sơ bộ / Từ chối (không cần nêu lý do)
3. Trưởng bộ môn (Cấp 2 - Xác nhận cuối cùng & Điều phối cân bằng tải):
   → Thẩm định danh sách và chỉ tiêu hướng dẫn của từng giảng viên
   → Phân công lại giảng viên nếu thấy chưa hợp lý nhằm chia đều sinh viên cho các giáo viên (tránh trường hợp người thừa, người thiếu)
   → Phân công GVHD cho các sinh viên chưa có giáo viên hướng dẫn
   → Phê duyệt và chính thức công bố danh sách phân công GVHD cho sinh viên toàn khóa

---

Giai đoạn 2: Đề cương
Trương bộ môn
→ Phân công giáo viên nhận xét đề cương cho sinh viên (Giáo viên nhận xét không được là giáo viên hướng dẫn)
→ Phân công xong 100% sinh viên đủ điều kiện trước khi tạo hạn nộp đề cương

Sinh viên
→ Nộp đề cương (Có thể nộp nhiều lần nếu còn hạn)
Giáo viên nhận xét
→ Nhận xét
→ Duyệt/Yêu cầu chỉnh sửa (sinh viên nộp lại nếu còn hạn)
→ Hết hạn mà sinh viên không nộp lại: đề cương tự động chuyển REJECTED

---

Giai đoạn 3: Thực hiện đồ án
Giáo viên hướng dẫn
→ Chấm điểm tiến trình từng tuần
→ Nộp phiếu theo dõi

---

Giai đoạn 4: Báo cáo
Sinh viên
→ Nộp báo cáo (Có thể nộp nhiều lần nếu còn hạn)
Giáo viên hướng dẫn
→ Kiểm tra
→ Check trùng lặp
→ Duyệt/Yêu cầu chỉnh sửa (sinh viên nộp lại nếu còn hạn)
→ Hết hạn mà sinh viên không nộp lại: báo cáo tự động chuyển REJECTED

---

Giai đoạn 5: Phân công hội đồng
Trưởng bộ môn 
→ phân công giáo viên vào hội đồng (3 ủy viên, 1 chủ tịch, 1 thư kí)
→ Gán sinh viên vào mỗi hội đồng

Chủ tịch hoặc thư kí sau khi phân công
→ Tạo lịch phản biện và phân công giáo viên phản biện cho sinh viên 
(Giáo viên phản biện phải là thành viên của hội đồng mà sinh viên được gán vào, và phải khác giáo viên hướng dẫn của sinh viên đó)
→ Đổi lịch bảo vệ 
→ Tạo ca bảo vệ cho các sinh viên theo lịch
---

Giai đoạn 6: Phản biện
Giáo viên phản biện
→ Đánh giá
→ Chấm điểm phản biện

---

Giai đoạn 7: Bảo vệ
Thư kí
→ Ghi biên bản

Thành viên hội đồng
→ Chấm điểm

---
Giai đoạn 8: Kết thúc
Trưởng bộ môn
→ Thống kê
→ Báo cáo

---


# 11. Những thông tin chưa được cung cấp
Các nội dung sau chưa được mô tả chi tiết:
- Quy trình chi tiết của từng giai đoạn.
- Biểu mẫu thực tế.
- Quy trình vận hành thực tế của từng vai trò.
Các nội dung trên sẽ được bổ sung trong các cuộc trao đổi tiếp theo.
