-- Xóa dữ liệu do seed_precheck_test.sql tạo và trả các dòng đã sửa về giá trị cũ
-- Lưu ý: file PDF kiểm tra trùng lặp đã tải lên Cloudinary khi duyệt báo cáo, SQL không xóa được file này
START TRANSACTION;
-- Thông báo hệ thống gửi cho sinh viên (account 9) khi GVHD thẩm định báo cáo Final test
DELETE FROM notification
 WHERE account_id = 9 AND content LIKE 'Báo cáo Final của bạn đã được GVHD%' AND created_at >= '2026-12-12 00:00:00';
DELETE h FROM thesis_final_report_history h JOIN thesis_final_report r ON r.id = h.final_report_id
 WHERE r.thesis_topic_id = 3 AND r.final_report_file = 'test/precheck/final_2251180003.docx';
DELETE FROM thesis_final_report WHERE thesis_topic_id = 3 AND final_report_file = 'test/precheck/final_2251180003.docx';
DELETE FROM thesis_progress_report WHERE thesis_topic_id = 3 AND progress_file = 'test/precheck/progress_2251180003.docx';
UPDATE thesis_topic SET lecturer_id = NULL, current_stage = 'STAGE_1_REGISTERING_ADVISOR', name = NULL
 WHERE id = 3 AND name = '[TEST] Đề tài kiểm thử precheck trùng lặp';
UPDATE semester_deadlines SET end_date = '2026-12-10 23:59:00.000000' WHERE id = 4 AND template_id = 4;
COMMIT;
