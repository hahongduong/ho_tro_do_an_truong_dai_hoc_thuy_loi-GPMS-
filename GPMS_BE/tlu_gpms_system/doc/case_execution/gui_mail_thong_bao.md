# Gửi email kèm thông báo

## Cách gửi
- Helper dùng chung: `common/utils/mail/NotificationMailSender`. **Mọi email đều gửi qua SendGrid** (`SendGridMailService.sendBulk`), không dùng SMTP. Có 2 kiểu:
  - **Riêng**: mail có **nội dung riêng cho từng người** (`sendToTeacher`, `sendToStudent`), mỗi người một request SendGrid. Lời chào có họ tên người nhận.
  - **Chung**: **cùng một nội dung cho nhiều người** (`sendBulkToTeachers`, `sendBulkToStudents`). Gửi 1 lần cho cả danh sách, người nhận không thấy email của nhau, lời chào chung.
    - Chỉ có 1 người nhận thì gửi như mail riêng (có họ tên).
- Cấu hình: `sendgrid.api-key`, `sendgrid.from` (email người gửi phải được **Verified** trên SendGrid), `sendgrid.from-name` (tùy chọn). SendGrid lỗi / chưa cấu hình → chỉ ghi WARN, không gửi lại.
- Email chỉ gửi **sau khi transaction commit**, trên một luồng nền riêng, nên request không bị chậm. Gửi lỗi chỉ ghi WARN và nghiệp vụ vẫn chạy bình thường.
- Tắt toàn bộ email bằng cấu hình `gpms.mail.enabled=false` (mặc định: bật).
- Khung email:
  - Giảng viên, mail riêng: `Kính gửi Thầy/Cô <Họ tên>,` + nội dung + `Thầy/Cô vui lòng đăng nhập hệ thống GPMS để xem chi tiết.`
  - Giảng viên, mail chung: `Kính gửi Quý Thầy/Cô,` + nội dung + câu cuối như trên.
  - Sinh viên, mail riêng: `Chào bạn <Họ tên>,` + nội dung + `Bạn vui lòng đăng nhập hệ thống GPMS để xem chi tiết.`
  - Chữ ký chung: `Trân trọng, Hệ thống Quản lý Đồ án tốt nghiệp (GPMS) - Trường Đại học Thủy Lợi (Email gửi tự động, vui lòng không trả lời email này.)`

## Bảng email theo bước

Kênh (đều qua SendGrid): **Riêng** = mỗi người một nội dung; **Chung** = cùng nội dung cho nhiều người.

| Bước (Workflow) | Khi nào gửi (code) | Gửi cho | Kênh | Tiêu đề | Nội dung chính |
|---|---|---|---|---|---|
| 1 | Phân công GV vào danh sách GVHD của học kỳ (thủ công / import) — `AdvisorServiceImpl` | Mọi GV vừa được phân công (gửi 1 lần sau khi lưu xong) | Chung | [GPMS] Phân công giáo viên hướng dẫn ĐATN `<học kỳ>` | Thầy/Cô được phân công là GVHD học kỳ X; sinh viên sẽ đăng ký GVHD trên hệ thống, nhờ Thầy/Cô theo dõi và duyệt đăng ký. |
| 3 | Chốt danh sách phân công GVHD — `AdvisorAssignmentServiceImpl` | Từng GVHD chính | Riêng | [GPMS] Danh sách phân công GVHD đồ án tốt nghiệp `<học kỳ>` | Danh sách sinh viên được phân công hướng dẫn (đánh số, kèm mã SV); nhờ kiểm tra, phản hồi Bộ môn sai sót; nhờ hỗ trợ SV hoàn thành đề cương. |
| 3 | như trên | Từng GV đồng hướng dẫn | Riêng | như trên | Như trên, với vai trò "đồng hướng dẫn". |
| 3 | như trên | Từng sinh viên | Riêng | như trên | Danh sách phân công đã chốt; GVHD của bạn là …; liên hệ GVHD để thống nhất tên đề tài, xây dựng đề cương. |
| 5 | Phân công GV nhận xét (thủ công / chia đều; không gửi khi preview hoặc gán lại đúng GV cũ) — `CommentingAssignmentServiceImpl` | Từng GVNX | Riêng | [GPMS] Phân công Giảng viên nhận xét đề cương ĐATN | Danh sách sinh viên cần nhận xét (đánh số); nhờ rà soát đề cương, nhận xét tên đề tài và chi tiết, hoàn thành đúng hạn. |
| 5 | như trên | Từng sinh viên | Riêng | như trên | Đề cương của bạn được phân công GVNX: …; theo dõi nhận xét và chỉnh sửa nếu có yêu cầu. |
| 11 | Thêm GV vào Hội đồng / đổi vai trò — `DefenseCouncilServiceImpl.assignCouncilMembers` | GV được thêm / đổi vai trò | Riêng (khác vai trò) | [GPMS] Tham gia Hội đồng chấm ĐATN `<mã HĐ>` | Cảm ơn tham gia Hội đồng; mã HĐ, vai trò Chủ tịch / Thư ký / Ủy viên; thời gian bảo vệ dự kiến; địa điểm. |
| 11 | Gán sinh viên vào Hội đồng / chuyển Hội đồng — `assignStudentsToCouncil`, `transferAssignments` | Sinh viên được gán / chuyển | Riêng | [GPMS] Phân Hội đồng bảo vệ ĐATN | Đồ án "…" được phân vào Hội đồng …; thời gian dự kiến; địa điểm; lịch phản biện và ca bảo vệ thông báo sau. |
| 12 | Phân công GVPB — `ExaminerReviewServiceImpl` | GVPB được phân công | Riêng (danh sách SV khác nhau) | [GPMS] Phân công phản biện ĐATN | Danh sách SV phản biện; nhờ đọc báo cáo, viết nhận xét, chấm Phiếu tóm tắt Rubric GVPB; nộp bản mềm trên hệ thống trong thời hạn phản biện, bản cứng cho Thư ký. |
| 12 | như trên | Sinh viên | Riêng | [GPMS] Thông báo phản biện ĐATN | Đồ án của bạn đã được phân công GVPB: … (Hội đồng …). |
| 13 | GVPB tạo / sửa lịch phản biện | Sinh viên | Riêng | [GPMS] Thông báo phản biện ĐATN | Lịch phản biện với GVPB …: ngày, giờ, địa điểm. |
| 13 | Kết quả phản biện: Đạt | Sinh viên | Riêng | như trên | Chúc mừng, đạt phản biện (điểm …), đủ điều kiện bảo vệ. |
| 13 | như trên | Chủ tịch + Thư ký Hội đồng | Chung | như trên | Sinh viên … đã đạt phản biện, cần xếp ca bảo vệ. |
| 13 | Không đạt / bị điều chỉnh chờ xét lại | Sinh viên | Riêng | như trên | Chưa đạt yêu cầu phản biện; hoặc kết quả đang được điều chỉnh, chờ xét lại. |
| 14 | Xếp / sửa / gỡ ca, tạo ca hàng loạt, đổi giờ ca — `DefenseScheduleServiceImpl` | Từng sinh viên | Riêng | [GPMS] Thông báo lịch bảo vệ ĐATN | Ca số, giờ, phòng, Hội đồng của bạn; hoặc lịch bị hủy, chờ xếp lại. |
| 14 | như trên | Mọi thành viên Hội đồng | Chung | như trên | Tóm tắt: SV … được xếp / đổi lịch; hoặc đã tạo N ca cho M sinh viên; hoặc ca … đổi giờ. |
| 14 | Hội đồng đổi ngày / đổi phòng — `DefenseScheduleGuardServiceImpl` | Từng sinh viên | Riêng | [GPMS] Thay đổi lịch bảo vệ ĐATN | Lịch dời sang …, tại …; hoặc phòng đổi sang …. |
| 14 | Hội đồng đổi ngày | Mọi thành viên Hội đồng | Chung | như trên | Hội đồng … đổi ngày bảo vệ, N ca được dời theo ngày mới. |
| 15–16 | Hội đồng chốt điểm — `DefenseNotificationServiceImpl.notifyDefenseCompleted` | Sinh viên | Riêng | [GPMS] Kết quả bảo vệ ĐATN | Đạt + điểm tổng kết; hoặc Không đạt (điểm TB Hội đồng dưới 5.5). |
| 15–16 | như trên | GVHD + GV đồng hướng dẫn | Chung | như trên | Sinh viên … đã bảo vệ tại Hội đồng …, kết quả Đạt / Không đạt. |
| 17 | Yêu cầu sửa / công bố hạn nộp lại | Sinh viên | Riêng | [GPMS] Yêu cầu chỉnh sửa và nộp lại báo cáo ĐATN sau bảo vệ / [GPMS] Thông báo hạn nộp lại … | Nội dung cần sửa, hạn nộp, hồ sơ cần nộp, nơi nộp. |
| 17 | như trên | GVHD + GV đồng hướng dẫn | Chung | như trên | SV … được yêu cầu sửa, hạn nộp …; nhờ hỗ trợ SV nộp lại đúng hạn. |
| 17 | Nhắc hạn (còn 3 ngày / 1 ngày) | Sinh viên | Riêng | [GPMS] Nhắc hạn nộp lại báo cáo ĐATN sau bảo vệ | Còn … đến hạn, trạng thái hiện tại, nơi nộp. |
| 17 | Sinh viên nộp bản sửa | Thư ký HĐ + GVHD + GV đồng hướng dẫn | Chung | [GPMS] Sinh viên đã nộp bản sửa báo cáo ĐATN sau bảo vệ | SV … đã nộp bản sửa, đang chờ duyệt; nhờ xem và duyệt trên hệ thống. |
| 17 | Bản sửa bị trả lại | Sinh viên | Riêng | [GPMS] Bản sửa báo cáo ĐATN sau bảo vệ bị trả lại | Lý do, hạn nộp (còn bao lâu / đã hết hạn), nơi nộp lại. |
| 17 | như trên | GVHD + GV đồng hướng dẫn | Chung | như trên | Bản sửa của SV … bị trả lại, lý do, hạn nộp. |
| 17 | Bản sửa được duyệt | Sinh viên | Riêng | [GPMS] Bản sửa báo cáo ĐATN sau bảo vệ đã được duyệt | Bản sửa đã được duyệt, đồ án đã hoàn thành. |
| 17 | như trên | GVHD + GV đồng hướng dẫn | Chung | như trên | Bản sửa của SV … đã được duyệt, đồ án hoàn thành. |
| 17 | Quá hạn nộp lại | Sinh viên | Riêng | [GPMS] Quá hạn nộp lại báo cáo ĐATN sau bảo vệ | Hết hạn mà chưa nộp / chưa duyệt → Không đạt (đình chỉ); liên hệ Thư ký / GVHD. |
| 17 | như trên | GVHD + GV đồng hướng dẫn + TBM | Chung | như trên | SV … quá hạn nộp lại báo cáo sau bảo vệ. |

## Chưa làm (so với mẫu trong Workflow)
- Không có file đính kèm (quyết định thành lập Hội đồng, Rubric, phiếu chấm…): mail hiện chỉ gửi text thuần.
- Không có link trực tiếp tới màn hình FE: chưa có cấu hình URL FE; email hướng dẫn đăng nhập hệ thống GPMS.
- Không gửi email cho GVNX cũ / thành viên Hội đồng bị gỡ.
- Số email gửi được mỗi ngày phụ thuộc gói SendGrid đang dùng (gói miễn phí giới hạn khoảng 100 email/ngày).
