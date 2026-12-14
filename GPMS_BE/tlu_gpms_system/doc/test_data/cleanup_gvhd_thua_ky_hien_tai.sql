-- =====================================================================
-- Gỡ 4 GVHD thừa (import ngày 2026-11-24 20:40, assigned_by = 3) khỏi học kỳ đang diễn ra
-- để kỳ trở về đúng tiền điều kiện 17 GVHD của QuanLyGVHDKyIntegrationTest / QuanLyGVHDKy.lecturer.spec.ts.
--   sa_id 47 / teacher_id 772 / GV999911
--   sa_id 48 / teacher_id 773 / GV999913
--   sa_id 49 / teacher_id 774 / GV999915
--   sa_id 50 / teacher_id 775 / GV999999
-- Chỉ xóa dòng phân công semester_advisor (giống thao tác "Loại bỏ GVHD" của app);
-- KHÔNG xóa giảng viên / tài khoản.
-- =====================================================================

-- ---------- BƯỚC 1: KIỂM TRA (chạy và xem kết quả trước) ----------

-- 1a. Đúng 4 dòng cần xóa (phải ra 4 dòng, teacher_code GV9999xx)
SELECT sa.id, sa.teacher_id, t.teacher_code, sa.status, sa.max_students, sa.created_at, sa.assigned_by
FROM semester_advisor sa
JOIN semester s ON s.id = sa.semester_id
JOIN teacher t  ON t.id = sa.teacher_id
WHERE s.status = 'ONGOING'
  AND t.teacher_code IN ('GV999911', 'GV999913', 'GV999915', 'GV999999');

-- 1b. 4 GV này có đơn đăng ký GVHD trong kỳ không (mong đợi: 0 dòng).
--     Nếu có dòng → DỪNG LẠI, báo lại trước khi xóa.
SELECT ar.id, ar.lecturer_id, ar.status, ar.student_id
FROM advisor_registration ar
JOIN semester s ON s.id = ar.semester_id
WHERE s.status = 'ONGOING'
  AND ar.lecturer_id IN (SELECT id FROM teacher
                         WHERE teacher_code IN ('GV999911', 'GV999913', 'GV999915', 'GV999999'));

-- 1c. Số GVHD ACTIVE hiện tại (mong đợi: 21)
SELECT COUNT(*) AS active_before
FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id
WHERE s.status = 'ONGOING' AND sa.status = 'ACTIVE';

-- ---------- BƯỚC 2: XÓA trong transaction ----------

START TRANSACTION;

DELETE sa
FROM semester_advisor sa
JOIN semester s ON s.id = sa.semester_id
JOIN teacher t  ON t.id = sa.teacher_id
WHERE s.status = 'ONGOING'
  AND t.teacher_code IN ('GV999911', 'GV999913', 'GV999915', 'GV999999');
-- Mong đợi: 4 rows affected

-- Kiểm tra lại (mong đợi: 17)
SELECT COUNT(*) AS active_after
FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id
WHERE s.status = 'ONGOING' AND sa.status = 'ACTIVE';

-- Nếu active_after = 17 → COMMIT; ngược lại → ROLLBACK;
COMMIT;
-- ROLLBACK;
