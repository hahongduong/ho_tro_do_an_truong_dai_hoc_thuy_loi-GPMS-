-- =====================================================================
-- Dữ liệu test: nộp báo cáo final & chấm điểm (MySQL local, DB tlu_gpms_system)
--
-- Sau khi chạy, sinh viên letrungduc0305@gmail.com ở học kỳ đang diễn ra:
--   1. Đã được TBM phân công GVHD (đơn đăng ký ASSIGNED_BY_HOD)
--   2. Đã chốt tên đề tài, GVHD đã duyệt (topic_title_history APPROVED)
--   3. Đã nộp đề cương, GV nhận xét đã duyệt (thesis_outline APPROVED)
--   4. Đã nộp báo cáo final, GVHD chưa duyệt (thesis_final_report PENDING)
--   -> thesis_topic: status IN_PROGRESS, current_stage STAGE_3_OUTLINE_APPROVED
--
-- GVHD chính      : letrungduc18022004@gmail.com
-- GV nhận xét (GVNX): letrungduc19022004@gmail.com (code bắt buộc GVNX khác GVHD)
--
-- Chỉ chạy được 1 lần: chạy lại sẽ báo lỗi trùng thesis_outline / thesis_final_report.
-- =====================================================================

SET @student_email   = 'letrungduc0305@gmail.com';
SET @advisor_email   = 'letrungduc18022004@gmail.com';
SET @commenter_email = 'letrungduc19022004@gmail.com';
SET @topic_name      = 'Xây dựng hệ thống quản lý đồ án tốt nghiệp cho Trường Đại học Thủy Lợi';

-- Link file báo cáo / đề cương: thay bằng link Cloudinary thật nếu muốn mở file trên giao diện
SET @outline_file_url = 'https://res.cloudinary.com/demo/raw/upload/test_de_cuong.docx';
SET @report_file_url  = 'https://res.cloudinary.com/demo/raw/upload/test_bao_cao_final.docx';

START TRANSACTION;

-- ---------- Tra cứu id theo email ----------
SELECT s.id INTO @student_id
FROM student s JOIN account a ON a.id = s.account_id
WHERE a.email = @student_email;

SELECT t.id INTO @advisor_id
FROM teacher t JOIN account a ON a.id = t.account_id
WHERE a.email = @advisor_email;

SELECT t.id INTO @commenter_id
FROM teacher t JOIN account a ON a.id = t.account_id
WHERE a.email = @commenter_email;

SELECT id INTO @semester_id FROM semester WHERE status = 'ONGOING' LIMIT 1;

-- Đề tài của sinh viên trong học kỳ (đã có sẵn ở STAGE_1 khi import sinh viên)
SELECT id INTO @topic_id
FROM thesis_topic
WHERE student_id = @student_id AND semester_id = @semester_id;

-- Các mốc thời gian của học kỳ
SELECT d.id INTO @dl_register_id
FROM semester_deadlines d JOIN deadline_templates tp ON tp.id = d.template_id
WHERE d.semester_id = @semester_id AND tp.code = 'DANG_KY_GVHD';

SELECT d.id INTO @dl_outline_id
FROM semester_deadlines d JOIN deadline_templates tp ON tp.id = d.template_id
WHERE d.semester_id = @semester_id AND tp.code = 'SV_CHINH_SUA_NOP_LAI_DE_CUONG';

SELECT d.id INTO @dl_report_id
FROM semester_deadlines d JOIN deadline_templates tp ON tp.id = d.template_id
WHERE d.semester_id = @semester_id AND tp.code = 'NOP_BAO_CAO_VA_PHIEU_THEO_DOI';

-- Kiểm tra nhanh: không cột nào được NULL
SELECT @student_id AS student_id, @advisor_id AS advisor_id, @commenter_id AS commenter_id,
       @semester_id AS semester_id, @topic_id AS topic_id,
       @dl_register_id AS dl_register_id, @dl_outline_id AS dl_outline_id, @dl_report_id AS dl_report_id;

-- ---------- 1. TBM phân công GVHD ----------
INSERT INTO advisor_registration
    (public_id, status, topic_name, submitted_at, processed_at, created_at, updated_at,
     deadline_id, lecturer_id, semester_id, student_id)
VALUES
    (UUID_TO_BIN(UUID()), 'ASSIGNED_BY_HOD', @topic_name,
     '2026-12-03 09:00:00', '2026-12-06 10:00:00', '2026-12-03 09:00:00', '2026-12-06 10:00:00',
     @dl_register_id, @advisor_id, @semester_id, @student_id);
SET @registration_id = LAST_INSERT_ID();

-- ---------- 2. Chốt tên đề tài, GVHD đã duyệt ----------
INSERT INTO topic_title_history
    (public_id, old_name, new_name, status, requested_at, reviewed_at, reviewer_id, thesis_topic_id)
VALUES
    (UUID_TO_BIN(UUID()), NULL, @topic_name, 'APPROVED',
     '2026-12-06 14:00:00', '2026-12-07 09:00:00', @advisor_id, @topic_id);

-- ---------- 3. Nộp đề cương, GV nhận xét đã duyệt ----------
INSERT INTO thesis_outline
    (public_id, title, outline_file, current_version, status, submitted_at, reviewed_at,
     advisor_feedback, review_feedback, deadline_id, commenting_lecture_id, thesis_topic_id)
VALUES
    (UUID_TO_BIN(UUID()), @topic_name, @outline_file_url, 1, 'APPROVED',
     '2026-12-07 20:00:00', '2026-12-08 00:30:00',
     'Đề cương đầy đủ, đồng ý cho nộp.', 'Đề cương đạt yêu cầu.',
     @dl_outline_id, @commenter_id, @topic_id);
SET @outline_id = LAST_INSERT_ID();

INSERT INTO thesis_outline_history
    (public_id, outline_history_file, status, submission_note, submitted_at, reviewed_at,
     advisor_feedback, review_feedback, reviewer_id, thesis_outline_id)
VALUES
    (UUID_TO_BIN(UUID()), @outline_file_url, 'APPROVED', 'Nộp đề cương lần 1',
     '2026-12-07 20:00:00', '2026-12-08 00:30:00',
     'Đề cương đầy đủ, đồng ý cho nộp.', 'Đề cương đạt yêu cầu.',
     @commenter_id, @outline_id);

-- Cập nhật đề tài: đã có GVHD, tên đề tài, đã duyệt đề cương
UPDATE thesis_topic
SET lecturer_id             = @advisor_id,
    advisor_registration_id = @registration_id,
    name                    = @topic_name,
    status                  = 'IN_PROGRESS',
    current_stage           = 'STAGE_3_OUTLINE_APPROVED',
    disqualification_reason = NULL
WHERE id = @topic_id;

-- ---------- 4. Nộp báo cáo final, GVHD chưa duyệt ----------
INSERT INTO thesis_final_report
    (public_id, final_report_file, status, submitted_at, deadline_id, supervisor_id, thesis_topic_id)
VALUES
    (UUID_TO_BIN(UUID()), @report_file_url, 'PENDING', NOW(), @dl_report_id, @advisor_id, @topic_id);
SET @final_report_id = LAST_INSERT_ID();

INSERT INTO thesis_final_report_history
    (public_id, final_history_file, status, submitted_at, final_report_id)
VALUES
    (UUID_TO_BIN(UUID()), @report_file_url, 'PENDING', NOW(), @final_report_id);

COMMIT;

-- ---------- Kiểm tra kết quả ----------
SELECT t.id, t.name, t.status, t.current_stage, t.lecturer_id,
       o.status AS outline_status, r.status AS final_report_status, r.submitted_at
FROM thesis_topic t
LEFT JOIN thesis_outline o ON o.thesis_topic_id = t.id
LEFT JOIN thesis_final_report r ON r.thesis_topic_id = t.id
WHERE t.id = @topic_id;
