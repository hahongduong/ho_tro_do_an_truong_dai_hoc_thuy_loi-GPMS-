# Quy tắc lịch bảo vệ và chuyển Hội đồng (chốt 29/11/2026)

## Trùng lịch giữa các Hội đồng
- **Chỉ chặn khi xếp ca** (và khi dời ca do đổi ngày). Tạo Hội đồng, gán thành viên không bị chặn.
- Hai ca của 2 Hội đồng **chồng giờ** bị chặn nếu trùng phòng (`DEFENSE_SLOT_ROOM_CONFLICT`) hoặc 2 Hội đồng có chung
  thành viên (`DEFENSE_SLOT_MEMBER_CONFLICT`). Ca liền kề không tính. Tên phòng so sánh không phân biệt hoa thường,
  bỏ khoảng trắng đầu cuối; cách viết khác nhau ("P302" và "Phòng 302") không nhận ra là cùng phòng.
- Chưa kiểm tra lại khi thay thành viên sau khi đã xếp ca.

## Đổi ngày / giờ Hội đồng (sửa 1 Hội đồng hoặc sửa ngày chung)
- Đổi **ngày**: ca của sinh viên chưa bảo vệ và ca nhóm được dời đúng số ngày, **giữ nguyên giờ**; sinh viên và
  thành viên Hội đồng được thông báo.
- Sinh viên đã bảo vệ giữ nguyên lịch; ca nhóm đang chứa họ cũng giữ ngày cũ, sinh viên được dời sẽ rời ca nhóm đó.
- Sau khi dời, mọi ca còn lại phải nằm trong khung Hội đồng và mốc `TO_CHUC_HOI_DONG_BAO_VE`, không trùng ca đã bảo vệ
  và không trùng lịch Hội đồng khác. Vi phạm thì **từ chối toàn bộ** (`COUNCIL_SCHEDULE_MOVE_INVALID` hoặc mã trùng lịch).
- Chỉ đổi giờ trong cùng ngày thì không dời ca, chỉ kiểm tra ca còn nằm trong khung mới.
- Đổi phòng Hội đồng: sinh viên chưa xếp ca đi theo phòng mới, ca đã xếp giữ phòng ghi trên ca.

## Giờ của sinh viên và ca nhóm
- Giờ bảo vệ phải nằm trong ngày và khung giờ của ca nhóm được chọn hoặc đang giữ (`DEFENSE_SLOT_OUT_OF_SESSION`).

## Chuyển sinh viên sang Hội đồng khác
- `PUT /defense-council/{councilPublicId đích}/assignment/transfer`, body `{ "assignmentPublicIds": [...] }`.
- Tất cả hoặc không. Điều kiện = điều kiện gỡ khỏi Hội đồng cũ + điều kiện gán vào Hội đồng mới.

## Khác
- GVPB được sửa điểm trong buổi bảo vệ cả khi sinh viên chưa được xếp ca (`READY_FOR_DEFENSE`); nộp lại bắt buộc có nhận xét.
- Tạo file phiếu chấm lỗi thì gỡ liên kết file cũ (xuất lại bằng API export).
