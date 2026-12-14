# Quy tắc lịch bảo vệ và chuyển Hội đồng (chốt 29/11/2026)

## Trùng lịch giữa các Hội đồng
- **Chỉ chặn khi xếp ca** (và khi dời ca do đổi ngày). Tạo Hội đồng, gán thành viên không bị chặn.
- Hai ca của 2 Hội đồng **chồng giờ** bị chặn nếu trùng phòng (`DEFENSE_SLOT_ROOM_CONFLICT`) hoặc 2 Hội đồng có chung
  thành viên (`DEFENSE_SLOT_MEMBER_CONFLICT`). Ca liền kề không tính. Tên phòng so sánh không phân biệt hoa thường,
  bỏ khoảng trắng đầu cuối; cách viết khác nhau ("P302" và "Phòng 302") không nhận ra là cùng phòng.
- Chưa kiểm tra lại khi thay thành viên sau khi đã xếp ca.

## Khung bảo vệ của Hội đồng nằm trong mốc tổ chức bảo vệ
- Tạo Hội đồng, sửa ngày giờ 1 Hội đồng (nút "Sửa ngày giờ bảo vệ" ở cột Thao tác) và sửa ngày chung: khung bảo vệ
  của Hội đồng phải nằm trong mốc `TO_CHUC_HOI_DONG_BAO_VE` (`COUNCIL_OUT_OF_DEFENSE_DEADLINE` 3214; mốc chưa thiết lập
  → `DEADLINE_NOT_CONFIGURED`). Mốc chưa đặt hạn cuối thì không giới hạn phía sau. Chỉ đổi phòng thì không kiểm tra.
- Sửa ngày chung: 1 Hội đồng ra ngoài mốc thì từ chối toàn bộ.

## Đổi ngày / giờ Hội đồng (sửa 1 Hội đồng hoặc sửa ngày chung)
- Đổi **ngày**: ca của sinh viên chưa bảo vệ và ca nhóm được dời đúng số ngày, **giữ nguyên giờ**; sinh viên và
  thành viên Hội đồng được thông báo.
- Sinh viên đã bảo vệ giữ nguyên lịch; ca nhóm đang chứa họ cũng giữ ngày cũ, sinh viên được dời sẽ rời ca nhóm đó.
- Sau khi dời, mọi ca còn lại phải nằm trong khung Hội đồng, không trùng ca đã bảo vệ
  và không trùng lịch Hội đồng khác. Vi phạm thì **từ chối toàn bộ** (`COUNCIL_SCHEDULE_MOVE_INVALID` hoặc mã trùng lịch).
- Chỉ đổi giờ trong cùng ngày thì không dời ca, chỉ kiểm tra ca còn nằm trong khung mới.
- Đổi phòng Hội đồng (cập nhật 30/11/2026): mọi sinh viên chưa bảo vệ xong đi theo phòng mới, **kể cả ca đã xếp**
  (giờ giữ nguyên, sinh viên có ca được thông báo). Sinh viên đã bảo vệ xong giữ phòng cũ. Phòng mới trùng phòng
  với ca của Hội đồng khác cùng giờ thì từ chối (`DEFENSE_SLOT_ROOM_CONFLICT`). Xóa trống phòng Hội đồng thì ca đã xếp
  giữ phòng đang ghi (ca đã xếp bắt buộc có phòng).
- Phòng bảo vệ (`defense_assignment.room`) và phòng phản biện (`examiner_assignment.review_location`) là 2 dữ liệu riêng.

## Giờ của sinh viên và ca nhóm
- Mọi thao tác lịch (tạo ca, sửa ngày giờ ca, xếp sinh viên vào ca, dời ca khi đổi ngày Hội đồng): về khung thời gian
  **chỉ kiểm tra nằm trong khung lịch Hội đồng** (`DEFENSE_SLOT_OUT_OF_COUNCIL_TIME`), không kiểm tra mốc
  `TO_CHUC_HOI_DONG_BAO_VE`. Vẫn kiểm tra trùng tên, chồng giờ, trùng phòng / thành viên với Hội đồng khác.
- Màn lịch bảo vệ vẫn khóa xếp ca khi học kỳ chưa thiết lập mốc `TO_CHUC_HOI_DONG_BAO_VE` (`DEADLINE_NOT_CONFIGURED`).
- Giờ bảo vệ phải nằm trong ngày và khung giờ của ca nhóm được chọn hoặc đang giữ (`DEFENSE_SLOT_OUT_OF_SESSION`).

## Chuyển sinh viên sang Hội đồng khác
- `PUT /defense-council/{councilPublicId đích}/assignment/transfer`, body `{ "assignmentPublicIds": [...] }`.
- Tất cả hoặc không. Điều kiện = điều kiện gỡ khỏi Hội đồng cũ + điều kiện gán vào Hội đồng mới.

## Khác
- GVPB được sửa điểm trong buổi bảo vệ cả khi sinh viên chưa được xếp ca (`READY_FOR_DEFENSE`); nộp lại bắt buộc có nhận xét.
- Tạo file phiếu chấm lỗi thì gỡ liên kết file cũ (xuất lại bằng API export).
