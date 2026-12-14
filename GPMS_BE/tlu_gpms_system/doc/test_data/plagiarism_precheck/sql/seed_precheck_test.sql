-- Dữ liệu test cho API precheck file kiểm tra trùng lặp (DB: tlu_gpms_system)
-- SV: student.id=3 (MSSV 2251180003, account letrungduc0305), GVHD chính: teacher.id=8 (Nguyễn Giảng Viên)
-- Dọn lại bằng cleanup_precheck_test.sql
START TRANSACTION;

-- 1. Đề tài 3: gán GVHD chính và chuyển sang giai đoạn đã duyệt đề cương (giá trị cũ: name NULL, lecturer_id NULL, STAGE_1_REGISTERING_ADVISOR)
UPDATE thesis_topic
   SET lecturer_id = 8,
       current_stage = 'STAGE_3_OUTLINE_APPROVED',
       name = '[TEST] Đề tài kiểm thử precheck trùng lặp'
 WHERE id = 3 AND student_id = 3 AND lecturer_id IS NULL;

-- 2. Phiếu theo dõi tiến độ
INSERT INTO thesis_progress_report (progress_file, public_id, submitted_at, supervisor_note, supervisor_id, thesis_topic_id)
VALUES ('test/precheck/progress_2251180003.docx', UUID_TO_BIN(UUID(), 1), NOW(6), '[TEST] precheck', 8, 3);

-- 3. Báo cáo Final đang chờ thẩm định
INSERT INTO thesis_final_report (final_report_file, public_id, status, submitted_at, deadline_id, supervisor_id, thesis_topic_id)
VALUES ('test/precheck/final_2251180003.docx', UUID_TO_BIN(UUID(), 1), 'PENDING', NOW(6), 4, 8, 3);

-- 4. Mở lại hạn "Nộp báo cáo ĐATN & Phiếu theo dõi" (giá trị cũ: end_date 2026-12-10 23:59)
UPDATE semester_deadlines SET end_date = '2026-12-31 23:59:00.000000' WHERE id = 4 AND template_id = 4;

COMMIT;
