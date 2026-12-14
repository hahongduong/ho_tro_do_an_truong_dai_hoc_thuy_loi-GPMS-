-- =====================================================================
-- Xóa toàn bộ dữ liệu của bộ test luồng (full_flow) để chạy lại từ đầu.
-- Chỉ đụng tới:
--   * Giáo viên email flow.%  (flow.gv01..05@tlu.edu.vn, flow.ngoai06@gmail.com)
--   * Sinh viên mã 2251190001..2251190006
--   * Hội đồng của ngành AI01 trong học kỳ đang diễn ra
-- Không xóa dữ liệu của ngành khác. Chỉ chạy trên DB test.
-- =====================================================================
SET NAMES utf8mb4;
-- MySQL Workbench bật Safe Updates mặc định, chặn DELETE theo subquery (lỗi 1175)
SET SQL_SAFE_UPDATES = 0;
-- Dùng bảng thường tmp_flow_* thay cho TEMPORARY TABLE: bảng tạm không dùng được
-- trong DELETE nhiều bảng / khi Workbench chạy câu lệnh trên kết nối khác (lỗi 1146)

SET @sem  = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1);
SET @major = (SELECT id FROM major WHERE code = 'AI01');

DROP TABLE IF EXISTS tmp_flow_acc, tmp_flow_teacher, tmp_flow_student, tmp_flow_topic, tmp_flow_council, tmp_flow_da, tmp_flow_sheet, tmp_flow_rev, tmp_flow_member;

CREATE TABLE tmp_flow_acc AS
SELECT id FROM account
WHERE email LIKE 'flow.%' OR email REGEXP '^225119000[0-9]@gmail\\.com$';

CREATE TABLE tmp_flow_teacher AS
SELECT t.id FROM teacher t WHERE t.account_id IN (SELECT id FROM tmp_flow_acc);

CREATE TABLE tmp_flow_student AS
SELECT s.id FROM student s WHERE s.student_code LIKE '225119000_' OR s.account_id IN (SELECT id FROM tmp_flow_acc);

CREATE TABLE tmp_flow_topic AS
SELECT tt.id FROM thesis_topic tt WHERE tt.student_id IN (SELECT id FROM tmp_flow_student);

CREATE TABLE tmp_flow_council AS
SELECT c.id FROM defense_council c WHERE c.major_id = @major AND c.semester_id = @sem;

CREATE TABLE tmp_flow_member AS
SELECT m.id FROM defense_council_member m WHERE m.council_id IN (SELECT id FROM tmp_flow_council);

CREATE TABLE tmp_flow_da AS
SELECT da.id FROM defense_assignment da
WHERE da.thesis_topic_id IN (SELECT id FROM tmp_flow_topic)
UNION
SELECT da.id FROM defense_assignment da
WHERE da.council_id IN (SELECT id FROM tmp_flow_council);

CREATE TABLE tmp_flow_sheet AS
SELECT es.id FROM evaluation_sheet es WHERE es.thesis_topic_id IN (SELECT id FROM tmp_flow_topic);

CREATE TABLE tmp_flow_rev AS
SELECT r.id FROM defense_revision r WHERE r.defense_assignment_id IN (SELECT id FROM tmp_flow_da);

-- Bảo vệ / hội đồng
DELETE FROM defense_revision_history WHERE revision_id IN (SELECT id FROM tmp_flow_rev);
DELETE FROM defense_revision         WHERE id IN (SELECT id FROM tmp_flow_rev);
DELETE FROM defense_minutes          WHERE defense_assignment_id IN (SELECT id FROM tmp_flow_da);
DELETE FROM examiner_assignment      WHERE defense_assignment_id IN (SELECT id FROM tmp_flow_da);
DELETE FROM examiner_assignment      WHERE council_member_id IN (SELECT id FROM tmp_flow_member);
DELETE FROM defense_assignment       WHERE id IN (SELECT id FROM tmp_flow_da);
DELETE FROM defense_council_member   WHERE id IN (SELECT id FROM tmp_flow_member);
DELETE FROM defense_council          WHERE id IN (SELECT id FROM tmp_flow_council);

-- Điểm
DELETE FROM evaluation_detail WHERE sheet_id IN (SELECT id FROM tmp_flow_sheet);
DELETE FROM evaluation_sheet  WHERE id IN (SELECT id FROM tmp_flow_sheet);
DELETE FROM thesis_score      WHERE thesis_topic_id IN (SELECT id FROM tmp_flow_topic);

-- Báo cáo, đề cương, tên đề tài
DELETE h FROM thesis_final_report_history h
  JOIN thesis_final_report r ON r.id = h.final_report_id
  WHERE r.thesis_topic_id IN (SELECT id FROM tmp_flow_topic);
DELETE FROM thesis_final_report    WHERE thesis_topic_id IN (SELECT id FROM tmp_flow_topic);
DELETE FROM thesis_progress_report WHERE thesis_topic_id IN (SELECT id FROM tmp_flow_topic);
DELETE h FROM thesis_outline_history h
  JOIN thesis_outline o ON o.id = h.thesis_outline_id
  WHERE o.thesis_topic_id IN (SELECT id FROM tmp_flow_topic);
DELETE FROM thesis_outline      WHERE thesis_topic_id IN (SELECT id FROM tmp_flow_topic);
DELETE FROM topic_title_history WHERE thesis_topic_id IN (SELECT id FROM tmp_flow_topic);

-- Đề tài, đơn đăng ký GVHD, GVHD của kỳ
DELETE FROM thesis_topic         WHERE id IN (SELECT id FROM tmp_flow_topic);
DELETE FROM advisor_registration WHERE student_id IN (SELECT id FROM tmp_flow_student);
DELETE FROM advisor_registration WHERE lecturer_id IN (SELECT id FROM tmp_flow_teacher);
DELETE FROM semester_advisor     WHERE teacher_id IN (SELECT id FROM tmp_flow_teacher);

-- Tài khoản
DELETE FROM notification WHERE account_id IN (SELECT id FROM tmp_flow_acc);
DELETE FROM file         WHERE uploaded_by IN (SELECT id FROM tmp_flow_acc);
DELETE FROM user_role    WHERE user_id IN (SELECT id FROM tmp_flow_acc);
DELETE FROM student      WHERE id IN (SELECT id FROM tmp_flow_student);
DELETE FROM teacher      WHERE id IN (SELECT id FROM tmp_flow_teacher);
DELETE FROM account      WHERE id IN (SELECT id FROM tmp_flow_acc);

DROP TABLE IF EXISTS tmp_flow_acc, tmp_flow_teacher, tmp_flow_student, tmp_flow_topic, tmp_flow_council, tmp_flow_da, tmp_flow_sheet, tmp_flow_rev, tmp_flow_member;

SELECT 'Đã xóa dữ liệu full_flow' AS ket_qua;
