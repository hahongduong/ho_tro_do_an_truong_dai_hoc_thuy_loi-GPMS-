# Quy tắc phản biện, biên bản và hoàn tất bảo vệ (chốt 29/11/2026)

Bổ sung cho `defense_evaluation.md`; chỗ nào khác nhau thì theo file này.

## Thành lập Hội đồng
- Gán, gỡ, chuyển sinh viên chỉ làm được trong mốc `THANH_LAP_HOI_DONG`.

## Trượt phản biện và đóng Hội đồng
- Không tự đặt `DISQUALIFIED`.
- Job mỗi giờ: khi đã hết khung chấm phản biện (00:00 ngày D-2 so với đầu mốc bảo vệ), Hội đồng `PUBLISHED` có sinh viên
  và mọi sinh viên đã `COMPLETED` / `FAILED_REVIEW` thì chuyển `COMPLETED`. Hội đồng chưa có sinh viên giữ nguyên.

## Chấm điểm
- Phiếu đã nộp **không quay về nháp** (Hội đồng, phản biện, hướng dẫn): chỉ nộp lại.
- Trong buổi bảo vệ, GVPB không được sửa điểm làm điểm phản biện trung bình xuống dưới 5.5.

## Lịch phản biện
- Không đặt ở thời điểm đã qua. Không chồng giờ với lịch khác của cùng giảng viên, hoặc với lịch của GVPB còn lại
  cùng sinh viên. Lịch liền kề được phép.

## Quyền xem (chấm độc lập)
- Chủ tịch / Thư ký thấy toàn bộ.
- Thành viên khác không thấy quyết định, điểm, file nhận xét của GVPB khác và điểm phản biện chung (kể cả ở màn lịch
  bảo vệ). GVPB của sinh viên chỉ thấy kết quả người còn lại **sau khi đã nộp phiếu của mình**.
- API trả `restricted = true` cho suất phản biện bị ẩn.

## Biên bản và hoàn tất
- Thư ký được mở lại biên bản đã chốt khi sinh viên chưa hoàn tất bảo vệ
  (`PATCH /defense-assignment/{id}/defense-minutes/reopen`). Đổi điểm không tự hủy chốt.
- Chỉ hoàn tất từ giờ bắt đầu ca của sinh viên; chưa xếp ca thì từ khi mở mốc `TO_CHUC_HOI_DONG_BAO_VE`.
  Không chặn sau khi hết mốc.
- Còn thành viên để phiếu nháp thì phải xác nhận coi họ vắng
  (`POST /defense-assignment/{id}/completion?confirmAbsent=true`), vẫn cần tối thiểu 3 phiếu đã nộp.
